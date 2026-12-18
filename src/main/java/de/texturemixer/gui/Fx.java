package de.texturemixer.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2f;

/**
 * Gemeinsame Zeichenhelfer für den Liquid-Glass-Look. Alle Formen werden in der echten Bildschirmauflösung gezeichnet
 * (nicht in dicken GUI-Pixeln) und haben weich auslaufende Kanten, deshalb sehen Rundungen, Ränder und Leuchten sauber
 * und hochauflösend aus. Alles nur mit Rechtecken gezeichnet, unabhängig von Texturen.
 */
final class Fx {
    private Fx() {
    }

    /** Ein GUI-Pixel besteht aus so vielen echten Bildschirmpixeln. */
    private static int scale() {
        // Höchstens 2 Zeichenpixel pro GUI-Pixel: sieht auf großen Bildschirmen weiterhin glatt aus, spart aber viele Zeichenaufrufe
        return Math.max(1, Math.min(2, (int) Minecraft.getInstance().getWindow().getGuiScale()));
    }

    private static void begin(GuiGraphicsExtractor c, int s) {
        c.pose().pushMatrix();
        c.pose().scale(1f / s, 1f / s);
    }

    private static void end(GuiGraphicsExtractor c) {
        c.pose().popMatrix();
    }

    /** Skaliert die Deckkraft einer ARGB-Farbe. */
    static int alpha(int argb, float f) {
        f = f < 0f ? 0f : Math.min(f, 1f);
        int a = Math.round((argb >>> 24) * f);
        return (a << 24) | (argb & 0xFFFFFF);
    }

    private static void px(GuiGraphicsExtractor c, int x0, int y0, int x1, int y1, int color) {
        if (x1 <= x0 || y1 <= y0 || (color >>> 24) == 0) return;
        c.fill(x0, y0, x1, y1, color);
    }

    /** Wie weit die Rundung in Zeile d (0 = Kante) nach innen reicht, als Bruchzahl (Kantenglättung). */
    private static float ins(float d, float r) {
        if (r <= 0f || d >= r) return 0f;
        double dy = r - d - 0.5;
        return (float) (r - Math.sqrt(Math.max(0.0, r * r - dy * dy)));
    }

    /** Eine Pixelzeile eines gefüllten Rundrechtecks mit weichen Randpixeln. */
    private static void span(GuiGraphicsExtractor c, int x, int ry, int w, float in, int color) {
        int fl = (int) Math.floor(in);
        float cov = 1f - (in - fl);
        px(c, x + fl + 1, ry, x + w - fl - 1, ry + 1, color);
        int ac = alpha(color, cov);
        px(c, x + fl, ry, x + fl + 1, ry + 1, ac);
        px(c, x + w - fl - 1, ry, x + w - fl, ry + 1, ac);
    }

    /** Gefülltes Rundrechteck in Bildschirmpixeln. */
    private static void hiRound(GuiGraphicsExtractor c, int x, int y, int w, int h, int r, int color,
                                boolean top, boolean bottom) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r < 2) {
            px(c, x, y, x + w, y + h, color);
            return;
        }
        int rt = top ? r : 0;
        int rb = bottom ? r : 0;
        corner(c, x, y, w, h, r, rt, true, color);
        px(c, x, y + rt, x + w, y + h - rb, color);
        corner(c, x, y, w, h, r, rb, false, color);
    }

    /**
     * Rundung einer Ecke (oben oder unten). Aufeinanderfolgende Zeilen mit gleicher Kantenglättung werden zu einem
     * höheren Rechteck zusammengefasst, das spart viele Zeichenaufrufe bei gleichem Bild.
     */
    private static void corner(GuiGraphicsExtractor c, int x, int y, int w, int h, int r, int rows, boolean top, int color) {
        int d = 0;
        while (d < rows) {
            float in = ins(d, r);
            int fl = (int) Math.floor(in);
            int covQ = Math.round((1f - (in - fl)) * 8f);
            int e = d + 1;
            while (e < rows) {
                float in2 = ins(e, r);
                int fl2 = (int) Math.floor(in2);
                if (fl2 != fl || Math.round((1f - (in2 - fl2)) * 8f) != covQ) break;
                e++;
            }
            int ya = top ? y + d : y + h - e;
            int yb = top ? y + e : y + h - d;
            px(c, x + fl + 1, ya, x + w - fl - 1, yb, color);
            int ac = alpha(color, covQ / 8f);
            px(c, x + fl, ya, x + fl + 1, yb, ac);
            px(c, x + w - fl - 1, ya, x + w - fl, yb, ac);
            d = e;
        }
    }

    /** Gefülltes Rechteck mit runden Ecken (oben und/oder unten), GUI-Koordinaten. */
    /** Im iOS-Look sind alle Rundungen deutlich größer (bis zur Pille). */
    private static int rad(int r, int w, int h) {
        if (!Theme.ios()) return r;
        return Math.min(Math.max(r + 3, Math.round(r * 1.8f)), Math.min(w, h) / 2);
    }

    static void roundRect(GuiGraphicsExtractor c, int x, int y, int w, int h, int r, int color,
                          boolean top, boolean bottom) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        r = rad(r, w, h);
        int s = scale();
        begin(c, s);
        hiRound(c, x * s, y * s, w * s, h * s, Math.round(r * s * 1.3f), color, top, bottom);
        end(c);
    }

    static void roundRect(GuiGraphicsExtractor c, int x, int y, int w, int h, int r, int color) {
        roundRect(c, x, y, w, h, r, color, true, true);
    }

    /** Fläche mit hauchdünnem Rand und runden Ecken; Füllung und Rand dürfen durchsichtig sein. */
    static void panel(GuiGraphicsExtractor c, int x, int y, int w, int h, int fill, int border, int r) {
        if (w <= 0 || h <= 0) return;
        r = rad(r, w, h);
        int s = scale();
        begin(c, s);
        hiPanel(c, x * s, y * s, w * s, h * s, Math.round(r * s * 1.3f), fill, border, s);
        end(c);
    }

    private static void hiPanel(GuiGraphicsExtractor c, int x, int y, int w, int h, int r, int fill, int border, int s) {
        int bt = Math.max(1, Math.round(s * 0.5f));
        boolean hasB = (border >>> 24) != 0;
        boolean hasF = (fill >>> 24) != 0;
        int bcol = hasB ? border : fill;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r < 2) {
            px(c, x + bt, y + bt, x + w - bt, y + h - bt, fill);
            px(c, x, y, x + w, y + bt, bcol);
            px(c, x, y + h - bt, x + w, y + h, bcol);
            px(c, x, y + bt, x + bt, y + h - bt, bcol);
            px(c, x + w - bt, y + bt, x + w, y + h - bt, bcol);
            return;
        }
        int ri = Math.max(0, r - bt);
        int d = 0;
        while (d < r) {
            boolean bord = d < bt;
            float o = ins(d, r);
            int ol = (int) Math.floor(o);
            int covQ = Math.round((1f - (o - ol)) * 8f);
            int il = 0;
            if (!bord) il = Math.max(ol + 1, (int) Math.ceil(bt + ins(d - bt, ri)));
            // aufeinanderfolgende gleiche Zeilen zusammenfassen
            int e = d + 1;
            while (e < r) {
                boolean bord2 = e < bt;
                if (bord2 != bord) break;
                float o2 = ins(e, r);
                int ol2 = (int) Math.floor(o2);
                if (ol2 != ol || Math.round((1f - (o2 - ol2)) * 8f) != covQ) break;
                if (!bord && Math.max(ol2 + 1, (int) Math.ceil(bt + ins(e - bt, ri))) != il) break;
                e++;
            }
            float cov = covQ / 8f;
            for (int k = 0; k < 2; k++) {
                int ya = k == 0 ? y + d : y + h - e;
                int yb = k == 0 ? y + e : y + h - d;
                if (bord) {
                    px(c, x + ol + 1, ya, x + w - ol - 1, yb, bcol);
                    int ac = alpha(bcol, cov);
                    px(c, x + ol, ya, x + ol + 1, yb, ac);
                    px(c, x + w - ol - 1, ya, x + w - ol, yb, ac);
                } else {
                    px(c, x + ol + 1, ya, x + il, yb, bcol);
                    px(c, x + w - il, ya, x + w - ol - 1, yb, bcol);
                    int ac = alpha(bcol, cov);
                    px(c, x + ol, ya, x + ol + 1, yb, ac);
                    px(c, x + w - ol - 1, ya, x + w - ol, yb, ac);
                    if (w - 2 * il > 0) px(c, x + il, ya, x + w - il, yb, fill);
                }
            }
            d = e;
        }
        px(c, x, y + r, x + bt, y + h - r, bcol);
        px(c, x + w - bt, y + r, x + w, y + h - r, bcol);
        px(c, x + bt, y + r, x + w - bt, y + h - r, fill);
        if (!Theme.ios()) gloss(c, x, y, w, h, r, fill, s);
    }

    /** Flüssiges Glas: heller Schimmer oben, feine Lichtkante, leichter Schatten am unteren Rand. */
    private static void gloss(GuiGraphicsExtractor c, int x, int y, int w, int h, int r, int fill, int s) {
        int fa = fill >>> 24;
        if (fa < 10 || fa >= 0xFA || w < 14 * s || h < 12 * s) return;
        float f = clamp01((fa - 8) / 110f);
        int x0 = x + r, x1 = x + w - r;
        if (x1 - x0 < 4) return;
        int band = Math.min(h / 2, 12 * s);
        int bt = Math.max(1, Math.round(s * 0.5f));
        c.fillGradient(x0, y + bt, x1, y + bt + band, alpha(Theme.glassTop(), f), 0x00FFFFFF);
        px(c, x0, y + bt, x1, y + bt + Math.max(1, s / 2), alpha(Theme.glassEdge(), f));
        int lo = Math.min(h / 3, 6 * s);
        c.fillGradient(x0, y + h - bt - lo, x1, y + h - bt, 0x00000000, alpha(0x16000000, f));
    }

    /** Hauchdünner Rahmen ohne Füllung (Auswahl, Fokus), GUI-Koordinaten. */
    static void outline(GuiGraphicsExtractor c, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        int s = scale();
        begin(c, s);
        hiPanel(c, x * s, y * s, w * s, h * s, Math.round(r * s * 1.3f), 0, color, s);
        end(c);
    }

    /** Gefülltes Rechteck mit Bruchzahl-Koordinaten (zum Beispiel für halb so dünne Linien). */
    static void rectF(GuiGraphicsExtractor c, float x, float y, float w, float h, int color) {
        if ((color >>> 24) == 0 || w <= 0f || h <= 0f) return;
        int s = scale();
        begin(c, s);
        int x0 = Math.round(x * s), y0 = Math.round(y * s);
        px(c, x0, y0, Math.max(x0 + 1, Math.round((x + w) * s)), Math.max(y0 + 1, Math.round((y + h) * s)), color);
        end(c);
    }

    /** Weicher Leuchtrand um eine Fläche (mehrere durchsichtige runde Schichten). */
    static void glow(GuiGraphicsExtractor c, int x, int y, int w, int h, int r, int color, float strength) {
        if (strength <= 0.01f) return;
        for (int i = 7; i >= 1; i -= 2) {
            int e = i * 2;
            soft(c, x - e, y - e, w + 2 * e, h + 2 * e, r + e, alpha(color, 0.09f * strength));
        }
    }

    /**
     * Sehr billiges Rundrechteck für weiche, durchsichtige Schichten (Leuchten, Partikel): Rundung aus wenigen Streifen,
     * nur etwa 11 Zeichenaufrufe statt mehrerer Hundert. Bei so schwacher Deckkraft sind die Stufen nicht zu sehen.
     */
    static void soft(GuiGraphicsExtractor c, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r < 2) {
            c.fill(x, y, x + w, y + h, color);
            return;
        }
        int n = Math.max(3, Math.min(7, r / 2));
        for (int k = 0; k < n; k++) {
            int y0 = k * r / n, y1 = (k + 1) * r / n;
            if (y1 <= y0) continue;
            double dy = r - (y0 + y1) / 2.0;
            int in = (int) Math.round(r - Math.sqrt(Math.max(0.0, (double) r * r - dy * dy)));
            c.fill(x + in, y + y0, x + w - in, y + y1, color);
            c.fill(x + in, y + h - y1, x + w - in, y + h - y0, color);
        }
        c.fill(x, y + r, x + w, y + h - r, color);
    }

    /**
     * Großes Glasfenster: weicher Schatten, Glaskörper, heller Lichtverlauf oben. a = Deckkraft (0..1).
     */
    static void window(GuiGraphicsExtractor c, int x, int y, int w, int h, int r, float a) {
        a = clamp01(a);
        if (a <= 0.01f) return;
        float dk = Theme.blend();
        for (int i = 2; i <= 8; i += 2) {
            float k = 1f - i / 9f;
            roundRect(c, x - i, y - i + 4, w + 2 * i, h + 2 * i, r + i, alpha(0xFF000000, 2f * (0.045f + 0.03f * dk) * k * a));
        }
        panel(c, x, y, w, h, alpha(Theme.bg(), a), alpha(Theme.border(), a), r);
        int top = Math.min(h / 2, 90);
        c.fillGradient(x + 3, y + r + 2, x + w - 3, y + r + 2 + top, alpha(Theme.glassTop(), a * 0.6f), 0x00FFFFFF);
        Modes.draw(c, x, y, w, h, a);
    }

    static float clamp01(float t) {
        return t < 0f ? 0f : Math.min(t, 1f);
    }

    static float easeOut(float t) {
        t = clamp01(t);
        float u = 1f - t;
        return 1f - u * u * u;
    }
}
