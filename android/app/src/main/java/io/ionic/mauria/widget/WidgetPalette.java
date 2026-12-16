package io.ionic.mauria.widget;

import io.ionic.mauria.R;

/**
 * Palettes des widgets, une par theme de la Webapp.
 *
 * Genere par scripts/gen-widget-themes.py a partir de globals.css.
 * NE PAS EDITER A LA MAIN : relancer le script apres un changement de theme.
 *
 * Les couleurs sont des int ARGB (directement utilisables par
 * setTextColor / Paint), les fonds et icones des ids de drawable :
 * les RemoteViews ne savent pas teinter un fond avant l'API 31.
 */
public final class WidgetPalette {

    public final int bg;
    public final int card;
    public final int purple;
    public final int sectionTitle;
    public final int text;
    public final int muted;
    public final int accent;
    public final int accentDark;
    public final int badgeBg;
    public final int divider;
    public final int grid;
    public final int eventFrom;
    public final int eventTo;
    public final int examFrom;
    public final int examTo;
    public final int autogereFrom;
    public final int autogereTo;
    public final int colleFrom;
    public final int colleTo;
    public final int eventText;
    public final int examText;
    public final int autogereText;
    public final int colleText;
    public final int today;
    public final int slotMajor;
    public final int slotMinor;
    public final int eventShadow;
    public final int now;
    public final int good;
    public final int bad;

    /** Fonds arrondis et icones, declines par theme. */
    public final int bgDrawable, cardDrawable, badgeDrawable,
            clockIcon, pinIcon, progressIcon;

    private WidgetPalette(int[] c, int[] d) {
        this.bg = c[0];
        this.card = c[1];
        this.purple = c[2];
        this.sectionTitle = c[3];
        this.text = c[4];
        this.muted = c[5];
        this.accent = c[6];
        this.accentDark = c[7];
        this.badgeBg = c[8];
        this.divider = c[9];
        this.grid = c[10];
        this.eventFrom = c[11];
        this.eventTo = c[12];
        this.examFrom = c[13];
        this.examTo = c[14];
        this.autogereFrom = c[15];
        this.autogereTo = c[16];
        this.colleFrom = c[17];
        this.colleTo = c[18];
        this.eventText = c[19];
        this.examText = c[20];
        this.autogereText = c[21];
        this.colleText = c[22];
        this.today = c[23];
        this.slotMajor = c[24];
        this.slotMinor = c[25];
        this.eventShadow = c[26];
        this.now = c[27];
        this.good = c[28];
        this.bad = c[29];
        this.bgDrawable = d[0];
        this.cardDrawable = d[1];
        this.badgeDrawable = d[2];
        this.clockIcon = d[3];
        this.pinIcon = d[4];
        this.progressIcon = d[5];
    }

    private static final WidgetPalette LIGHT = new WidgetPalette(
            new int[]{
                    0xFFFBFAF4,   // bg
                    0xFFFFFFFF,   // card
                    0xFF2C1E43,   // purple
                    0xFF2C1E43,   // sectionTitle
                    0xFF000000,   // text
                    0xFF65758B,   // muted
                    0xFFF28136,   // accent
                    0xFFB15B43,   // accentDark
                    0x33F28136,   // badgeBg
                    0xFFE5E7EB,   // divider
                    0xFFFFFFFF,   // grid
                    0xFF3E2B55,   // eventFrom
                    0xFF6953A2,   // eventTo
                    0xFFF28136,   // examFrom
                    0xFFB15B43,   // examTo
                    0xFF4CAE51,   // autogereFrom
                    0xFF2F7F33,   // autogereTo
                    0xFF257EE4,   // colleFrom
                    0xFF496CDF,   // colleTo
                    0xFFFFFFFF,   // eventText
                    0xFFFFFFFF,   // examText
                    0xFFFFFFFF,   // autogereText
                    0xFFFFFFFF,   // colleText
                    0x40F0BBA8,   // today
                    0xFFE5E7EB,   // slotMajor
                    0x45AFA6A1,   // slotMinor
                    0x3D2C1E43,   // eventShadow
                    0xFFFF0000,   // now
                    0xFF15803D,   // good
                    0xFFB45309,   // bad
            },
            new int[]{R.drawable.widget_bg_light, R.drawable.widget_card_light,
                    R.drawable.widget_badge_light, R.drawable.ic_widget_clock_light,
                    R.drawable.ic_widget_pin_light,
                    R.drawable.ic_widget_progress_light});

    private static final WidgetPalette DARK = new WidgetPalette(
            new int[]{
                    0xFF2B1E43,   // bg
                    0xFF3A2B54,   // card
                    0xFF452F6A,   // purple
                    0xFFF8FAFC,   // sectionTitle
                    0xFFF8FAFC,   // text
                    0xFF94A3B8,   // muted
                    0xFFF28136,   // accent
                    0xFFB15B43,   // accentDark
                    0x33F28136,   // badgeBg
                    0xFF3A2B54,   // divider
                    0x14FFFFFF,   // grid
                    0xFF634C9A,   // eventFrom
                    0xFF7B68B1,   // eventTo
                    0xFFF28136,   // examFrom
                    0xFFB15B43,   // examTo
                    0xFF6BBD6F,   // autogereFrom
                    0xFF3FA644,   // autogereTo
                    0xFF257EE4,   // colleFrom
                    0xFF496CDF,   // colleTo
                    0xFFFFFFFF,   // eventText
                    0xFFFFFFFF,   // examText
                    0xFFFFFFFF,   // autogereText
                    0xFFFFFFFF,   // colleText
                    0x2EF0BBA8,   // today
                    0xFF3A2B54,   // slotMajor
                    0x595D4E73,   // slotMinor
                    0x3D452F6A,   // eventShadow
                    0xFFFF0000,   // now
                    0xFF4ADE80,   // good
                    0xFFFBBF24,   // bad
            },
            new int[]{R.drawable.widget_bg_dark, R.drawable.widget_card_dark,
                    R.drawable.widget_badge_dark, R.drawable.ic_widget_clock_dark,
                    R.drawable.ic_widget_pin_dark,
                    R.drawable.ic_widget_progress_dark});

    private static final WidgetPalette OLED = new WidgetPalette(
            new int[]{
                    0xFF000000,   // bg
                    0xFF0F0F0F,   // card
                    0xFFA898C3,   // purple
                    0xFFA898C3,   // sectionTitle
                    0xFFDEE0E3,   // text
                    0xFF9E9E9E,   // muted
                    0xFFD05825,   // accent
                    0xFF8C4121,   // accentDark
                    0x33D05825,   // badgeBg
                    0xFF2E2E2E,   // divider
                    0xFF000000,   // grid
                    0xFF4A4356,   // eventFrom
                    0xFF322F37,   // eventTo
                    0xFF8B3B18,   // examFrom
                    0xFF672D14,   // examTo
                    0xFF2B644C,   // autogereFrom
                    0xFF1C3F31,   // autogereTo
                    0xFF284871,   // colleFrom
                    0xFF1D2749,   // colleTo
                    0xFFFFFFFF,   // eventText
                    0xFFEBA384,   // examText
                    0xFFFFFFFF,   // autogereText
                    0xFF9CB8DE,   // colleText
                    0x593B3050,   // today
                    0xFF2E2E2E,   // slotMajor
                    0x99483D5C,   // slotMinor
                    0x3DA898C3,   // eventShadow
                    0xFFFF0000,   // now
                    0xFF4ADE80,   // good
                    0xFFFBBF24,   // bad
            },
            new int[]{R.drawable.widget_bg_oled, R.drawable.widget_card_oled,
                    R.drawable.widget_badge_oled, R.drawable.ic_widget_clock_oled,
                    R.drawable.ic_widget_pin_oled,
                    R.drawable.ic_widget_progress_oled});

    private static final WidgetPalette CHERRY = new WidgetPalette(
            new int[]{
                    0xFFFFE0EC,   // bg
                    0xFFFFD6E1,   // card
                    0xFFC44F72,   // purple
                    0xFFC44F72,   // sectionTitle
                    0xFF3B2B30,   // text
                    0xFF896C76,   // muted
                    0xFFC44F72,   // accent
                    0xFFBE375F,   // accentDark
                    0x33C44F72,   // badgeBg
                    0xFFFFCCD7,   // divider
                    0xFFFFD6E1,   // grid
                    0xFFC44F72,   // eventFrom
                    0xFFCB869A,   // eventTo
                    0xFFC44F72,   // examFrom
                    0xFFBE375F,   // examTo
                    0xFF5BAE82,   // autogereFrom
                    0xFF84C2A1,   // autogereTo
                    0xFF9B6CD0,   // colleFrom
                    0xFFB56AC8,   // colleTo
                    0xFFFFFFFF,   // eventText
                    0xFFFFFFFF,   // examText
                    0xFFFFFFFF,   // autogereText
                    0xFFFFFFFF,   // colleText
                    0x80FBB1C1,   // today
                    0xFFFFCCD7,   // slotMajor
                    0x73F49AAD,   // slotMinor
                    0x3DC44F72,   // eventShadow
                    0xFFFF0000,   // now
                    0xFF15803D,   // good
                    0xFFB45309,   // bad
            },
            new int[]{R.drawable.widget_bg_cherry, R.drawable.widget_card_cherry,
                    R.drawable.widget_badge_cherry, R.drawable.ic_widget_clock_cherry,
                    R.drawable.ic_widget_pin_cherry,
                    R.drawable.ic_widget_progress_cherry});

    private static final WidgetPalette PRIDE = new WidgetPalette(
            new int[]{
                    0xFFFAFAFA,   // bg
                    0xFFFFFFFF,   // card
                    0xFF000000,   // purple
                    0xFF000000,   // sectionTitle
                    0xFF0F1729,   // text
                    0xFF404040,   // muted
                    0xFFFA8938,   // accent
                    0xFFFAD82E,   // accentDark
                    0x33FA8938,   // badgeBg
                    0xFFE1E7EF,   // divider
                    0xFFFFFFFF,   // grid
                    0xFFFA8938,   // eventFrom
                    0xFFFAD82E,   // eventTo
                    0xFFF04299,   // examFrom
                    0xFFF6556B,   // examTo
                    0xFF42B6F0,   // autogereFrom
                    0xFF5252E0,   // autogereTo
                    0xFF995AF2,   // colleFrom
                    0xFFC551EC,   // colleTo
                    0xFFFFFFFF,   // eventText
                    0xFFFFFFFF,   // examText
                    0xFFFFFFFF,   // autogereText
                    0xFF000000,   // colleText
                    0x40FCEC9C,   // today
                    0xFFE1E7EF,   // slotMajor
                    0x66E1E7EF,   // slotMinor
                    0x3D000000,   // eventShadow
                    0xFFFF0000,   // now
                    0xFF15803D,   // good
                    0xFFB45309,   // bad
            },
            new int[]{R.drawable.widget_bg_pride, R.drawable.widget_card_pride,
                    R.drawable.widget_badge_pride, R.drawable.ic_widget_clock_pride,
                    R.drawable.ic_widget_pin_pride,
                    R.drawable.ic_widget_progress_pride});

    private static final WidgetPalette OCEAN = new WidgetPalette(
            new int[]{
                    0xFFEFF6FB,   // bg
                    0xFFF7FBFD,   // card
                    0xFF1F3851,   // purple
                    0xFF1F3851,   // sectionTitle
                    0xFF1D2935,   // text
                    0xFF516170,   // muted
                    0xFF1DACC9,   // accent
                    0xFF1D8EA5,   // accentDark
                    0x331DACC9,   // badgeBg
                    0xFFD4E4ED,   // divider
                    0xFFF7FBFD,   // grid
                    0xFF27A0F1,   // eventFrom
                    0xFF20BFDF,   // eventTo
                    0xFF1DACC9,   // examFrom
                    0xFF1D8EA5,   // examTo
                    0xFF3FA695,   // autogereFrom
                    0xFF2B8274,   // autogereTo
                    0xFF7C52E0,   // colleFrom
                    0xFFA651D6,   // colleTo
                    0xFFFFFFFF,   // eventText
                    0xFFFFFFFF,   // examText
                    0xFFFFFFFF,   // autogereText
                    0xFFFFFFFF,   // colleText
                    0x59BAEDF7,   // today
                    0xFFD4E4ED,   // slotMajor
                    0x40C1D6E1,   // slotMinor
                    0x3D1F3851,   // eventShadow
                    0xFFFF0000,   // now
                    0xFF15803D,   // good
                    0xFFB45309,   // bad
            },
            new int[]{R.drawable.widget_bg_ocean, R.drawable.widget_card_ocean,
                    R.drawable.widget_badge_ocean, R.drawable.ic_widget_clock_ocean,
                    R.drawable.ic_widget_pin_ocean,
                    R.drawable.ic_widget_progress_ocean});

    private static final WidgetPalette FOREST = new WidgetPalette(
            new int[]{
                    0xFFF2F7F2,   // bg
                    0xFFF9FBF9,   // card
                    0xFF2B6440,   // purple
                    0xFF2B6440,   // sectionTitle
                    0xFF26362B,   // text
                    0xFF5E7867,   // muted
                    0xFF358D7B,   // accent
                    0xFF267363,   // accentDark
                    0x33358D7B,   // badgeBg
                    0xFFDAE7DA,   // divider
                    0xFFF9FBF9,   // grid
                    0xFF358D55,   // eventFrom
                    0xFF59B946,   // eventTo
                    0xFF358D7B,   // examFrom
                    0xFF267363,   // examTo
                    0xFF3D8F5B,   // autogereFrom
                    0xFF2A6F43,   // autogereTo
                    0xFF2D7FBE,   // colleFrom
                    0xFF416AC8,   // colleTo
                    0xFFFFFFFF,   // eventText
                    0xFFFFFFFF,   // examText
                    0xFFFFFFFF,   // autogereText
                    0xFFFFFFFF,   // colleText
                    0x59D9ECC6,   // today
                    0xFFDAE7DA,   // slotMajor
                    0x40D1E0D1,   // slotMinor
                    0x3D2B6440,   // eventShadow
                    0xFFFF0000,   // now
                    0xFF15803D,   // good
                    0xFFB45309,   // bad
            },
            new int[]{R.drawable.widget_bg_forest, R.drawable.widget_card_forest,
                    R.drawable.widget_badge_forest, R.drawable.ic_widget_clock_forest,
                    R.drawable.ic_widget_pin_forest,
                    R.drawable.ic_widget_progress_forest});

    /** Palette du theme demande ; le theme clair sert de repli. */
    public static WidgetPalette of(String theme) {
        if (theme == null) return LIGHT;
        switch (theme) {
            case "light": return LIGHT;
            case "dark": return DARK;
            case "oled": return OLED;
            case "cherry": return CHERRY;
            case "pride": return PRIDE;
            case "ocean": return OCEAN;
            case "forest": return FOREST;
            default: return LIGHT;
        }
    }
}
