package io.ionic.mauria.widget;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import io.ionic.mauria.R;

/**
 * Source de données du widget.
 *
 * La Webapp pousse, via le plugin Capacitor {@link MauriaWidgetPlugin}, la liste
 * des cours du jour + lendemain (déjà parsés par Webapp/src/lib/utils/home.ts,
 * avec leurs horaires en epoch millis). On ne stocke que ça.
 *
 * Le partage passé / en cours / à venir est recalculé ICI à chaque rendu en
 * fonction de l'heure courante — c'est ce qui permet au widget d'avancer tout
 * seul quand on passe au cours suivant, sans que l'app soit ouverte
 * ({@link PlanningWidgetProvider} programme une alarme sur la prochaine bascule).
 *
 * Format stocké (clé {@link #KEY_PAYLOAD}) :
 * <pre>
 * { "lessons": [ { "title", "type", "location", "time", "startMs", "endMs" }, ... ] }
 * </pre>
 * (trié par startMs croissant)
 */
public class WidgetRepository {

    public static final String PREFS = "mauria_widget";
    public static final String KEY_PAYLOAD = "planning_payload";
    public static final String KEY_UPDATED_AT = "planning_updated_at";

    public static class Snapshot {
        public WidgetLesson current;                       // null si pause / hors cours
        public List<WidgetLesson> upcoming = new ArrayList<>();
    }

    private static class Item {
        String title, type, location, time;
        long startMs, endMs;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Écrit le payload reçu de la Webapp. Renvoie false si le JSON est invalide. */
    public static boolean save(Context context, String payloadJson) {
        try {
            new JSONObject(payloadJson);
        } catch (Exception e) {
            return false;
        }
        prefs(context).edit()
                .putString(KEY_PAYLOAD, payloadJson)
                .putLong(KEY_UPDATED_AT, System.currentTimeMillis())
                .apply();
        return true;
    }

    public static Snapshot load(Context context) {
        return split(readItems(context), System.currentTimeMillis());
    }

    /** Prochain instant (epoch millis) où l'affichage doit changer, ou 0 si aucun. */
    public static long nextFlipTime(Context context, long now) {
        long next = 0L;
        for (Item it : readItems(context)) {
            if (it.startMs > now && (next == 0L || it.startMs < next)) next = it.startMs;
            if (it.endMs > now && (next == 0L || it.endMs < next)) next = it.endMs;
        }
        return next;
    }

    private static Snapshot split(List<Item> items, long now) {
        Snapshot s = new Snapshot();
        // La liste "à venir" se limite à aujourd'hui + demain, comme l'accueil
        // de la Webapp (current / today / tomorrow) : sans borne, le widget
        // laissait filer des semaines de cours. La vue semaine lit le payload
        // complet via lessonsBetween(), indépendamment de ce partage.
        java.util.Calendar horizon = java.util.Calendar.getInstance();
        horizon.add(java.util.Calendar.DAY_OF_YEAR, 1);
        horizon.set(java.util.Calendar.HOUR_OF_DAY, 23);
        horizon.set(java.util.Calendar.MINUTE, 59);
        horizon.set(java.util.Calendar.SECOND, 59);
        horizon.set(java.util.Calendar.MILLISECOND, 999);
        long limit = horizon.getTimeInMillis();
        for (Item it : items) {
            if (now >= it.startMs && now < it.endMs) {
                s.current = toLesson(it);
            } else if (it.startMs > now && it.startMs <= limit) {
                s.upcoming.add(toLesson(it));
            }
            // sinon : cours passé, ou au-delà de demain -> ignoré
        }
        return s;
    }

    private static List<Item> readItems(Context context) {
        List<Item> out = new ArrayList<>();
        String raw = prefs(context).getString(KEY_PAYLOAD, null);
        if (raw == null) return out;
        try {
            JSONArray arr = new JSONObject(raw).optJSONArray("lessons");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Item it = new Item();
                it.title = o.optString("title", "");
                it.type = o.optString("type", "");
                it.location = o.optString("location", "");
                it.time = o.optString("time", "");
                it.startMs = o.optLong("startMs", 0L);
                it.endMs = o.optLong("endMs", 0L);
                if (it.endMs > it.startMs) out.add(it);
            }
        } catch (Exception ignored) {
            // payload corrompu -> liste vide
        }
        return out;
    }

    private static WidgetLesson toLesson(Item it) {
        return new WidgetLesson(it.title, it.type, it.time, it.location, it.startMs, it.endMs);
    }

    /**
     * Tous les cours qui chevauchent [fromMs, toMs[, tries par debut croissant.
     * Sert a la vue semaine, qui affiche aussi les jours deja passes — contrairement
     * a {@link #load} qui ne garde que le present et le futur.
     */
    public static List<WidgetLesson> lessonsBetween(Context context, long fromMs, long toMs) {
        List<WidgetLesson> out = new ArrayList<>();
        for (Item it : readItems(context)) {
            if (it.endMs > fromMs && it.startMs < toMs) out.add(toLesson(it));
        }
        java.util.Collections.sort(out, (a, b) -> Long.compare(a.startMs, b.startMs));
        return out;
    }

    /**
     * Titre à afficher. En mode étroit ({@code shorten}), on ne garde que la
     * partie avant " - " (ex. "Mathématiques - Analyse 2" -> "Mathématiques").
     */
    public static String displayTitle(String title, boolean shorten) {
        if (title == null) return "";
        if (!shorten) return title;
        int i = title.indexOf(" - ");
        return (i >= 0 ? title.substring(0, i) : title).trim();
    }

    /**
     * Libellé court du type de cours. Miroir de formatLessonType() cote Webapp,
     * dont les libellés vivent dans homePage.lessonTypes (src/locales/) : les
     * traductions correspondantes vivent dans res/values(-en|-es)/widget.xml,
     * resolues dans la langue de l'app (cf. {@link WidgetLocale}) — garder les
     * deux identiques, sinon le widget et l'app ne nomment pas pareil le même
     * cours.
     *
     * Renvoie le code tel quel s'il est inconnu — les appelants s'en servent
     * pour detecter qu'il n'y avait rien a traduire.
     */
    public static String formatType(Context context, String type) {
        if (type == null) return "";
        Context loc = WidgetLocale.localized(context);
        switch (type.toUpperCase(java.util.Locale.ROOT)) {
            case "COURS_TD":
                return loc.getString(R.string.widget_type_cours_td);
            case "DS_SURV":
                return loc.getString(R.string.widget_type_ds_surv);
            case "AUTO_GERE":
                return loc.getString(R.string.widget_type_auto_gere);
            default:
                return type;
        }
    }

    /** Aligné sur formatLessonLocation() : ne garde que la partie avant " - ". */
    public static String formatLocation(String location) {
        if (location == null) return "";
        int i = location.indexOf(" - ");
        return (i >= 0 ? location.substring(0, i) : location).trim();
    }
}
