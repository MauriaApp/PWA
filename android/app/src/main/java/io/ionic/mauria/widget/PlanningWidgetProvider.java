package io.ionic.mauria.widget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

import io.ionic.mauria.MainActivity;
import io.ionic.mauria.R;

/**
 * Widget "Prochains cours" — reprend la logique de l'accueil de la Webapp :
 * un bloc "En ce moment" si un cours est en cours, puis la liste "À venir".
 *
 * Le contenu (cours passé / en cours / à venir) est recalculé par
 * {@link WidgetRepository} selon l'heure courante. Pour que ça avance même
 * quand l'app est fermée, on programme une alarme exacte sur la prochaine
 * bascule (prochain début ou fin de cours).
 *
 * Redimensionnable de 2x1 à 4x4 :
 * - en dessous de 3 colonnes on passe en mode "compact" (badge du type +
 *   localisation masqués) ;
 * - trop bas pour la liste, on n'affiche plus que le cours en cours (ou le
 *   prochain) : empilé sur trois lignes via {@code widget_planning_stack},
 *   ou tout sur une ligne via {@code widget_planning_single} si même ça ne
 *   tient pas.
 */
public class PlanningWidgetProvider extends AppWidgetProvider {

    /** Forcer un rafraîchissement (push Webapp, alarme de bascule, adb). */
    public static final String ACTION_REFRESH = "io.ionic.mauria.widget.REFRESH";

    // Largeurs rapportees par le launcher (émulateur, grille 4 colonnes) :
    // 2 col ~172dp, 3 col ~266dp, 4 col ~360dp. Les seuils sont pris au milieu.

    /** En dessous de cette largeur (dp) : badge du type + localisation masqués (2 colonnes). */
    private static final int COMPACT_MAX_WIDTH_DP = 220;

    /** En dessous de cette largeur (dp) : titre du cours tronqué avant " - " (2 ou 3 colonnes). */
    private static final int SHORT_TITLE_MAX_WIDTH_DP = 315;

    /**
     * En dessous de cette hauteur (dp) : pas de liste "À venir", on n'affiche
     * que le cours courant. Une rangée fait ~40-70dp selon le launcher, deux
     * rangées au moins ~110dp.
     */
    private static final int SINGLE_MAX_HEIGHT_DP = 100;

    /**
     * Dans cette plage sans liste, à partir de cette hauteur (dp) on empile
     * titre / horaire / salle plutôt que de tout mettre sur une ligne : en
     * dessous, les trois lignes seraient rognées.
     */
    private static final int STACK_MIN_HEIGHT_DP = 62;

    private static final int ALARM_REQUEST_CODE = 42;

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            updateWidget(context, mgr, id);
        }
        scheduleNextFlip(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager mgr,
                                          int appWidgetId, Bundle newOptions) {
        updateWidget(context, mgr, appWidgetId);
        mgr.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_list);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (ACTION_REFRESH.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            refreshAll(context);
        }
    }

    @Override
    public void onDisabled(Context context) {
        cancelAlarm(context);
    }

    /** Redessine tous les widgets + reprogramme l'alarme. */
    static void refreshAll(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(
                new ComponentName(context, PlanningWidgetProvider.class));
        for (int id : ids) {
            updateWidget(context, mgr, id);
        }
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_list);
        scheduleNextFlip(context);
        // La vue semaine lit le meme payload : un seul point d'entree suffit
        // pour les deux (push Webapp, alarme de bascule, boot, adb).
        WeekWidgetProvider.refreshAll(context);
    }

    /** Largeur courante du widget en dp (0 si inconnue). */
    private static int widgetWidthDp(AppWidgetManager mgr, int appWidgetId) {
        Bundle opts = mgr.getAppWidgetOptions(appWidgetId);
        if (opts == null) return 0;
        return opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
    }

    /** Hauteur courante du widget en dp (0 si inconnue). */
    private static int widgetHeightDp(AppWidgetManager mgr, int appWidgetId) {
        Bundle opts = mgr.getAppWidgetOptions(appWidgetId);
        if (opts == null) return 0;
        return opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
    }

    /**
     * Rendu sans liste : le bloc principal decrit toujours le *prochain* cours.
     *
     * Si un cours est en train de se derouler, il apparait sur une ligne
     * au-dessus, intitule + icone "en cours" — on ne peut pas se contenter de
     * teinter l'horaire du bloc principal, ca ne dirait pas lequel des deux
     * cours on regarde. Faute de hauteur, cette ligne saute en mode une ligne.
     *
     * Deux mises en page, mêmes ids : empilée sur trois lignes dès qu'il y a
     * de la hauteur ({@code stacked}), sinon tout sur une ligne. Dans ce
     * dernier cas et sur 2 colonnes ({@code compact}), la salle disparaît et
     * l'horaire se réduit à l'heure de début — le titre est la seule
     * information qu'on ne peut pas sacrifier, et il ne reste qu'une
     * soixantaine de dp pour lui une fois les autres champs posés.
     */
    private static RemoteViews buildSingleLine(Context context,
                                               WidgetRepository.Snapshot snap,
                                               boolean shortTitle,
                                               boolean compact,
                                               boolean stacked) {
        RemoteViews rv = new RemoteViews(context.getPackageName(),
                stacked ? R.layout.widget_planning_stack
                        : R.layout.widget_planning_single);

        WidgetPalette p = WidgetTheme.palette(context);
        WidgetSkin.root(rv, p, R.id.widget_root);
        WidgetSkin.text(rv, p, R.id.widget_single_title);
        WidgetSkin.location(rv, p, R.id.widget_single_location);
        // Icône horloge seulement en empilé : sur une ligne elle coûterait de
        // la largeur au titre.
        if (stacked) WidgetSkin.time(rv, p, R.id.widget_single_time);

        // Bandeau du cours en cours, seulement en empilé.
        WidgetLesson current = snap.current;
        boolean showCurrent = stacked && current != null;
        rv.setViewVisibility(R.id.widget_single_current_row,
                showCurrent ? View.VISIBLE : View.GONE);
        if (showCurrent) {
            rv.setTextViewText(R.id.widget_single_current_title,
                    WidgetRepository.displayTitle(current.title, shortTitle));
            rv.setTextColor(R.id.widget_single_current_title, p.accentDark);
            rv.setImageViewResource(R.id.widget_single_current_icon, p.progressIcon);
        }

        // Bloc principal : le prochain cours. A defaut (dernier cours de la
        // journee), on retombe sur celui en cours pour ne pas afficher un
        // widget vide alors qu'on est en plein dedans.
        WidgetLesson next = snap.upcoming.isEmpty() ? null : snap.upcoming.get(0);
        WidgetLesson lesson = next != null ? next : (showCurrent ? null : current);

        if (lesson == null) {
            rv.setTextViewText(R.id.widget_single_title,
                    WidgetLocale.localized(context).getString(R.string.widget_empty));
            rv.setTextColor(R.id.widget_single_title, p.muted);
            rv.setViewVisibility(R.id.widget_single_time, View.GONE);
            rv.setViewVisibility(R.id.widget_single_location, View.GONE);
            return rv;
        }

        String location = WidgetRepository.formatLocation(lesson.location);
        rv.setViewVisibility(R.id.widget_single_time, View.VISIBLE);
        rv.setTextViewText(R.id.widget_single_time,
                compact && !stacked ? startTime(lesson.time) : lesson.time);
        rv.setTextColor(R.id.widget_single_time, p.muted);
        rv.setTextViewText(R.id.widget_single_title,
                WidgetRepository.displayTitle(lesson.title, shortTitle));
        rv.setViewVisibility(R.id.widget_single_location,
                (compact && !stacked) || location.isEmpty() ? View.GONE : View.VISIBLE);
        rv.setTextViewText(R.id.widget_single_location, location);
        return rv;
    }

    /** "08:00 - 10:00" -> "08:00". */
    private static String startTime(String range) {
        if (range == null) return "";
        int i = range.indexOf(" - ");
        return (i >= 0 ? range.substring(0, i) : range).trim();
    }

    /** Tap n'importe ou -> ouvre l'app. */
    private static PendingIntent openAppIntent(Context context) {
        Intent open = new Intent(context, MainActivity.class);
        return PendingIntent.getActivity(
                context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void updateWidget(Context context, AppWidgetManager mgr, int appWidgetId) {
        WidgetRepository.Snapshot snap = WidgetRepository.load(context);

        int widthDp = widgetWidthDp(mgr, appWidgetId);
        int heightDp = widgetHeightDp(mgr, appWidgetId);
        boolean compact = widthDp > 0 && widthDp < COMPACT_MAX_WIDTH_DP;
        boolean shortTitle = widthDp > 0 && widthDp < SHORT_TITLE_MAX_WIDTH_DP;

        // Une seule rangee : layout dedie, pas de ListView a alimenter.
        if (heightDp > 0 && heightDp < SINGLE_MAX_HEIGHT_DP) {
            boolean stacked = heightDp >= STACK_MIN_HEIGHT_DP;
            RemoteViews single = buildSingleLine(context, snap, shortTitle, compact, stacked);
            single.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context));
            mgr.updateAppWidget(appWidgetId, single);
            return;
        }

        RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_planning);

        WidgetPalette p = WidgetTheme.palette(context);
        WidgetSkin.root(rv, p, R.id.widget_root);
        WidgetSkin.muted(rv, p, R.id.widget_empty);

        // Le libelle vide du layout suivrait la langue du telephone : on le
        // repose dans la langue de l'app (cf. WidgetLocale). Tout le reste du
        // contenu — bloc "En ce moment" et section "Demain"/"À venir" — vit
        // dans la ListView, cf. PlanningWidgetService.
        Context loc = WidgetLocale.localized(context);
        rv.setTextViewText(R.id.widget_empty, loc.getString(R.string.widget_empty));

        boolean totallyEmpty = snap.current == null && snap.upcoming.isEmpty();
        rv.setViewVisibility(R.id.widget_list, totallyEmpty ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.widget_empty, totallyEmpty ? View.VISIBLE : View.GONE);

        Intent svc = new Intent(context, PlanningWidgetService.class);
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        svc.putExtra(PlanningWidgetService.EXTRA_COMPACT, compact);
        svc.putExtra(PlanningWidgetService.EXTRA_SHORT_TITLE, shortTitle);
        // L'URI (extras inclus) sert de clé d'identite a l'adapter : un changement
        // de taille -> nouvelle URI -> la factory est recreee avec le bon mode.
        svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
        rv.setRemoteAdapter(R.id.widget_list, svc);

        PendingIntent pi = openAppIntent(context);
        rv.setOnClickPendingIntent(R.id.widget_root, pi);
        rv.setPendingIntentTemplate(R.id.widget_list, pi);

        mgr.updateAppWidget(appWidgetId, rv);
        mgr.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_list);
    }

    // --- Alarme de bascule automatique -------------------------------------

    private static PendingIntent alarmIntent(Context context) {
        Intent i = new Intent(context, PlanningWidgetProvider.class)
                .setAction(ACTION_REFRESH);
        return PendingIntent.getBroadcast(
                context, ALARM_REQUEST_CODE, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void scheduleNextFlip(Context context) {
        AlarmManager am = context.getSystemService(AlarmManager.class);
        if (am == null) return;

        long at = WidgetRepository.nextFlipTime(context, System.currentTimeMillis());
        if (at <= 0L) {
            am.cancel(alarmIntent(context));
            return;
        }

        PendingIntent pi = alarmIntent(context);
        boolean canExact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                // Pas la permission d'alarme exacte : ~quelques minutes de retard possible.
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    private static void cancelAlarm(Context context) {
        AlarmManager am = context.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(alarmIntent(context));
    }
}
