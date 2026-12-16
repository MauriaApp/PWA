package io.ionic.mauria.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.DisplayMetrics;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import io.ionic.mauria.R;

/**
 * Dessine la semaine facon vue "timeGridWeek" de la Webapp (PlanningPage +
 * planning.css), en beaucoup plus petit : une colonne par jour, un bloc colore
 * par cours, positionne proportionnellement a son horaire.
 *
 * Les blocs portent le nom de la matiere en abrege ("Maths", "Phys.", "Info")
 * tant que les colonnes sont assez larges — en pratique a partir de 3 colonnes
 * d'ecran. En 2 colonnes les blocs sont muets : un libelle tronque au hasard
 * serait moins lisible que la couleur seule. La gouttiere des heures, elle,
 * reste a toutes les tailles. Le type de cours reste
 * porte par la couleur, exactement comme en CSS cote Webapp
 * (defaut / .est-epreuve / *_AUTO_GERE_* / khölle). Ordre de z croissant :
 * blocs projet et auto-gere, cours standard, kholles, DS — un bloc dessine
 * plus tard passe devant ceux qu'il chevauche.
 *
 * Details repris de planning.css pour que ca "sente" le meme calendrier :
 * - la grille est posee sur la carte blanche (--planning-grid-background =
 *   hsl(--mauria-card)), coins arrondis facon "rounded-lg overflow-hidden" ;
 * - trait plein a chaque heure, trait *en tirets* a la demi-heure
 *   (.fc-timegrid-slot-minor { border-top-style: dashed }) ;
 * - colonne du jour teintee (--planning-today-background) ;
 * - blocs en degrade 45deg avec ombre portee, coins a 6px
 *   (.fc .fc-timegrid-event { border-radius: 6px }) ;
 * - libelles d'heure en semi-gras (.fc-timegrid-slot-label-cushion).
 *
 * Les RemoteViews ne savent pas positionner des vues en proportion, d'ou le
 * rendu Canvas -> Bitmap -> setImageViewBitmap().
 */
class WeekWidgetRenderer {

    /** Plage horaire par defaut quand la semaine est vide. */
    private static final int DEFAULT_FIRST_HOUR = 8;
    private static final int DEFAULT_LAST_HOUR = 18;

    /** Bornes dures, alignees sur slotMinTime / slotMaxTime de la Webapp. */
    private static final int CLAMP_FIRST_HOUR = 7;
    private static final int CLAMP_LAST_HOUR = 22;

    /** Amplitude minimale affichee, pour ne pas etirer une journee a un seul cours. */
    private static final int MIN_HOUR_SPAN = 5;

    /**
     * En dessous de cette largeur de colonne (dp) les blocs n'ont plus de
     * libelle du tout. Le seuil porte sur la colonne et non sur la largeur du
     * widget : une semaine avec samedi compte six colonnes au lieu de cinq, et
     * c'est la place par jour qui decide.
     *
     * Reperes mesures sur l'emulateur (grille 4 colonnes), en dp par jour
     * (5 jours / 6 jours), gouttiere des heures deduite :
     *   4 colonnes d'ecran -> 65 / 54  : libelles
     *   3 colonnes         -> 46 / 38  : libelles
     *   2 colonnes         -> 27 / 23  : muet
     *
     * En dessous du seuil, fitLabel ne produirait que des moignons du genre
     * "Ma." — moins lisibles que la couleur seule.
     */
    private static final int LABEL_MIN_COLUMN_WIDTH_DP = 34;

    /** En dessous de cette hauteur (px) par heure, on n'ecrit qu'une heure sur deux. */
    private static final float HOUR_LABEL_MIN_STEP_PX = 14f;

    /** Idem pour les tirets de demi-heure : inutiles si les heures sont deja serrees. */
    private static final float HALF_HOUR_MIN_STEP_PX = 22f;

    /**
     * La densite reelle peut monter a 3.5+ : on la plafonne, sinon le bitmap
     * depasse la limite de transaction des RemoteViews sur les grands widgets.
     */
    private static final float MAX_SCALE = 2f;

    /**
     * Plafond dur sur la surface du bitmap (~1,9 Mo en ARGB_8888). Un widget
     * etire au maximum (480x600dp) depasserait sinon largement la limite de
     * transaction. L'ImageView est en fitXY : on redessine juste moins fin.
     */
    private static final int MAX_PIXELS = 480_000;

    /** En dessous de cette hauteur de bloc (px) on n'ecrit rien dedans. */
    private static final float LABEL_MIN_BLOCK_HEIGHT_PX = 13f;

    /** Longueur minimale d'un libelle rogne : en dessous ca ne veut plus rien dire. */
    private static final int LABEL_MIN_CHARS = 3;

    /**
     * Nom court de la matiere affiche dans les blocs.
     *
     * Fork assume de gradeBadgeKeywordMap (Webapp, src/lib/utils/grades.ts) :
     * on reprend les *memes mots-cles dans le meme ordre*, mais pas les libelles
     * de gradesPage.subjects.*. Une colonne de la vue semaine fait ~45dp, ou
     * "Informatique" ou "Physique" ne rentrent jamais : ils seraient rognes en
     * "Informa." / "Physiq.", moins lisibles qu'une abreviation choisie. On
     * mappe donc vers la forme courte directement.
     *
     * A resynchroniser (les mots-cles, pas les libelles) si la liste bouge
     * cote Webapp.
     *
     * Tableau et pas Map : l'ordre compte, on prend le premier mot-cle contenu
     * dans le titre normalise.
     */
    private static final String[][] SUBJECT_KEYWORDS = {
            {"math", "Maths"},
            {"phys", "Phys."},
            {"optique", "Phys."},
            {"info", "Info"},
            {"prog", "Info"},
            {"web", "Info"},
            {"anglais", "Angl."},
            {"sii", "SII"},
            {"fhs", "FHS"},
            {"eps", "EPS"},
            {"lv2", "LV2"},
            {"langue vivante", "LV2"},
            {"tipe", "TIPE"},
            {"projet passion", "TIPE"},
            {"pix", "PIX"},
    };

    /**
     * Un titre qui n'est en fait qu'un code Aurion : "DS_SURV",
     * "TD_AUTO_GERE_PLANIFIE"… Aurion ne remplit pas toujours la ligne du nom
     * de la matiere, et parseFromTitle retombe alors sur le type.
     */
    private static final Pattern CODE_LIKE = Pattern.compile("[A-Z0-9]+(_[A-Z0-9]+)+");

    /** Mots ignores par le repli, quand aucun mot-cle ci-dessus ne matche. */
    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "de", "du", "des", "d", "le", "la", "les", "l", "et", "en", "a", "au", "aux",
            "cours", "td", "tp", "cm", "projet", "seance", "module", "ue"));

    /**
     * Instant de reference du rendu. Un seul appel pour toute la passe : les
     * bornes de la semaine, la colonne du jour et l'indicateur d'heure doivent
     * parler du meme instant, sinon un rendu lance a minuit pile peut tomber
     * sur deux jours differents.
     */
    private static long now() {
        return System.currentTimeMillis();
    }

    static class Result {
        Bitmap bitmap;      // null si aucun cours cette semaine
        boolean empty;
    }

    static Result render(Context context, int widthDp, int heightDp) {
        Result result = new Result();

        long[] bounds = weekBounds();
        List<WidgetLesson> lessons =
                WidgetRepository.lessonsBetween(context, bounds[0], bounds[1]);
        if (lessons.isEmpty()) {
            result.empty = true;
            return result;
        }

        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        float scale = Math.min(dm.density, MAX_SCALE);
        long pixels = (long) Math.ceil(widthDp * scale) * (long) Math.ceil(heightDp * scale);
        if (pixels > MAX_PIXELS) {
            scale *= (float) Math.sqrt((double) MAX_PIXELS / pixels);
        }
        int w = Math.max(1, Math.round(widthDp * scale));
        int h = Math.max(1, Math.round(heightDp * scale));

        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        // Langue de l'app pour l'en-tete (initiales des jours) et la gouttiere
        // des heures (cf. WidgetLocale).
        draw(WidgetTheme.palette(context), new Canvas(bmp), lessons, w, h, scale,
                WidgetLocale.localized(context));

        result.bitmap = bmp;
        return result;
    }

    /** [lundi 00:00, dimanche 00:00[ de la semaine courante. */
    private static long[] weekBounds() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now());
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        // firstDay={1} cote Webapp : le dimanche appartient a la semaine precedente.
        int dow = c.get(Calendar.DAY_OF_WEEK);
        int backToMonday = (dow == Calendar.SUNDAY) ? 6 : dow - Calendar.MONDAY;
        c.add(Calendar.DAY_OF_YEAR, -backToMonday);
        long start = c.getTimeInMillis();
        c.add(Calendar.DAY_OF_YEAR, 6);
        return new long[]{start, c.getTimeInMillis()};
    }

    /** Index de colonne : 0 = lundi … 5 = samedi, -1 le dimanche. */
    private static int dayIndex(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        int dow = c.get(Calendar.DAY_OF_WEEK);
        return dow == Calendar.SUNDAY ? -1 : dow - Calendar.MONDAY;
    }

    private static float hourOfDay(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        return c.get(Calendar.HOUR_OF_DAY) + c.get(Calendar.MINUTE) / 60f;
    }

    private static void draw(WidgetPalette palette, Canvas canvas, List<WidgetLesson> lessons,
                             int w, int h, float scale, Context loc) {
        // --- Colonnes visibles : lundi-vendredi, samedi seulement s'il y a cours ---
        boolean hasSaturday = false;
        float minHour = 24f, maxHour = 0f;
        for (WidgetLesson l : lessons) {
            int d = dayIndex(l.startMs);
            if (d < 0) continue;
            if (d == 5) hasSaturday = true;
            minHour = Math.min(minHour, hourOfDay(l.startMs));
            maxHour = Math.max(maxHour, hourOfDay(l.endMs));
        }
        int dayCount = hasSaturday ? 6 : 5;

        // --- Plage horaire, calee sur les cours puis bornee comme la Webapp ---
        int firstHour, lastHour;
        if (minHour > maxHour) {
            firstHour = DEFAULT_FIRST_HOUR;
            lastHour = DEFAULT_LAST_HOUR;
        } else {
            firstHour = Math.max(CLAMP_FIRST_HOUR, (int) Math.floor(minHour));
            lastHour = Math.min(CLAMP_LAST_HOUR, (int) Math.ceil(maxHour));
            if (lastHour - firstHour < MIN_HOUR_SPAN) {
                lastHour = Math.min(CLAMP_LAST_HOUR, firstHour + MIN_HOUR_SPAN);
                firstHour = Math.max(CLAMP_FIRST_HOUR, lastHour - MIN_HOUR_SPAN);
            }
        }
        float hourSpan = Math.max(1, lastHour - firstHour);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);

        float headerH = 13f * scale;
        // Gouttiere des heures a toutes les tailles : sans libelle dans les
        // blocs, c'est le seul repere vertical qui reste.
        float gutterW = 16f * scale;
        float gridTop = headerH;
        float gridLeft = gutterW;
        float gridH = Math.max(1f, h - gridTop);
        float colW = (w - gridLeft) / dayCount;
        float hourStepPx = gridH / hourSpan;
        int todayIdx = dayIndex(now());

        // --- Surface de la grille : la carte blanche, "rounded-lg overflow-hidden" ---
        float cardRadius = 8f * scale;
        RectF card = new RectF(gridLeft, gridTop, w, h);
        paint.setColor(palette.grid);
        canvas.drawRoundRect(card, cardRadius, cardRadius, paint);

        // Tout ce qui suit reste dans la carte : la teinte du jour et les traits
        // ne debordent pas des coins arrondis.
        canvas.save();
        Path clip = new Path();
        clip.addRoundRect(card, cardRadius, cardRadius, Path.Direction.CW);
        canvas.clipPath(clip);

        // --- Colonne du jour (.fc-day-today) ---
        if (todayIdx >= 0 && todayIdx < dayCount) {
            paint.setColor(palette.today);
            float left = gridLeft + todayIdx * colW;
            canvas.drawRect(left, gridTop, left + colW, h, paint);
        }

        // --- Traits pleins a l'heure, tirets a la demi-heure ---
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, scale * 0.5f));

        boolean drawHalfHours = hourStepPx >= HALF_HOUR_MIN_STEP_PX;
        if (drawHalfHours) {
            paint.setColor(palette.slotMinor);
            paint.setPathEffect(new DashPathEffect(
                    new float[]{2f * scale, 2f * scale}, 0f));
            for (float hour = firstHour + 0.5f; hour < lastHour; hour += 1f) {
                float y = gridTop + (hour - firstHour) / hourSpan * gridH;
                canvas.drawLine(gridLeft, y, w, y, paint);
            }
            paint.setPathEffect(null);
        }

        paint.setColor(palette.slotMajor);
        for (int hour = firstHour + 1; hour < lastHour; hour++) {
            float y = gridTop + (hour - firstHour) / hourSpan * gridH;
            canvas.drawLine(gridLeft, y, w, y, paint);
        }
        paint.setStyle(Paint.Style.FILL);

        // --- Blocs de cours (.fc-timegrid-event) ---
        float radius = 3f * scale;          // 6px CSS, rapporte a la taille du widget
        float gap = 1f * scale;
        long now = now();
        int shadowColor = palette.eventShadow;

        boolean labelsFit = colW / scale >= LABEL_MIN_COLUMN_WIDTH_DP;

        // Libelles des blocs : --planning-event-*-text du theme. Blanc partout
        // sauf pride, dont les blocs jaune/orange demandent du texte noir.
        Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
        label.setTextAlign(Paint.Align.CENTER);
        label.setTextSize(9.5f * scale);
        label.setFakeBoldText(true);
        Paint.FontMetrics fm = label.getFontMetrics();
        float labelPadding = 2f * scale;
        // Ordre de dessin = ordre de z : les projets et le travail auto-gere
        // couvrent souvent toute une journee, un cours qui les chevauche doit
        // passer devant ; les kholles passent devant les cours standard, et
        // les DS devant les kholles. Partition stable : l'ordre chronologique
        // de chaque groupe est conserve.
        List<WidgetLesson> drawOrder = new ArrayList<>(lessons.size());
        for (int z = 0; z <= 3; z++) {
            for (WidgetLesson l : lessons) {
                if (zPriority(l.type) == z) drawOrder.add(l);
            }
        }
        for (WidgetLesson l : drawOrder) {
            int d = dayIndex(l.startMs);
            if (d < 0 || d >= dayCount) continue;

            float start = Math.max(firstHour, hourOfDay(l.startMs));
            float end = Math.min(lastHour, hourOfDay(l.endMs));
            if (end <= start) continue;

            float top = gridTop + (start - firstHour) / hourSpan * gridH;
            float bottom = gridTop + (end - firstHour) / hourSpan * gridH;
            // Un cours court doit rester visible meme sur un widget plat.
            if (bottom - top < 2f * scale) bottom = top + 2f * scale;

            RectF rect = new RectF(
                    gridLeft + d * colW + gap, top,
                    gridLeft + (d + 1) * colW - gap, bottom);

            int[] colors = eventColors(palette, l.type);
            // Degrade 45deg : coin bas-gauche -> coin haut-droit, comme le CSS.
            paint.setShader(new LinearGradient(
                    rect.left, rect.bottom, rect.right, rect.top,
                    colors[0], colors[1], Shader.TileMode.CLAMP));
            paint.setShadowLayer(3f * scale, 0f, 1.5f * scale, shadowColor);
            canvas.drawRoundRect(rect, radius, radius, paint);
            paint.clearShadowLayer();
            paint.setShader(null);

            // Cours en cours : liisere accent, pour repérer le bloc d'un coup
            // d'oeil (l'indicateur d'heure ci-dessous dit ou on en est dedans).
            if (now >= l.startMs && now < l.endMs) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f * scale);
                paint.setColor(palette.accent);
                canvas.drawRoundRect(rect, radius, radius, paint);
                paint.setStyle(Paint.Style.FILL);
            }

            // Nom de la matiere : seulement si la colonne est assez large pour
            // un mot entier, et le bloc assez haut pour une ligne.
            if (labelsFit && rect.height() >= LABEL_MIN_BLOCK_HEIGHT_PX * scale) {
                String fitted = fitLabel(label, l.title, rect.width() - 2f * labelPadding, loc);
                if (fitted != null) {
                    label.setColor(eventTextColor(palette, l.type));
                    canvas.drawText(fitted, rect.centerX(),
                            rect.centerY() - (fm.ascent + fm.descent) / 2f, label);
                }
            }
        }

        // --- Indicateur d'heure courante (nowIndicator={true} cote Webapp) ---
        // FullCalendar le limite a la colonne du jour et pose une fleche sur
        // l'axe ; a cette taille un point en bord de colonne est plus lisible.
        if (todayIdx >= 0 && todayIdx < dayCount) {
            float nowHour = hourOfDay(now);
            if (nowHour >= firstHour && nowHour <= lastHour) {
                float y = gridTop + (nowHour - firstHour) / hourSpan * gridH;
                float left = gridLeft + todayIdx * colW;
                paint.setColor(palette.now);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1f, scale));
                canvas.drawLine(left, y, left + colW, y, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(left + 1.5f * scale, y, 1.75f * scale, paint);
            }
        }
        canvas.restore();

        // --- En-tete : initiales des jours (.fc-col-header) ---
        // lundi -> samedi (hiddenDays={0} cote Webapp), dans la langue de l'app.
        String[] dayInitials = loc.getResources().getStringArray(R.array.widget_day_initials);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(9f * scale);
        for (int d = 0; d < dayCount; d++) {
            boolean isToday = d == todayIdx;
            text.setFakeBoldText(isToday);
            text.setColor(isToday ? palette.accentDark : palette.muted);
            canvas.drawText(dayInitials[d],
                    gridLeft + d * colW + colW / 2f, headerH - 3f * scale, text);
        }

        // --- Gouttiere des heures (.fc-timegrid-slot-label-cushion : 600) ---
        if (gutterW > 0) {
            text.setTextAlign(Paint.Align.LEFT);
            text.setTextSize(7.5f * scale);
            text.setFakeBoldText(true);
            text.setColor(palette.muted);
            int labelStep = hourStepPx < HOUR_LABEL_MIN_STEP_PX ? 2 : 1;
            for (int hour = firstHour; hour < lastHour; hour += labelStep) {
                float y = gridTop + (hour - firstHour) / hourSpan * gridH;
                canvas.drawText(loc.getString(R.string.widget_hour_label, hour),
                        0, y + 7f * scale, text);
            }
        }
    }

    /** Normalisation identique a getGradeBadgeInfoFromCode() : sans accent, minuscules. */
    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replaceAll("\\s+", " ")
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    /**
     * Nom court de la matiere : le mot-cle connu s'il y en a un, sinon le
     * premier mot porteur du titre (mieux qu'un bloc muet, mais sans garantie
     * de sens — d'ou la troncature qui suit dans fitLabel).
     */
    private static String subjectLabel(String title, Context loc) {
        String subject = WidgetRepository.displayTitle(title, true);
        if (subject.isEmpty()) return "";

        String needle = normalize(subject);
        for (String[] entry : SUBJECT_KEYWORDS) {
            if (needle.contains(entry[0])) return entry[1];
        }

        // Code de type et pas nom de matiere : "DS_SURV" dans un bloc ne veut
        // rien dire pour l'utilisateur.
        if (CODE_LIKE.matcher(subject).matches()) {
            String typeLabel = WidgetRepository.formatType(loc, subject);
            // formatType rend le code inchange s'il ne le connait pas : plutot
            // que d'ecrire "XX_YY" dans un bloc, on n'ecrit rien, la couleur
            // porte deja l'information.
            return typeLabel.equals(subject) ? "" : typeLabel;
        }

        for (String word : subject.split("[\\s/,'\u2019()-]+")) {
            if (!word.isEmpty() && !STOP_WORDS.contains(normalize(word))) return word;
        }
        return subject;
    }

    /**
     * Libelle a dessiner dans un bloc, ou null s'il n'y a pas la place : on
     * rogne progressivement ("Informatique" -> "Informa.") et on abandonne en
     * dessous de {@link #LABEL_MIN_CHARS} caracteres.
     */
    private static String fitLabel(Paint paint, String title, float maxWidth, Context loc) {
        String label = subjectLabel(title, loc);
        if (label.isEmpty() || maxWidth <= 0) return null;
        if (paint.measureText(label) <= maxWidth) return label;

        for (int n = label.length() - 1; n >= LABEL_MIN_CHARS; n--) {
            String cut = label.substring(0, n) + ".";
            if (paint.measureText(cut) <= maxWidth) return cut;
        }
        return null;
    }

    /** Blocs "de fond" : projet ou travail auto-gere, a dessiner sous les autres. */
    private static boolean isBackdrop(String type) {
        String t = type == null ? "" : type.toUpperCase(Locale.ROOT);
        return t.contains("PROJET") || t.contains("AUTO_GERE");
    }

    /**
     * Priorite de dessin (= ordre de z) d'un bloc selon son type : 0 projet /
     * auto-gere (dessous), 1 cours standard, 2 kholle, 3 DS / examen /
     * epreuve (dessus). Detection identique a {@link #eventColors}.
     */
    private static int zPriority(String type) {
        String t = type == null ? "" : type.toUpperCase(Locale.ROOT);
        if (t.contains("DS") || t.contains("EXAM") || t.contains("EPREUVE")) return 3;
        if (isColle(type)) return 2;
        if (isBackdrop(type)) return 0;
        return 1;
    }

    /** Couleur du libelle dans le bloc, accordee a son degrade. */
    private static int eventTextColor(WidgetPalette p, String type) {
        String t = type == null ? "" : type.toUpperCase(Locale.ROOT);
        if (t.contains("DS") || t.contains("EXAM") || t.contains("EPREUVE")) return p.examText;
        if (t.contains("AUTO_GERE") || t.contains("PROJET")) return p.autogereText;
        if (isColle(type)) return p.colleText;
        return p.eventText;
    }

    /** Couleurs de degrade du bloc, alignees sur planning.css (via la palette). */
    private static int[] eventColors(WidgetPalette p, String type) {
        String t = type == null ? "" : type.toUpperCase(Locale.ROOT);
        if (t.contains("DS") || t.contains("EXAM") || t.contains("EPREUVE")) {
            return new int[]{p.examFrom, p.examTo};
        }
        if (isColle(type)) {
            return new int[]{p.colleFrom, p.colleTo};
        }
        if (t.contains("AUTO_GERE") || t.contains("PROJET")) {
            return new int[]{p.autogereFrom, p.autogereTo};
        }
        return new int[]{p.eventFrom, p.eventTo};
    }

    /**
     * Une khölle, poussee par la Webapp avec le libelle traduit ("Khôlle") :
     * comparaison sans accent pour matcher toutes les langues.
     */
    private static boolean isColle(String type) {
        return normalize(type == null ? "" : type).contains("kholle");
    }
}
