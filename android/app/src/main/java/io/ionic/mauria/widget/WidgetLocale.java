package io.ionic.mauria.widget;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.LocaleList;

import java.util.Locale;

/**
 * Langue courante des widgets.
 *
 * La Webapp la pousse via {@link MauriaWidgetPlugin#updateLanguage} des que
 * l'utilisateur en change ({@code applyLocale} cote Webapp, code i18n
 * "fr" / "en" / "es"), et on la persiste ici : un widget redessine apres un
 * reboot doit retrouver la bonne langue sans que l'app ait ete rouverte.
 *
 * Les traductions elles-memes vivent dans res/values(-en|-es)/widget.xml ;
 * {@link #localized} donne un Context configure sur cette langue pour les
 * resoudre, independamment de la langue du telephone.
 */
public class WidgetLocale {

    private static final String KEY_LANGUAGE = "language";

    /** Repli quand l'app n'a encore rien pousse : la langue historique du widget. */
    private static final String DEFAULT_LANGUAGE = "fr";

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(WidgetRepository.PREFS, Context.MODE_PRIVATE);
    }

    /** Retient la langue choisie. Renvoie false si le code est vide ou inconnu. */
    public static boolean save(Context context, String language) {
        if (language == null) return false;
        String code = normalize(language);
        if (code == null) return false;
        prefs(context).edit().putString(KEY_LANGUAGE, code).apply();
        return true;
    }

    /** Code i18n courant ("fr" / "en" / "es"). */
    public static String language(Context context) {
        return normalize(prefs(context).getString(KEY_LANGUAGE, DEFAULT_LANGUAGE));
    }

    /** java.util.Locale correspondante, pour les formats de date et de nombre. */
    public static Locale locale(Context context) {
        return new Locale(language(context));
    }

    /**
     * Context dont les ressources sont resolues dans la langue de l'app :
     * {@code localized(ctx).getString(R.string...)} rend le libelle traduit,
     * alors que le Context brut suivrait la langue du telephone.
     */
    public static Context localized(Context context) {
        Configuration config = new Configuration();
        config.setLocale(locale(context));
        config.setLocales(new LocaleList(locale(context)));
        return context.createConfigurationContext(config);
    }

    /** "en-US" -> "en", "fr" -> "fr" ; null si le code n'est pas gere. */
    private static String normalize(String language) {
        if (language == null) return DEFAULT_LANGUAGE;
        String code = language.trim().toLowerCase(Locale.ROOT);
        if (code.startsWith("en")) return "en";
        if (code.startsWith("es")) return "es";
        if (code.startsWith("fr")) return "fr";
        return null;
    }
}
