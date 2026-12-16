package io.ionic.mauria.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

import io.ionic.mauria.MainActivity;
import io.ionic.mauria.R;

/**
 * Widget "Moyenne du semestre" — reprend la synthese de la page /grades :
 * moyenne generale, ecart avec la classe, sparkline d'evolution, et les
 * dernieres notes. Adaptatif : selon la taille on masque l'ecart puis le
 * graphique (les dernieres notes restent affichees en priorite).
 *
 * Donnees poussees par la Webapp ({@link MauriaWidgetPlugin#updateGrades}),
 * lues par {@link GradesRepository}.
 */
public class GradesWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_REFRESH = "io.ionic.mauria.widget.REFRESH_GRADES";

    /** En dessous (~2 colonnes) : pas de moyenne de classe dans l'entete, ni
     * de badge de matiere dans la liste. */
    private static final int COMPACT_MAX_WIDTH_DP = 220;
    /** En dessous (~1 rangee) : moyenne retrecie pour tenir sur une ligne. */
    private static final int ULTRA_MAX_HEIGHT_DP = 120;
    /** En dessous (~1 rangee) : la liste des dernieres notes ne tient pas. */
    private static final int TINY_MAX_HEIGHT_DP = 120;
    /** A partir de la (~4 colonnes) : graphique affiche a droite des moyennes,
     * et intitules de notes complets dans la liste.
     * Mesure sur l'emulateur : 78dp (1 col), 172 (2), 266 (3), 360 (4) —
     * le seuil doit donc tomber entre 266 et 360, pas sur la formule
     * "70*n - 30" documentee, que les launchers ne respectent pas. */
    private static final int WIDE_MIN_WIDTH_DP = 300;

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) updateWidget(context, mgr, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager mgr,
                                          int appWidgetId, Bundle newOptions) {
        updateWidget(context, mgr, appWidgetId);
        mgr.notifyAppWidgetViewDataChanged(appWidgetId, R.id.grades_list);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String a = intent.getAction();
        if (ACTION_REFRESH.equals(a)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)
                || Intent.ACTION_BOOT_COMPLETED.equals(a)) {
            refreshAll(context);
        }
    }

    static void refreshAll(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(
                new ComponentName(context, GradesWidgetProvider.class));
        for (int id : ids) updateWidget(context, mgr, id);
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.grades_list);
    }

    private static int dim(AppWidgetManager mgr, int id, String key) {
        Bundle o = mgr.getAppWidgetOptions(id);
        return o == null ? 0 : o.getInt(key, 0);
    }

    static void updateWidget(Context context, AppWidgetManager mgr, int appWidgetId) {
        GradesRepository.Snapshot snap = GradesRepository.load(context);

        int wDp = dim(mgr, appWidgetId, AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
        int hDp = dim(mgr, appWidgetId, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT);
        boolean compact = wDp > 0 && wDp < COMPACT_MAX_WIDTH_DP;
        boolean ultra = hDp > 0 && hDp < ULTRA_MAX_HEIGHT_DP;
        boolean tiny = hDp > 0 && hDp < TINY_MAX_HEIGHT_DP;
        boolean wide = wDp >= WIDE_MIN_WIDTH_DP;

        // 2 colonnes et pas la place de la liste : la moyenne resterait seule,
        // centree dans du vide. On empile la moyenne de classe dessous.
        boolean stacked = compact && tiny;

        RemoteViews rv = new RemoteViews(context.getPackageName(),
                stacked ? R.layout.widget_grades_stack : R.layout.widget_grades);

        WidgetPalette p = WidgetTheme.palette(context);
        WidgetSkin.root(rv, p, R.id.grades_root);
        WidgetSkin.muted(rv, p, R.id.grades_title);
        WidgetSkin.muted(rv, p, R.id.grades_scale);
        WidgetSkin.muted(rv, p, R.id.grades_class_label);
        WidgetSkin.muted(rv, p, R.id.grades_class_value);
        WidgetSkin.muted(rv, p, R.id.grades_chart_min);
        WidgetSkin.muted(rv, p, R.id.grades_chart_max);
        WidgetSkin.muted(rv, p, R.id.grades_empty);
        WidgetSkin.sectionTitle(rv, p, R.id.grades_recent_label);
        WidgetSkin.divider(rv, p, R.id.grades_separator);

        // Les libelles du layout suivraient la langue du telephone (le launcher
        // inflate les RemoteViews) : on repose ceux qui dependent de la langue
        // de l'app.
        Context loc = WidgetLocale.localized(context);
        rv.setTextViewText(R.id.grades_title, loc.getString(R.string.widget_grades_title));
        rv.setTextViewText(R.id.grades_class_label,
                loc.getString(R.string.widget_grades_class_label));
        rv.setTextViewText(R.id.grades_recent_label,
                loc.getString(R.string.widget_grades_recent));
        rv.setTextViewText(R.id.grades_empty, loc.getString(R.string.widget_grades_empty));

        // En 1 rangee : moyenne plus petite pour que "Moyenne 13,42 /20" tienne.
        if (ultra) {
            rv.setTextViewTextSize(R.id.grades_value,
                    android.util.TypedValue.COMPLEX_UNIT_SP, 22f);
        }

        // Ouvre l'app au tap.
        Intent open = new Intent(context, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(context, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.grades_root, pi);
        rv.setPendingIntentTemplate(R.id.grades_list, pi);

        if (!snap.hasData) {
            rv.setViewVisibility(R.id.grades_value, View.GONE);
            rv.setViewVisibility(R.id.grades_scale, View.GONE);
            rv.setViewVisibility(R.id.grades_separator, View.GONE);
            rv.setViewVisibility(R.id.grades_class_block, View.GONE);
            rv.setViewVisibility(R.id.grades_chart_box, View.GONE);
            rv.setViewVisibility(R.id.grades_recent_label, View.GONE);
            rv.setViewVisibility(R.id.grades_list, View.GONE);
            rv.setViewVisibility(R.id.grades_content_area, View.VISIBLE);
            rv.setViewVisibility(R.id.grades_empty, View.VISIBLE);
            mgr.updateAppWidget(appWidgetId, rv);
            return;
        }
        rv.setViewVisibility(R.id.grades_empty, View.GONE);

        // --- Moyenne perso + moyenne de classe (facon carte "AveragesComparison"
        // de la Webapp : deux valeurs cote a cote, pas un simple ecart). ---
        rv.setViewVisibility(R.id.grades_value, View.VISIBLE);
        rv.setViewVisibility(R.id.grades_scale, View.VISIBLE);
        rv.setTextViewText(R.id.grades_value,
                GradesRepository.formatAvg(context, snap.overallStudent));
        rv.setTextViewText(R.id.grades_scale,
                "/" + (int) snap.scale);

        boolean hasClassAvg = !Float.isNaN(snap.overallClass);
        int accent = hasClassAvg ? (snap.aboveClass() ? p.good : p.bad) : p.accent;
        rv.setTextColor(R.id.grades_value, accent);

        // En empile la largeur n'est plus disputee : la comparaison revient.
        boolean showClassAvg = (stacked || !compact) && hasClassAvg;
        rv.setViewVisibility(R.id.grades_separator, showClassAvg ? View.VISIBLE : View.GONE);
        rv.setViewVisibility(R.id.grades_class_block, showClassAvg ? View.VISIBLE : View.GONE);
        if (showClassAvg) {
            rv.setTextViewText(R.id.grades_class_value,
                    GradesRepository.formatAvg(context, snap.overallClass));
        }

        // Liste des dernieres notes des la hauteur 2 : en hauteur 1 il n'y a
        // pas la place de l'empiler sous les moyennes.
        boolean showList = !tiny && !snap.recent.isEmpty();

        // Le graphique reste toujours a droite des moyennes, quelle que soit
        // la hauteur ; seule la largeur (>= 4 colonnes) le conditionne.
        boolean showChart = wide && GradesChart.hasEnoughData(snap);
        rv.setViewVisibility(R.id.grades_chart_box,
                showChart ? View.VISIBLE : View.GONE);
        if (showChart) {
            // Rendu a ~2x de la taille reelle de l'ImageView : elle occupe la
            // largeur restante apres les deux blocs de moyenne (~230dp), et le
            // fitXY compresserait le trace si le bitmap etait bien plus large.
            int chartDp = Math.max(80, (wDp > 0 ? wDp : 360) - 230);
            Bitmap chart = GradesChart.render(snap, chartDp * 2, 80, accent,
                    withAlpha(p.muted, 0x99), p.muted);
            rv.setImageViewBitmap(R.id.grades_chart_beside, chart);
            int[] axis = GradesChart.bounds(snap);
            rv.setTextViewText(R.id.grades_chart_min, String.valueOf(axis[0]));
            rv.setTextViewText(R.id.grades_chart_max, String.valueOf(axis[1]));
        }

        // --- Dernieres notes ---
        rv.setViewVisibility(R.id.grades_recent_label, showList ? View.VISIBLE : View.GONE);
        rv.setViewVisibility(R.id.grades_list, showList ? View.VISIBLE : View.GONE);
        if (showList) {
            Intent svc = new Intent(context, GradesWidgetService.class);
            svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
            svc.putExtra(GradesWidgetService.EXTRA_SHORT_TITLE, !wide);
            svc.putExtra(GradesWidgetService.EXTRA_HIDE_BADGE, compact);
            // L'URI encode les extras : deux mises en page differentes donnent
            // deux adaptateurs distincts, sinon le premier resterait en place.
            svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
            rv.setRemoteAdapter(R.id.grades_list, svc);
        }

        // Widget tres bas (1 rangee) : la liste ne tient pas, on masque toute
        // la zone de contenu pour que le header (moyennes + graphique) se
        // centre verticalement au lieu de rester colle en haut avec du vide.
        rv.setViewVisibility(R.id.grades_content_area,
                showList ? View.VISIBLE : View.GONE);

        mgr.updateAppWidget(appWidgetId, rv);
        mgr.notifyAppWidgetViewDataChanged(appWidgetId, R.id.grades_list);
    }

    private static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }
}
