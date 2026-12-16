package io.ionic.mauria.widget;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

/**
 * Sparkline de l'evolution de la moyenne (eleve vs classe), rendue dans un
 * Bitmap : les RemoteViews ne savent pas heberger de vue custom, mais
 * {@code setImageViewBitmap} fonctionne.
 *
 * Le bitmap ne contient que le trace et ses deux lignes de repere. Les
 * libelles chiffres sont de vrais TextView du layout ({@code grades_chart_max}
 * / {@code grades_chart_min}) : l'ImageView occupe la largeur restante en
 * {@code fitXY}, ce qui ecrase horizontalement tout ce qui est dessine ici.
 * Pour la meme raison, aucune forme dont la proportion compte n'est dessinee
 * (pas de point rond en fin de courbe) — uniquement des lignes, dont seule
 * l'epaisseur verticale se voit.
 */
final class GradesChart {

    /** Hauteur de reference du graphique, en dp (cf. widget_grades.xml). */
    private static final float BASE_DP = 40f;
    /** Distance des reperes aux bords : le centre des libelles, a 6dp. */
    private static final float PAD_DP = 6f;

    private GradesChart() {}

    static boolean hasEnoughData(GradesRepository.Snapshot s) {
        int finite = 0;
        for (float v : s.evoStudent) if (!Float.isNaN(v)) finite++;
        return finite >= 2;
    }

    /**
     * Marge ajoutee de chaque cote de l'amplitude des donnees, en proportion
     * de celle-ci. Cadrer sur 0..bareme aplatit la courbe, la coller a
     * l'amplitude exacte la fait remplir tout le cadre et amplifie le moindre
     * soubresaut : ce facteur est le compromis entre les deux.
     */
    private static final float RANGE_PADDING = 0.75f;
    /** Amplitude minimale de la marge, pour les series tres plates. */
    private static final float MIN_PADDING = 1f;

    /**
     * Bornes de l'axe Y : l'amplitude des deux series, elargie de
     * {@link #RANGE_PADDING} puis arrondie a l'entier inferieur et superieur
     * (des reperes a virgules seraient illisibles a cette taille).
     *
     * @return {bas, haut}, toujours distincts et dans 0..bareme.
     */
    static int[] bounds(GradesRepository.Snapshot s) {
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        int n = s.evoStudent.length;
        for (int i = 0; i < n; i++) {
            min = safeMin(min, s.evoStudent[i]);
            max = safeMax(max, s.evoStudent[i]);
            if (i < s.evoClass.length) {
                min = safeMin(min, s.evoClass[i]);
                max = safeMax(max, s.evoClass[i]);
            }
        }
        float scale = s.scale > 0 ? s.scale : 20f;
        if (min > max) return new int[]{0, (int) scale};

        float pad = Math.max((max - min) * RANGE_PADDING, MIN_PADDING);
        int lo = (int) Math.max(0f, Math.floor(min - pad));
        int hi = (int) Math.min(scale, Math.ceil(max + pad));
        if (hi <= lo) hi = lo + 1; // serie plate sur un entier pile
        return new int[]{lo, hi};
    }

    private static float safeMin(float cur, float v) {
        return Float.isNaN(v) ? cur : Math.min(cur, v);
    }

    private static float safeMax(float cur, float v) {
        return Float.isNaN(v) ? cur : Math.max(cur, v);
    }

    static Bitmap render(GradesRepository.Snapshot s, int wPx, int hPx,
                         int studentColor, int classColor, int gridColor) {
        Bitmap bmp = Bitmap.createBitmap(Math.max(1, wPx), Math.max(1, hPx),
                Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        float[] student = s.evoStudent;
        int n = student.length;
        if (n < 2) return bmp;

        // Le bitmap est rendu plus grand que l'ImageView puis reduit : seule
        // l'echelle verticale est exacte, d'ou les epaisseurs exprimees ici.
        float u = hPx / BASE_DP;
        float top = PAD_DP * u;
        float bottom = hPx - PAD_DP * u;

        int[] axis = bounds(s);
        float lo = axis[0], hi = axis[1];

        // Reperes : borne haute en haut, borne basse en bas.
        Paint grid = stroke(withAlpha(gridColor, 0x55), 0.8f * u);
        canvas.drawLine(0, top, wPx, top, grid);
        canvas.drawLine(0, bottom, wPx, bottom, grid);

        // Aire sous la courbe de l'eleve.
        Path area = path(student, n, wPx, top, bottom, lo, hi);
        if (area != null) {
            area.lineTo(wPx, bottom);
            area.lineTo(0, bottom);
            area.close();
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setStyle(Paint.Style.FILL);
            fill.setShader(new LinearGradient(0, top, 0, bottom,
                    withAlpha(studentColor, 0x3C), withAlpha(studentColor, 0),
                    Shader.TileMode.CLAMP));
            canvas.drawPath(area, fill);
        }

        // Moyenne de classe : pointilles fins, tirets larges pour survivre a
        // la compression horizontale.
        Path classPath = path(s.evoClass, n, wPx, top, bottom, lo, hi);
        if (classPath != null) {
            Paint p = stroke(classColor, 1.1f * u);
            p.setPathEffect(new DashPathEffect(new float[]{6 * u, 4 * u}, 0));
            canvas.drawPath(classPath, p);
        }

        // Moyenne de l'eleve : trait plein, plus epais.
        Path studentPath = path(student, n, wPx, top, bottom, lo, hi);
        if (studentPath != null) {
            canvas.drawPath(studentPath, stroke(studentColor, 1.6f * u));
        }
        return bmp;
    }

    /**
     * Courbe d'une serie sur {@code n} abscisses (celles de la serie eleve, pour
     * que les deux courbes restent alignees), null si aucun point exploitable.
     */
    private static Path path(float[] values, int n, float width,
                             float top, float bottom, float lo, float hi) {
        Path p = new Path();
        boolean started = false;
        for (int i = 0; i < n && i < values.length; i++) {
            if (Float.isNaN(values[i])) continue;
            float x = width * (i / (float) (n - 1));
            float y = bottom - ((values[i] - lo) / (hi - lo)) * (bottom - top);
            if (started) {
                p.lineTo(x, y);
            } else {
                p.moveTo(x, y);
                started = true;
            }
        }
        return started ? p : null;
    }

    private static Paint stroke(int color, float width) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        return p;
    }

    private static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }
}
