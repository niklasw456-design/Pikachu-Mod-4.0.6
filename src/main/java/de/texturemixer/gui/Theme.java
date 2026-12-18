package de.texturemixer.gui;

import de.texturemixer.MixerConfig;

/**
 * Gemeinsames Farbschema für alle Menüs: moderner Glas-Look in Hell und Dunkel (Gold ist der Akzent).
 * Beim Umschalten blendet jede Farbe weich zwischen beiden Paletten über ({@link #blend()}),
 * der Zustand wird in der Config gespeichert.
 *
 * Jeder Bildschirm ruft in render() einmal {@link #update()} auf, danach liefern die Farb-Methoden
 * den aktuellen (ggf. gerade überblendenden) Wert.
 */
public final class Theme {
    private Theme() {
    }

    /** 0 = hell, 1 = dunkel (animiert). */
    private static float t = -1f;
    private static long lastNs = 0;

    // ---------- Zustand ----------

    /** iOS-Look (statt Classic): größere Rundungen, flache helle Flächen, keine Glanzkanten. */
    public static boolean ios() {
        return MixerConfig.get().uiStyle == 1;
    }

    public static boolean dark() {
        return MixerConfig.get().darkMode;
    }

    public static void toggle() {
        MixerConfig cfg = MixerConfig.get();
        cfg.darkMode = !cfg.darkMode;
        cfg.save();
    }

    /** Aktueller Überblend-Wert: 0 = hell, 1 = dunkel. */
    public static float blend() {
        if (t < 0f) t = dark() ? 1f : 0f;
        return t;
    }

    /** Pro Bild einmal aufrufen: führt den Überblend-Wert bildratenunabhängig nach. */
    public static void update() {
        long now = System.nanoTime();
        float dt = lastNs == 0 ? 0.016f : Math.min(0.1f, (now - lastNs) / 1e9f);
        lastNs = now;
        float target = dark() ? 1f : 0f;
        float cur = blend();
        cur += (target - cur) * (1f - (float) Math.exp(-dt * 9f));
        if (Math.abs(target - cur) < 0.004f) cur = target;
        t = cur;
    }

    // ---------- Farben ----------

    /** Akzentfarbe als RGB: die gewählte aus dem Reiter "Style", sonst Gelb. */
    public static int rgb() {
        int mode = Modes.mode();
        if (mode != 0) return Modes.accent(mode);
        int c = MixerConfig.get().accentColor;
        return c < 0 ? 0xFFC400 : c & 0xFFFFFF;
    }

    /** Helle Variante des Akzents (statt dem hellen Gelb). */
    public static int accentLight() {
        return mix(0xFF000000 | rgb(), 0xFFFFFFFF, 0.6f);
    }


    public static int bg() {
        return tinted(bgBase());
    }

    private static int bgBase() {
        if (ios()) return iosMode() ? iosModeBase(true) : m(0xF2F2F2F7, 0xF01C1C1E);
        return m(0xCCF3F7FF, 0xC20E131C);
    }

    public static int header() {
        return tinted(headerBase());
    }

    private static int headerBase() {
        if (ios()) return iosMode() ? iosModeBase(false) : m(0xCCFFFFFF, 0xCC2C2C2E);
        return m(0x88FFFFFF, 0x5C2A3346);
    }

    public static int border() {
        if (ios()) return m(0x22000000, 0x40FFFFFF);
        return m(0x99FFFFFF, 0x4DFFFFFF);
    }

    public static int accent() {
        return 0xFF000000 | rgb();
    }

    /** Gold-Fläche der Auswahl (hell: zartes Gelb, dunkel: tiefes Gold-Braun). */
    public static int accentFill() {
        return m(mix(0xFF000000 | rgb(), 0xFFFFFFFF, 0.72f), 0x66000000 | rgb());
    }

    /** Text in Akzentfarbe (hell: Dunkelgold, dunkel: helles Gold). */
    public static int accentText() {
        return m(mix(0xFF000000 | rgb(), 0xFF000000, 0.46f), mix(0xFF000000 | rgb(), 0xFFFFFFFF, 0.3f));
    }

    /** Text auf einer vollen Gold-Fläche (immer dunkel). */
    public static int onAccent() {
        int c = rgb();
        float lum = (0.299f * ((c >> 16) & 0xFF) + 0.587f * ((c >> 8) & 0xFF) + 0.114f * (c & 0xFF)) / 255f;
        return lum < 0.5f ? 0xFFFFFFFF : 0xFF1C1B17;
    }

    public static int card() {
        if (ios()) return iosMode() ? m(0xB8FFFFFF, 0x38FFFFFF) : m(0xFFFFFFFF, 0xFF2C2C2E);
        return m(0x99FFFFFF, 0x22FFFFFF);
    }

    public static int cardHover() {
        if (ios()) return iosMode() ? m(0xD8FFFFFF, 0x50FFFFFF) : m(0xFFEDEDF2, 0xFF3A3A3C);
        return m(0xCC000000 | (mix(0xFF000000 | rgb(), 0xFFFFFFFF, 0.8f) & 0xFFFFFF), 0x3C000000 | (mix(0xFF000000 | rgb(), 0xFFFFFFFF, 0.6f) & 0xFFFFFF));
    }

    public static int hoverBorder() {
        return m(mix(0xFF000000 | rgb(), 0xFF000000, 0.1f), 0xB3000000 | rgb());
    }

    /** Hintergrund hinter Vorschaubildern. */
    public static int preview() {
        return m(0xFFE6ECF4, 0x59000000);
    }

    public static int previewTop() {
        return m(0xFFEFF3FA, 0x33000000);
    }

    public static int previewBottom() {
        return m(0xFFD3DAE6, 0x80000000);
    }

    public static int text() {
        if (ios()) return m(0xFF000000, 0xFFFFFFFF);
        return m(0xFF1C1B17, 0xFFF2EFE4);
    }

    public static int muted() {
        if (ios()) return m(0xFF8E8E93, 0xFF98989D);
        return m(0xFF8C8872, 0xFF9C977F);
    }

    /** Gedämpfter Text für Platzhalter und leere Karten. */
    public static int faint() {
        return m(0xFF9A9684, 0xFF6C6858);
    }

    public static int danger() {
        return m(0xFFC0392B, 0xFFFF6F5E);
    }

    public static int dangerFill() {
        return m(0xFFFDE8EA, 0x66FF4D5E);
    }

    public static int dangerFillHover() {
        return m(0xFFF9CFD3, 0x99FF4D5E);
    }

    /** Eingabefelder (Suche, Namen). */
    public static int field() {
        if (ios()) return m(0xFFE9E9EE, 0xFF2C2C2E);
        return m(0xAAFFFFFF, 0x2EFFFFFF);
    }

    public static int fieldFocus() {
        if (ios()) return m(0xFFFFFFFF, 0xFF3A3A3C);
        return m(0xE6FFFFFF, 0x47FFFFFF);
    }

    /** Normale Schaltfläche. */
    public static int button() {
        if (ios()) return m(0xFFFFFFFF, 0xFF3A3A3C);
        return m(0xAAFFFFFF, 0x2AFFFFFF);
    }

    public static int disabledFill() {
        return m(0x66FFFFFF, 0x12FFFFFF);
    }

    public static int disabledText() {
        return m(0xFFB8B39C, 0xFF5B5849);
    }

    public static int scrollbar() {
        return m(0xFFD2CCB0, 0x66000000 | (accentLight() & 0xFFFFFF));
    }

    /** Zeilen-Hover in Listen und die drei Punkte. */
    public static int rowHover() {
        return m(mix(0xFFFFFFFF, 0xFF000000 | rgb(), 0.14f), 0x1F000000 | (accentLight() & 0xFFFFFF));
    }

    public static int soundBarIdle() {
        return m(0xFFCFC8A8, 0x55FFFFFF);
    }

    public static int soundBarHover() {
        return mix(0xFF000000 | rgb(), 0xFF000000, 0.1f);
    }

    /** Leichter Schleier über der Welt hinter dem Menü. */
    public static int scrim() {
        if (ios()) return m(0x33000000, 0x66000000);
        return m(0x40DCE8FF, 0x80060912);
    }

    /** Schimmer der Ladeplatzhalter. */
    public static int shimmer() {
        return m(0xFFFFFFFF, 0x40FFFFFF);
    }

    /** Schatten unter Karten und Fenster. */
    public static int shadow() {
        return m(0xFF000000, 0xFF000000);
    }

    /** Heller Schimmer an der Oberkante von Glasflächen. */
    public static int glassTop() {
        if (ios()) return m(0x00FFFFFF, 0x00FFFFFF);
        return m(0x66FFFFFF, 0x2CFFFFFF);
    }

    /** Feine Lichtkante ganz oben. */
    public static int glassEdge() {
        if (ios()) return m(0x00FFFFFF, 0x00FFFFFF);
        return m(0xB0FFFFFF, 0x50FFFFFF);
    }

    // ---------- Helfer ----------

    /** Legt den Hauch des aktiven Modus (warm, kalt, festlich) über eine Flächenfarbe. */
    /** iOS-Stil mit aktivem Modus (Galaxy, Fire, Ice ...): Flächen werden durchscheinend und bekommen die Farbe des Modus. */
    private static boolean iosMode() {
        return ios() && Modes.mode() != 0;
    }

    private static int iosModeBase(boolean window) {
        int light, dark;
        switch (Modes.mode()) {
            case 1 -> { light = 0xF4FFEFE6; dark = 0xF22A100A; }
            case 2 -> { light = 0xF2E6F4FF; dark = 0xF20C2034; }
            case 3 -> { light = 0xF4FFEDEE; dark = 0xF2241012; }
            case 5 -> { light = 0xF6FFEEF4; dark = 0xF2261019; }
            default -> { light = 0xF2EEE8FF; dark = 0xF2130A24; }
        }
        if (!window) { // Kopfleiste etwas durchscheinender
            light = (light & 0xFFFFFF) | 0xCC000000;
            dark = (dark & 0xFFFFFF) | 0xCC000000;
        }
        return m(light, dark);
    }

    private static int tinted(int argb) {
        int mode = Modes.mode();
        if (mode == 0) return argb;
        int tint = Modes.tint(mode);
        return mix(argb, (argb & 0xFF000000) | (tint & 0xFFFFFF), (tint >>> 24) / 255f * 0.9f);
    }

    private static int m(int light, int dark) {
        return mix(light, dark, blend());
    }

    /** Mischt zwei ARGB-Farben (auch die Transparenz). */
    public static int mix(int c1, int c2, float f) {
        f = f < 0 ? 0 : Math.min(f, 1);
        if (f <= 0f) return c1;
        if (f >= 1f) return c2;
        int r = 0;
        for (int sh = 24; sh >= 0; sh -= 8) {
            int x = (c1 >>> sh) & 0xFF;
            int y = (c2 >>> sh) & 0xFF;
            r |= (Math.round(x + (y - x) * f) & 0xFF) << sh;
        }
        return r;
    }
}
