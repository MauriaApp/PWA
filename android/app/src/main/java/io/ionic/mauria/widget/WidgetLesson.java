package io.ionic.mauria.widget;

/** Un cours prêt à afficher dans le widget (déjà parsé, façon PreparedLesson de la Webapp). */
public class WidgetLesson {
    public final String title;
    public final String type;      // COURS_TD, DS_SURV… (libellé court pour le badge)
    public final String time;      // "11:30 - 13:00"
    public final String location;  // salle / bâtiment
    public final long startMs;     // début, epoch millis (pour distinguer aujourd'hui / demain)
    public final long endMs;       // fin, epoch millis (hauteur du bloc dans la vue semaine)

    public WidgetLesson(String title, String type, String time, String location,
                        long startMs, long endMs) {
        this.title = title;
        this.type = type;
        this.time = time;
        this.location = location;
        this.startMs = startMs;
        this.endMs = endMs;
    }
}
