package io.ionic.mauria.widget;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Donnees du widget de notes, poussees par la Webapp via
 * {@link MauriaWidgetPlugin#updateGrades} (page /grades, semestre courant).
 *
 * Payload stocke (cle {@link #KEY_PAYLOAD}) :
 * <pre>
 * {
 *   "scale": 20,
 *   "overallStudent": 13.4 | null,
 *   "overallClass":   12.1 | null,
 *   "evolution": [ { "student": 13.1|null, "class": 12.0|null }, ... ],  // chronologique
 *   "recent":    [ { "subject", "badge"|null, "value", "scale", "classAvg"|null,
 *                     "coefficient"|null, "date"|null (ISO) }, ... ], // recentes -> anciennes
 *   "bySubject": [ { "subject", "student"|null, "class"|null }, ... ]
 * }
 * </pre>
 */
public class GradesRepository {

    public static final String PREFS = "mauria_widget";
    public static final String KEY_PAYLOAD = "grades_payload";
    public static final String KEY_UPDATED_AT = "grades_updated_at";

    public static class SubjectAvg {
        public String subject;
        public float student;   // NaN si inconnu
        public float clazz;     // NaN si inconnu
    }

    public static class Snapshot {
        public boolean hasData;
        public float scale = 20f;
        public float overallStudent = Float.NaN;
        public float overallClass = Float.NaN;
        public float[] evoStudent = new float[0];   // peut contenir des NaN
        public float[] evoClass = new float[0];
        public List<RecentGrade> recent = new ArrayList<>();
        public List<SubjectAvg> subjects = new ArrayList<>();

        public boolean aboveClass() {
            return !Float.isNaN(overallStudent) && !Float.isNaN(overallClass)
                    && overallStudent >= overallClass;
        }

        public float delta() {
            return overallStudent - overallClass;
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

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
        Snapshot s = new Snapshot();
        String raw = prefs(context).getString(KEY_PAYLOAD, null);
        if (raw == null) return s;

        try {
            JSONObject root = new JSONObject(raw);
            s.scale = (float) root.optDouble("scale", 20);
            s.overallStudent = optFloat(root, "overallStudent");
            s.overallClass = optFloat(root, "overallClass");

            JSONArray evo = root.optJSONArray("evolution");
            if (evo != null) {
                s.evoStudent = new float[evo.length()];
                s.evoClass = new float[evo.length()];
                for (int i = 0; i < evo.length(); i++) {
                    JSONObject p = evo.optJSONObject(i);
                    s.evoStudent[i] = p != null ? optFloat(p, "student") : Float.NaN;
                    s.evoClass[i] = p != null ? optFloat(p, "class") : Float.NaN;
                }
            }

            JSONArray rec = root.optJSONArray("recent");
            if (rec != null) {
                for (int i = 0; i < rec.length(); i++) {
                    JSONObject g = rec.optJSONObject(i);
                    if (g == null) continue;
                    s.recent.add(new RecentGrade(
                            g.optString("subject", ""),
                            g.isNull("badge") ? null : g.optString("badge", null),
                            (float) g.optDouble("value", Double.NaN),
                            (float) g.optDouble("scale", 20),
                            optFloat(g, "classAvg"),
                            optFloat(g, "coefficient"),
                            g.isNull("date") ? null : g.optString("date", null)));
                }
            }

            JSONArray subs = root.optJSONArray("bySubject");
            if (subs != null) {
                for (int i = 0; i < subs.length(); i++) {
                    JSONObject o = subs.optJSONObject(i);
                    if (o == null) continue;
                    SubjectAvg sa = new SubjectAvg();
                    sa.subject = o.optString("subject", "");
                    sa.student = optFloat(o, "student");
                    sa.clazz = optFloat(o, "class");
                    s.subjects.add(sa);
                }
            }

            s.hasData = !Float.isNaN(s.overallStudent) || !s.recent.isEmpty();
        } catch (Exception ignored) {
            return new Snapshot();
        }
        return s;
    }

    /** null / absent / non-numerique -> NaN. */
    private static float optFloat(JSONObject o, String key) {
        if (o.isNull(key)) return Float.NaN;
        double d = o.optDouble(key, Double.NaN);
        return Double.isNaN(d) ? Float.NaN : (float) d;
    }

    /**
     * "13.42" (une decimale) — style de la Webapp. Le separateur decimale
     * suit la langue de l'app (cf. {@link WidgetLocale}) : virgule en fr,
     * point en en.
     */
    public static String formatAvg(Context context, float v) {
        if (Float.isNaN(v)) return "–";
        return String.format(WidgetLocale.locale(context), "%.2f", v);
    }

    public static String formatGrade(Context context, float v) {
        if (Float.isNaN(v)) return "–";
        // entier si rond, sinon 1-2 decimales sans zeros inutiles
        if (v == Math.rint(v)) return String.valueOf((int) v);
        return String.format(WidgetLocale.locale(context), "%.2f", v)
                .replaceAll("0+$", "").replaceAll("[.,]$", "");
    }

    /**
     * Note affichee dans une carte : toujours au moins une decimale
     * (20 -> "20,0", 10,5 -> "10,5", 6,33 -> "6,33"), pour que la colonne de
     * gauche reste alignee d'une ligne a l'autre.
     */
    public static String formatCardGrade(Context context, float v) {
        if (Float.isNaN(v)) return "–";
        String s = String.format(WidgetLocale.locale(context), "%.2f", v);
        // Retire seulement le centieme nul : le dixieme est toujours garde.
        return s.endsWith("0") ? s.substring(0, s.length() - 1) : s;
    }

    public static String formatDelta(Context context, float v) {
        if (Float.isNaN(v)) return "";
        return String.format(WidgetLocale.locale(context), "%+.2f", v);
    }

    /** "3 mars" a partir d'une date ISO "YYYY-MM-DD", "" si invalide.
     * Le nom du mois suit la langue de l'app (cf. {@link WidgetLocale}). */
    public static String formatShortDate(Context context, String iso) {
        if (iso == null) return "";
        try {
            java.util.Date d = new java.text.SimpleDateFormat(
                    "yyyy-MM-dd", java.util.Locale.FRANCE).parse(iso);
            return new java.text.SimpleDateFormat(
                    "d MMM", WidgetLocale.locale(context)).format(d);
        } catch (Exception e) {
            return "";
        }
    }
}
