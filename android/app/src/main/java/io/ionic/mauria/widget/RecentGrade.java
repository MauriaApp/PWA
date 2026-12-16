package io.ionic.mauria.widget;

/** Une note recente prete a afficher dans le widget. */
public class RecentGrade {
    public final String subject;   // intitule de l'epreuve
    public final String badge;     // type de note (LV2, partiel...), null si inconnu
    public final float value;
    public final float scale;      // 10 ou 20
    public final float classAvg;   // NaN si inconnue
    public final float coefficient; // NaN si inconnu
    public final String date;      // ISO "YYYY-MM-DD", null si inconnue

    public RecentGrade(String subject, String badge, float value, float scale,
                        float classAvg, float coefficient, String date) {
        this.subject = subject;
        this.badge = badge;
        this.value = value;
        this.scale = scale;
        this.classAvg = classAvg;
        this.coefficient = coefficient;
        this.date = date;
    }

    /** true si la note est >= a la moyenne de classe (ou si pas de moyenne). */
    public boolean isGood() {
        return Float.isNaN(classAvg) || value >= classAvg;
    }
}
