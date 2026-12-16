package io.ionic.mauria.widget;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Theme courant des widgets.
 *
 * La Webapp le pousse via {@link MauriaWidgetPlugin#updateTheme} des que
 * l'utilisateur en change ({@code ThemeProvider}, cle "theme" du localStorage),
 * et on le persiste ici : un widget redessine apres un reboot doit retrouver le
 * bon theme sans que l'app ait ete rouverte.
 *
 * Les couleurs elles-memes vivent dans {@link WidgetPalette}, genere depuis le
 * CSS de la Webapp.
 */
public class WidgetTheme {

    private static final String KEY_THEME = "theme";

    /** Repli quand l'app n'a encore rien pousse (widget pose avant le 1er lancement). */
    private static final String DEFAULT_THEME = "light";

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(WidgetRepository.PREFS, Context.MODE_PRIVATE);
    }

    /** Retient le theme choisi. Renvoie false si le nom est vide. */
    public static boolean save(Context context, String theme) {
        if (theme == null || theme.trim().isEmpty()) return false;
        prefs(context).edit().putString(KEY_THEME, theme.trim()).apply();
        return true;
    }

    /** Palette a utiliser pour dessiner. Jamais null. */
    public static WidgetPalette palette(Context context) {
        return WidgetPalette.of(prefs(context).getString(KEY_THEME, DEFAULT_THEME));
    }
}
