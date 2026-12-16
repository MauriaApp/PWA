package io.ionic.mauria.widget;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import java.util.ArrayList;
import java.util.List;

import io.ionic.mauria.R;

/**
 * Fournit tout le contenu scrollable du widget "Prochains cours" : le bloc
 * "En ce moment" (libelle + carte du cours en cours), puis la section
 * "Demain"/"À venir" (libelle + liste des cours). Tout vit dans la meme
 * ListView — une RemoteViews ne propose pas de ScrollView fiable avant
 * l'API 31 — donc tout defile ensemble, y compris le cours en cours.
 *
 * La carte du cours en cours reutilise le layout des autres cours
 * (widget_lesson_item.xml) : la mise en page est identique, seul l'ordre
 * change.
 */
public class PlanningWidgetService extends RemoteViewsService {

    /** Extra booleen : true quand le widget est trop etroit pour les details. */
    public static final String EXTRA_COMPACT = "io.ionic.mauria.widget.COMPACT";

    /** Extra booleen : true quand le titre du cours doit etre tronque avant " - ". */
    public static final String EXTRA_SHORT_TITLE = "io.ionic.mauria.widget.SHORT_TITLE";

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        boolean compact = intent != null && intent.getBooleanExtra(EXTRA_COMPACT, false);
        boolean shortTitle = intent != null && intent.getBooleanExtra(EXTRA_SHORT_TITLE, false);
        return new Factory(getApplicationContext(), compact, shortTitle);
    }

    /** Une ligne de la liste : soit un titre de section, soit un cours. */
    private static class Row {
        static final int TYPE_HEADER = 0;
        static final int TYPE_LESSON = 1;

        final int type;
        final int labelRes;         // TYPE_HEADER
        final WidgetLesson lesson; // TYPE_LESSON

        private Row(int type, int labelRes, WidgetLesson lesson) {
            this.type = type;
            this.labelRes = labelRes;
            this.lesson = lesson;
        }

        static Row header(int labelRes) {
            return new Row(TYPE_HEADER, labelRes, null);
        }

        static Row lesson(WidgetLesson lesson) {
            return new Row(TYPE_LESSON, 0, lesson);
        }
    }

    static class Factory implements RemoteViewsService.RemoteViewsFactory {
        private final Context context;
        private final boolean compact;
        private final boolean shortTitle;
        private List<Row> items = new ArrayList<>();
        // Relu a chaque onDataSetChanged : un changement de theme ou de langue
        // redessine la liste.
        private WidgetPalette palette;

        Factory(Context context, boolean compact, boolean shortTitle) {
            this.context = context;
            this.compact = compact;
            this.shortTitle = shortTitle;
        }

        @Override
        public void onCreate() {
            reload();
        }

        @Override
        public void onDataSetChanged() {
            reload();
        }

        private void reload() {
            WidgetRepository.Snapshot snap = WidgetRepository.load(context);
            items = new ArrayList<>();
            if (snap.current != null) {
                items.add(Row.header(R.string.widget_section_current));
                items.add(Row.lesson(snap.current));
            }
            if (!snap.upcoming.isEmpty()) {
                items.add(Row.header(upcomingLabel(snap.upcoming.get(0))));
                for (WidgetLesson l : snap.upcoming) {
                    items.add(Row.lesson(l));
                }
            }
            palette = WidgetTheme.palette(context);
        }

        /**
         * "Demain" uniquement si le prochain cours est bien le lendemain,
         * "À venir" sinon (il reste alors des cours aujourd'hui).
         */
        private int upcomingLabel(WidgetLesson first) {
            java.util.Calendar tomorrow = java.util.Calendar.getInstance();
            tomorrow.add(java.util.Calendar.DAY_OF_YEAR, 1);
            java.util.Calendar next = java.util.Calendar.getInstance();
            next.setTimeInMillis(first.startMs);
            boolean isTomorrow =
                    tomorrow.get(java.util.Calendar.YEAR) == next.get(java.util.Calendar.YEAR)
                    && tomorrow.get(java.util.Calendar.DAY_OF_YEAR)
                            == next.get(java.util.Calendar.DAY_OF_YEAR);
            return isTomorrow
                    ? R.string.widget_section_tomorrow
                    : R.string.widget_section_upcoming;
        }

        @Override
        public void onDestroy() {
            items.clear();
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 2;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean hasStableIds() {
            return false;
        }

        @Override
        public RemoteViews getViewAt(int position) {
            Row row = items.get(position);
            if (row.type == Row.TYPE_HEADER) {
                return headerView(row);
            }
            return lessonView(row.lesson);
        }

        private RemoteViews headerView(Row row) {
            RemoteViews rv = new RemoteViews(context.getPackageName(),
                    R.layout.widget_section_item);
            WidgetSkin.sectionTitle(rv, palette(), R.id.item_header);
            // Langue de l'app, pas celle du telephone (cf. WidgetLocale).
            rv.setTextViewText(R.id.item_header,
                    WidgetLocale.localized(context).getString(row.labelRes));
            rv.setOnClickFillInIntent(R.id.item_header, new Intent());
            return rv;
        }

        private RemoteViews lessonView(WidgetLesson l) {
            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_lesson_item);
            WidgetPalette p = palette();
            WidgetSkin.card(rv, p, R.id.item_root);
            WidgetSkin.text(rv, p, R.id.item_title);
            WidgetSkin.badge(rv, p, R.id.item_badge);
            WidgetSkin.time(rv, p, R.id.item_time);
            WidgetSkin.location(rv, p, R.id.item_location);
            rv.setTextViewText(R.id.item_title,
                    WidgetRepository.displayTitle(l.title, shortTitle));
            rv.setTextViewText(R.id.item_badge,
                    WidgetRepository.formatType(context, l.type));
            rv.setTextViewText(R.id.item_time, l.time);
            rv.setTextViewText(R.id.item_location,
                    WidgetRepository.formatLocation(l.location));
            rv.setViewVisibility(R.id.item_badge, compact ? View.GONE : View.VISIBLE);
            rv.setViewVisibility(R.id.item_location, compact ? View.GONE : View.VISIBLE);
            rv.setOnClickFillInIntent(R.id.item_root, new Intent());
            return rv;
        }

        private WidgetPalette palette() {
            return palette != null ? palette : WidgetTheme.palette(context);
        }
    }
}
