package io.ionic.mauria.widget;

import android.widget.RemoteViews;

/**
 * Applique une {@link WidgetPalette} a des RemoteViews.
 *
 * Les couleurs des layouts XML ne sont que des valeurs par defaut (theme
 * clair) : tout ce qui doit suivre le theme est repeint ici a chaque rendu.
 *
 * Les fonds passent par setBackgroundResource et un drawable par theme, faute
 * de pouvoir les teinter avant l'API 31 (cf. WidgetPalette).
 */
final class WidgetSkin {

    private WidgetSkin() {
    }

    /** Fond general du widget. */
    static void root(RemoteViews rv, WidgetPalette p, int viewId) {
        rv.setInt(viewId, "setBackgroundResource", p.bgDrawable);
    }

    /** Carte blanche arrondie avec son ombre simulee. */
    static void card(RemoteViews rv, WidgetPalette p, int viewId) {
        rv.setInt(viewId, "setBackgroundResource", p.cardDrawable);
    }

    /** Pastille du type de cours / du type de note. */
    static void badge(RemoteViews rv, WidgetPalette p, int viewId) {
        rv.setInt(viewId, "setBackgroundResource", p.badgeDrawable);
        rv.setTextColor(viewId, p.text);
    }

    /**
     * Titre de section ("En ce moment", "Dernieres notes").
     *
     * Pas p.purple : sur les themes sombres le violet se confond avec le fond,
     * d'ou le champ dedie (cf. "text-mauria-purple dark:text-white" cote Webapp).
     */
    static void sectionTitle(RemoteViews rv, WidgetPalette p, int viewId) {
        rv.setTextColor(viewId, p.sectionTitle);
    }

    static void text(RemoteViews rv, WidgetPalette p, int viewId) {
        rv.setTextColor(viewId, p.text);
    }

    static void muted(RemoteViews rv, WidgetPalette p, int viewId) {
        rv.setTextColor(viewId, p.muted);
    }

    /** Ligne d'horaire : texte attenue + icone horloge tintee. */
    static void time(RemoteViews rv, WidgetPalette p, int viewId) {
        rv.setTextColor(viewId, p.muted);
        rv.setTextViewCompoundDrawablesRelative(viewId, p.clockIcon, 0, 0, 0);
    }

    /** Ligne de salle : texte attenue + icone epingle tintee. */
    static void location(RemoteViews rv, WidgetPalette p, int viewId) {
        rv.setTextColor(viewId, p.muted);
        rv.setTextViewCompoundDrawablesRelative(viewId, p.pinIcon, 0, 0, 0);
    }

    /** Trait de separation plein. */
    static void divider(RemoteViews rv, WidgetPalette p, int viewId) {
        rv.setInt(viewId, "setBackgroundColor", p.divider);
    }
}
