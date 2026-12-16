package io.ionic.mauria.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

import io.ionic.mauria.MainActivity;
import io.ionic.mauria.R;

/**
 * Widget "Semaine" — la vue timeGridWeek de la Webapp reduite a sa grille :
 * une colonne par jour, un bloc colore par cours, sans aucun texte dedans.
 *
 * Il lit le *meme* payload que {@link PlanningWidgetProvider} (la Webapp pousse
 * deja toute la semaine, cf. buildWidgetLessons), donc aucun nouveau pont
 * Capacitor : {@link WidgetRepository#lessonsBetween} filtre la semaine en cours.
 *
 * Le rendu vit dans {@link WeekWidgetRenderer} (Canvas -> Bitmap).
 */
public class WeekWidgetProvider extends AppWidgetProvider {

    /** Forcer un rafraichissement (push Webapp, changement de jour, adb). */
    public static final String ACTION_REFRESH = "io.ionic.mauria.widget.REFRESH_WEEK";

    /** Taille de repli quand le launcher ne rapporte pas encore les options (4x2). */
    private static final int FALLBACK_WIDTH_DP = 250;
    private static final int FALLBACK_HEIGHT_DP = 110;

    /** Le bitmap est dessine dans le padding du layout, a retrancher. */
    private static final int PADDING_DP = 20;

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            updateWidget(context, mgr, id);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager mgr,
                                          int appWidgetId, Bundle newOptions) {
        // Le bitmap est calcule pour une taille donnee : il faut le redessiner.
        updateWidget(context, mgr, appWidgetId);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (ACTION_REFRESH.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            refreshAll(context);
        }
    }

    /** Redessine tous les widgets semaine. */
    static void refreshAll(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        for (int id : mgr.getAppWidgetIds(
                new ComponentName(context, WeekWidgetProvider.class))) {
            updateWidget(context, mgr, id);
        }
    }

    private static int optionDp(AppWidgetManager mgr, int appWidgetId, String key, int fallback) {
        Bundle opts = mgr.getAppWidgetOptions(appWidgetId);
        int value = opts == null ? 0 : opts.getInt(key, 0);
        return value > 0 ? value : fallback;
    }

    static void updateWidget(Context context, AppWidgetManager mgr, int appWidgetId) {
        // En portrait le launcher rapporte la largeur mini et la hauteur maxi.
        int widthDp = optionDp(mgr, appWidgetId,
                AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, FALLBACK_WIDTH_DP);
        int heightDp = optionDp(mgr, appWidgetId,
                AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, FALLBACK_HEIGHT_DP);

        WeekWidgetRenderer.Result rendered = WeekWidgetRenderer.render(context,
                Math.max(1, widthDp - PADDING_DP),
                Math.max(1, heightDp - PADDING_DP));

        RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_week);
        WidgetPalette p = WidgetTheme.palette(context);
        WidgetSkin.root(rv, p, R.id.widget_week_root);
        WidgetSkin.muted(rv, p, R.id.widget_week_empty);
        // Le libelle du layout suivrait la langue du telephone : on le repose
        // dans la langue de l'app (cf. WidgetLocale).
        rv.setTextViewText(R.id.widget_week_empty,
                WidgetLocale.localized(context).getString(R.string.widget_week_empty));

        if (rendered.empty || rendered.bitmap == null) {
            rv.setViewVisibility(R.id.widget_week_image, View.GONE);
            rv.setViewVisibility(R.id.widget_week_empty, View.VISIBLE);
        } else {
            rv.setViewVisibility(R.id.widget_week_empty, View.GONE);
            rv.setViewVisibility(R.id.widget_week_image, View.VISIBLE);
            rv.setImageViewBitmap(R.id.widget_week_image, rendered.bitmap);
        }

        Intent open = new Intent(context, MainActivity.class);
        rv.setOnClickPendingIntent(R.id.widget_week_root, PendingIntent.getActivity(
                context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        mgr.updateAppWidget(appWidgetId, rv);
    }
}
