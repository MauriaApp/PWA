package io.ionic.mauria.widget;

import android.content.Context;
import android.content.Intent;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import java.util.ArrayList;
import java.util.List;

import io.ionic.mauria.R;

/** Lignes de la liste "Dernieres notes" du widget de notes. */
public class GradesWidgetService extends RemoteViewsService {

    /** Widget trop etroit pour l'intitule complet de l'epreuve. */
    static final String EXTRA_SHORT_TITLE = "io.ionic.mauria.SHORT_TITLE";
    /** Widget trop etroit pour le badge de matiere. */
    static final String EXTRA_HIDE_BADGE = "io.ionic.mauria.HIDE_BADGE";

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext(),
                intent.getBooleanExtra(EXTRA_SHORT_TITLE, false),
                intent.getBooleanExtra(EXTRA_HIDE_BADGE, false));
    }

    static class Factory implements RemoteViewsService.RemoteViewsFactory {
        private final Context context;
        private final boolean shortTitle;
        private final boolean hideBadge;
        private List<RecentGrade> items = new ArrayList<>();
        // Relu a chaque onDataSetChanged : un changement de theme redessine la liste.
        private WidgetPalette palette;

        Factory(Context context, boolean shortTitle, boolean hideBadge) {
            this.context = context;
            this.shortTitle = shortTitle;
            this.hideBadge = hideBadge;
        }

        private void reload() {
            items = GradesRepository.load(context).recent;
            palette = WidgetTheme.palette(context);
        }

        @Override public void onCreate() { reload(); }
        @Override public void onDataSetChanged() { reload(); }
        @Override public void onDestroy() { items.clear(); }
        @Override public int getCount() { return items.size(); }
        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public long getItemId(int position) { return position; }
        @Override public boolean hasStableIds() { return false; }

        @Override
        public RemoteViews getViewAt(int position) {
            RecentGrade g = items.get(position);
            RemoteViews rv = new RemoteViews(context.getPackageName(),
                    R.layout.widget_grade_item);

            WidgetPalette p = palette != null ? palette : WidgetTheme.palette(context);
            WidgetSkin.card(rv, p, R.id.item_grade_root);
            WidgetSkin.muted(rv, p, R.id.item_grade_coef);
            WidgetSkin.muted(rv, p, R.id.item_grade_avg);
            WidgetSkin.muted(rv, p, R.id.item_grade_date);
            WidgetSkin.text(rv, p, R.id.item_grade_subject);
            WidgetSkin.badge(rv, p, R.id.item_grade_badge);

            rv.setTextViewText(R.id.item_grade_value,
                    GradesRepository.formatCardGrade(context, g.value));
            rv.setTextColor(R.id.item_grade_value, g.isGood() ? p.good : p.bad);

            if (Float.isNaN(g.coefficient)) {
                rv.setViewVisibility(R.id.item_grade_coef, View.GONE);
            } else {
                rv.setViewVisibility(R.id.item_grade_coef, View.VISIBLE);
                rv.setTextViewText(R.id.item_grade_coef,
                        "×" + GradesRepository.formatGrade(context, g.coefficient));
            }

            if (Float.isNaN(g.classAvg)) {
                rv.setViewVisibility(R.id.item_grade_avg, View.GONE);
            } else {
                rv.setViewVisibility(R.id.item_grade_avg, View.VISIBLE);
                rv.setTextViewText(R.id.item_grade_avg,
                        WidgetLocale.localized(context).getString(
                                R.string.widget_grades_avg_short,
                                GradesRepository.formatCardGrade(context, g.classAvg)));
            }

            rv.setTextViewText(R.id.item_grade_subject,
                    shortTitle ? shorten(g.subject) : g.subject);
            if (hideBadge) {
                // ~2 colonnes : meme raccourci, il reste une cinquantaine de dp
                // pour l'intitule. setTextViewTextSize marche sur toutes les
                // versions, contrairement a setViewLayoutWidth (API 31+).
                rv.setTextViewTextSize(R.id.item_grade_subject,
                        TypedValue.COMPLEX_UNIT_SP, 13f);
            }

            boolean hasBadge = !hideBadge && g.badge != null && !g.badge.isEmpty();
            rv.setViewVisibility(R.id.item_grade_badge,
                    hasBadge ? View.VISIBLE : View.GONE);
            if (hasBadge) rv.setTextViewText(R.id.item_grade_badge, g.badge);

            String date = GradesRepository.formatShortDate(context, g.date);
            rv.setViewVisibility(R.id.item_grade_date,
                    date.isEmpty() ? View.GONE : View.VISIBLE);
            rv.setTextViewText(R.id.item_grade_date, date);

            rv.setOnClickFillInIntent(R.id.item_grade_root, new Intent());
            return rv;
        }

        /**
         * "Partiel 2 de Physique N°2" / "Partiel 2 d'informatique" ->
         * "Partiel 2" : sur un widget etroit l'intitule complet est de toute
         * facon tronque par l'ellipse.
         */
        private static String shorten(String title) {
            int de = title.indexOf(" de ");
            int dApostrophe = title.indexOf(" d'");
            int cut;
            if (de < 0) cut = dApostrophe;
            else if (dApostrophe < 0) cut = de;
            else cut = Math.min(de, dApostrophe);
            return cut > 0 ? title.substring(0, cut) : title;
        }
    }
}
