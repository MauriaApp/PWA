#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Genere les palettes natives des widgets a partir du CSS de la Webapp.

Les widgets Android ne peuvent pas lire les variables CSS : on transpose donc
les 7 themes de Webapp/src/styles/globals.css en ressources Android.

    ./scripts/gen-widget-themes.py [chemin/vers/globals.css]

Produit (tout est ECRASE, ne rien editer a la main) :
  - java/io/ionic/mauria/widget/WidgetPalette.java  les couleurs, en int
  - res/drawable/widget_{bg,card,badge}_<theme>.xml  fonds arrondis
  - res/drawable/ic_widget_{clock,pin}_<theme>.xml   icones tintees

Pourquoi des drawables par theme plutot qu'une teinte appliquee a l'execution :
setBackgroundTintList n'est accessible aux RemoteViews qu'a partir de l'API 31,
or minSdkVersion vaut 24. setBackgroundResource, lui, marche partout.
"""
import os
import re
import sys

THEMES = ["light", "dark", "oled", "cherry", "pride", "ocean", "forest"]

HERE = os.path.dirname(os.path.abspath(__file__))
ANDROID = os.path.join(HERE, "..", "android", "app", "src", "main")
DEFAULT_CSS = os.path.join(HERE, "..", "..", "Webapp", "src", "styles", "globals.css")

# --- Lecture du CSS -------------------------------------------------------

def block_at(css, idx):
    i = css.index("{", idx)
    depth, j = 0, i
    while True:
        if css[j] == "{":
            depth += 1
        elif css[j] == "}":
            depth -= 1
            if depth == 0:
                return css[i + 1:j]
        j += 1


def theme_block(css, name):
    """Bloc de variables du theme. :root porte le theme clair."""
    if name == "light":
        return block_at(css, css.index(":root {"))
    # Plusieurs selecteurs peuvent matcher (html.oled, .oled .bg-...) :
    # on garde le bloc qui declare le plus de variables.
    best, best_n = "", -1
    for m in re.finditer(r"(?m)^\s*\." + name + r"\s*\{", css):
        b = block_at(css, m.start())
        n = len(re.findall(r"--[\w-]+:", b))
        if n > best_n:
            best, best_n = b, n
    if best_n <= 0:
        raise SystemExit("theme introuvable dans le CSS : " + name)
    return best


def parse_vars(block):
    return {m.group(1): " ".join(m.group(2).split())
            for m in re.finditer(r"(--[\w-]+):\s*([^;]+);", block)}

# --- Couleurs -------------------------------------------------------------

TRIPLE = re.compile(r"^([\d.]+)\s+([\d.]+)%\s+([\d.]+)%(?:\s*/\s*([\d.]+))?$")


def hsl_to_argb(h, s, l, a=1.0):
    h, s, l = float(h), float(s) / 100, float(l) / 100
    c = (1 - abs(2 * l - 1)) * s
    hp = (h % 360) / 60
    x = c * (1 - abs(hp % 2 - 1))
    r, g, b = [(c, x, 0), (x, c, 0), (0, c, x),
               (0, x, c), (x, 0, c), (c, 0, x)][int(hp) % 6]
    m = l - c / 2
    return (round(a * 255),) + tuple(round((v + m) * 255) for v in (r, g, b))


def fmt(argb):
    return "0x%02X%02X%02X%02X" % argb


def resolve(expr, variables, depth=0):
    """Resout une expression de couleur CSS en (a, r, g, b). None si non gere."""
    if depth > 6:
        return None
    expr = (expr or "").strip()
    m = TRIPLE.match(expr)
    if m:
        h, s, l, a = m.groups()
        return hsl_to_argb(h, s, l, float(a) if a else 1.0)
    m = re.match(r"^hsl\(\s*(.+?)\s*\)$", expr)
    if m:
        return resolve(m.group(1), variables, depth + 1)
    m = re.match(r"^var\((--[\w-]+)\)(?:\s*/\s*([\d.]+))?$", expr)
    if m:
        name, alpha = m.group(1), m.group(2)
        if name not in variables:
            return None
        inner = variables[name]
        t = TRIPLE.match(inner)
        if t:
            h, s, l, a = t.groups()
            a = float(a) if a else 1.0
            if alpha:
                a *= float(alpha)
            return hsl_to_argb(h, s, l, a)
        return resolve(inner, variables, depth + 1)
    return None


def gradient(expr, variables):
    """linear-gradient(45deg, A, B) -> (argbA, argbB)."""
    m = re.match(r"^linear-gradient\(\s*\d+deg\s*,\s*(.+)\)$", (expr or "").strip())
    if not m:
        return None
    parts, depth, cur = [], 0, ""
    for ch in m.group(1):
        if ch == "(":
            depth += 1
        elif ch == ")":
            depth -= 1
        if ch == "," and depth == 0:
            parts.append(cur)
            cur = ""
        else:
            cur += ch
    parts.append(cur)
    stops = [resolve(p, variables) for p in parts]
    return (stops[0], stops[-1]) if all(stops) else None


def luminance(argb):
    _, r, g, b = argb
    return (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255

# --- Construction des palettes -------------------------------------------

def build(css):
    base = parse_vars(theme_block(css, "light"))
    palettes = {}
    for name in THEMES:
        v = dict(base)
        if name != "light":
            v.update(parse_vars(theme_block(css, name)))

        def col(expr, fallback=(255, 0, 0, 0)):
            return resolve(expr, v) or fallback

        g_def = gradient(v.get("--planning-event-default-gradient"), v)
        g_exam = gradient(v.get("--planning-event-epreuve-gradient"), v)
        g_auto = gradient(v.get("--planning-event-autogere-gradient"), v)
        g_colle = gradient(v.get("--planning-event-colle-gradient"), v)

        card = col("var(--mauria-card)")
        purple = col("var(--mauria-purple)")
        divider = col("var(--mauria-border)")
        bg = col("var(--mauria-bg)")
        text = col("var(--foreground)")
        dark_surface = luminance(card) < 0.5

        # Titres de section : la Webapp ecrit "text-mauria-purple dark:text-white",
        # parce qu'en thème sombre le violet se confond avec le fond. Meme regle
        # ici, mesuree plutot que codee en dur : oled garde son lavande clair,
        # seul dark bascule sur la couleur de texte du theme.
        section_title = purple if abs(luminance(purple) - luminance(bg)) >= 0.25 else text

        palettes[name] = {
            "bg": bg,
            "card": card,
            "purple": purple,
            "sectionTitle": section_title,
            "text": text,
            "muted": col("var(--muted-foreground)"),
            "accent": col("var(--mauria-accent)"),
            "accentDark": col("var(--mauria-accent-dark)"),
            "badgeBg": col("var(--mauria-accent) / 0.2"),
            "divider": divider,
            "grid": col(v.get("--planning-grid-background"), card),
            "eventFrom": g_def[0], "eventTo": g_def[1],
            "examFrom": g_exam[0], "examTo": g_exam[1],
            "autogereFrom": g_auto[0], "autogereTo": g_auto[1],
            "colleFrom": g_colle[0], "colleTo": g_colle[1],
            # Texte des blocs du calendrier : blanc sur la plupart des themes,
            # noir sur pride dont les blocs sont jaune/orange vif.
            "eventText": col(v.get("--planning-event-default-text")),
            "examText": col(v.get("--planning-event-epreuve-text")),
            "autogereText": col(v.get("--planning-event-autogere-text")),
            "colleText": col(v.get("--planning-event-colle-text")),
            "today": col(v.get("--planning-today-background")),
            "slotMinor": col(v.get("--planning-slot-border-color")),
            # Traits pleins : la Webapp garde le gris par defaut de FullCalendar,
            # illisible sur un fond sombre. On prend la bordure du theme.
            "slotMajor": divider,
            # box-shadow des evenements : la couleur du theme a 24%.
            "eventShadow": (61,) + purple[1:],
            # nowIndicator : rouge par defaut de FullCalendar, non surcharge.
            "now": (255, 255, 0, 0),
            # Notes : green-700 / amber-700 illisibles sur surface sombre.
            "good": (255, 74, 222, 128) if dark_surface else (255, 21, 128, 61),
            "bad": (255, 251, 191, 36) if dark_surface else (255, 180, 83, 9),
        }
    return palettes

# --- Ecriture -------------------------------------------------------------

BANNER = ("Genere par scripts/gen-widget-themes.py a partir de globals.css.\n"
          " * NE PAS EDITER A LA MAIN : relancer le script apres un changement de theme.")

FIELDS = ["bg", "card", "purple", "sectionTitle", "text", "muted", "accent", "accentDark",
          "badgeBg", "divider", "grid", "eventFrom", "eventTo", "examFrom",
          "examTo", "autogereFrom", "autogereTo", "colleFrom", "colleTo",
          "eventText", "examText", "autogereText", "colleText", "today", "slotMajor",
          "slotMinor", "eventShadow", "now", "good", "bad"]


def write(path, content):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(content)


def gen_java(palettes):
    lines = [
        "package io.ionic.mauria.widget;",
        "",
        "import io.ionic.mauria.R;",
        "",
        "/**",
        " * Palettes des widgets, une par theme de la Webapp.",
        " *",
        " * " + BANNER,
        " *",
        " * Les couleurs sont des int ARGB (directement utilisables par",
        " * setTextColor / Paint), les fonds et icones des ids de drawable :",
        " * les RemoteViews ne savent pas teinter un fond avant l'API 31.",
        " */",
        "public final class WidgetPalette {",
        "",
    ]
    for f in FIELDS:
        lines.append("    public final int %s;" % f)
    lines += [
        "",
        "    /** Fonds arrondis et icones, declines par theme. */",
        "    public final int bgDrawable, cardDrawable, badgeDrawable,",
        "            clockIcon, pinIcon, progressIcon;",
        "",
        "    private WidgetPalette(int[] c, int[] d) {",
    ]
    for i, f in enumerate(FIELDS):
        lines.append("        this.%s = c[%d];" % (f, i))
    lines += [
        "        this.bgDrawable = d[0];",
        "        this.cardDrawable = d[1];",
        "        this.badgeDrawable = d[2];",
        "        this.clockIcon = d[3];",
        "        this.pinIcon = d[4];",
        "        this.progressIcon = d[5];",
        "    }",
        "",
    ]
    for name in THEMES:
        p = palettes[name]
        lines.append("    private static final WidgetPalette %s = new WidgetPalette(" % name.upper())
        lines.append("            new int[]{")
        for f in FIELDS:
            lines.append("                    %s,   // %s" % (fmt(p[f]), f))
        lines.append("            },")
        lines.append("            new int[]{R.drawable.widget_bg_%s, R.drawable.widget_card_%s,"
                     % (name, name))
        lines.append("                    R.drawable.widget_badge_%s, R.drawable.ic_widget_clock_%s,"
                     % (name, name))
        lines.append("                    R.drawable.ic_widget_pin_%s,"
                     % name)
        lines.append("                    R.drawable.ic_widget_progress_%s});" % name)
        lines.append("")
    lines += [
        "    /** Palette du theme demande ; le theme clair sert de repli. */",
        "    public static WidgetPalette of(String theme) {",
        "        if (theme == null) return LIGHT;",
        "        switch (theme) {",
    ]
    for name in THEMES:
        lines.append('            case "%s": return %s;' % (name, name.upper()))
    lines += [
        "            default: return LIGHT;",
        "        }",
        "    }",
        "}",
        "",
    ]
    write(os.path.join(ANDROID, "java", "io", "ionic", "mauria", "widget",
                       "WidgetPalette.java"), "\n".join(lines))


def hexa(argb):
    return "#%02X%02X%02X%02X" % argb


# L'ombre simulee de la carte est faite de couches grises translucides. Sur un
# fond noir pur elle ne se lit plus comme une ombre mais comme un halo gris :
# ces themes-la recoivent une carte plate. La geometrie ne change pas (le
# drawable reserve toujours 5dp en bas), donc les paddings des layouts tiennent.
FLAT_CARD_THEMES = {"oled"}


def gen_drawables(palettes):
    head = ('<?xml version="1.0" encoding="utf-8"?>\n<!-- %s -->\n'
            % BANNER.replace("\n * ", " "))
    ns = 'xmlns:android="http://schemas.android.com/apk/res/android"'
    d = os.path.join(ANDROID, "res", "drawable")

    for name in THEMES:
        p = palettes[name]
        write(os.path.join(d, "widget_bg_%s.xml" % name), head + (
            '<shape %s android:shape="rectangle">\n'
            '    <solid android:color="%s" />\n'
            '    <corners android:radius="20dp" />\n'
            '</shape>\n' % (ns, hexa(p["bg"]))))

        write(os.path.join(d, "widget_badge_%s.xml" % name), head + (
            '<shape %s android:shape="rectangle">\n'
            '    <solid android:color="%s" />\n'
            '    <corners android:radius="6dp" />\n'
            '</shape>\n' % (ns, hexa(p["badgeBg"]))))

        # Carte + ombre simulee : meme empilement que le widget_card d'origine.
        shadow = "#%02X%02X%02X" % p["purple"][1:]
        layers = "" if name in FLAT_CARD_THEMES else "".join(
            '    <item android:left="%sdp" android:right="%sdp" android:top="%sdp" '
            'android:bottom="%sdp">\n'
            '        <shape android:shape="rectangle">\n'
            '            <solid android:color="%s%s" />\n'
            '            <corners android:radius="8dp" />\n'
            '        </shape>\n'
            '    </item>\n' % (l, r, t, b, alpha, shadow[1:])
            for l, r, t, b, alpha in [(3, 3, 5, 0, "#0F"), (2, 2, 4, 1, "#12"),
                                      (1, 1, 2, 2, "#14")])
        note = ('<!-- Fond noir : pas d\'ombre simulee, elle virerait au halo gris.\n'
                '     Les 5dp reserves en bas restent, pour que les paddings des\n'
                '     layouts vaillent la meme chose sur tous les themes. -->\n'
                if name in FLAT_CARD_THEMES else
                '<!-- Les RemoteViews ignorent elevation : l\'ombre est simulee par des\n'
                '     couches translucides decalees vers le bas, comme shadow-md en CSS. -->\n')
        write(os.path.join(d, "widget_card_%s.xml" % name), head + (
            '%s'
            '<layer-list %s>\n%s'
            '    <item android:bottom="5dp">\n'
            '        <shape android:shape="rectangle">\n'
            '            <solid android:color="%s" />\n'
            '            <corners android:radius="8dp" />\n'
            '        </shape>\n'
            '    </item>\n'
            '</layer-list>\n' % (note, ns, layers, hexa(p["card"]))))

        for icon, (path, role) in ICON_PATHS.items():
            write(os.path.join(d, "ic_widget_%s_%s.xml" % (icon, name)), head + (
                '<vector %s\n'
                '    android:width="16dp" android:height="16dp"\n'
                '    android:viewportWidth="24" android:viewportHeight="24"\n'
                '    android:tint="%s">\n'
                '    <path android:fillColor="#000000"\n'
                '        android:pathData="%s" />\n'
                '</vector>\n' % (ns, hexa(p[role]), path)))


# nom -> (trace, role de couleur dans la palette).
# "progress" marque le cours en cours : il porte l'accent, pas le gris attenue.
ICON_PATHS = {
    "clock": ("M12,2A10,10 0 1,0 22,12 10,10 0 0,0 12,2ZM12,20A8,8 0 1,1 20,12 8,8 0 0,1 12,20ZM12.5,7L11,7v6l5.25,3.15 0.75,-1.23 -4.5,-2.67Z", "muted"),
    "pin": ("M12,2C8.13,2 5,5.13 5,9c0,5.25 7,13 7,13s7,-7.75 7,-13C19,5.13 15.87,2 12,2ZM12,11.5A2.5,2.5 0 0,1 12,6.5a2.5,2.5 0 0,1 0,5Z", "muted"),
    "progress": ("M10,16.5l6,-4.5 -6,-4.5v9zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8z", "accentDark"),
}


def main():
    css_path = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_CSS
    with open(css_path, encoding="utf-8") as f:
        css = f.read()
    palettes = build(css)
    gen_java(palettes)
    gen_drawables(palettes)
    print("%d themes -> WidgetPalette.java + %d drawables"
          % (len(THEMES), len(THEMES) * (3 + len(ICON_PATHS))))


if __name__ == "__main__":
    main()
