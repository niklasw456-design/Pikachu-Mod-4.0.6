package de.texturemixer.gui;

import de.texturemixer.MixerConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Menü-Modi: Fire, Ice, Christmas und Galaxy. Jeder Modus ändert die Akzentfarbe (sie wechselt langsam zwischen mehreren
 * Farben) und zeichnet Partikel und Schmuck in jedem Fenster. Immer nur ein Modus ist aktiv.
 */
final class Modes {
    private Modes() {}

    static final String[] NAMES = {"Off", "Fire", "Ice", "Christmas", "Galaxy", "Sakura"};
    /** Farbe des Punktes im Auswahlfeld. */
    static final int[] DOTS = {0x9A9684, 0xFF6A1F, 0x7FD8FF, 0xE5383B, 0xA855F7, 0xFF8FB8};

    private static final int[][] PALETTES = {
            {},
            {0xFF3B1F, 0xFF7A18, 0xFFC400, 0xFF5A1F},
            {0x6FD3FF, 0xBFEFFF, 0x4FA8FF, 0xDDF6FF},
            {0xE5383B, 0x2FBF5B, 0xFFC857, 0x2FBF5B},
            {0xA855F7, 0x5B8CFF, 0xE879F9, 0x7C5CFF},
            {0xFF8FB8, 0xFFB3CD, 0xFF6FA3, 0xFFD0E0}};

    static int mode() {
        int m = MixerConfig.get().uiMode;
        return m < 0 || m >= NAMES.length ? 0 : m;
    }

    /** Akzentfarbe des Modus: wandert weich durch die Farbtöne. */
    static int accent(int mode) {
        int[] p = PALETTES[mode];
        double t = System.currentTimeMillis() / 1000.0 * 0.28;
        int n = p.length;
        int i = (int) Math.floor(t) % n;
        float f = (float) (t - Math.floor(t));
        f = f * f * (3 - 2 * f);
        return Theme.mix(0xFF000000 | p[i], 0xFF000000 | p[(i + 1) % n], f) & 0xFFFFFF;
    }

    /** Warmer, kalter oder festlicher Hauch auf den Flächen (ARGB), 0 = keiner. */
    static int tint(int mode) {
        return switch (mode) {
            case 1 -> 0x30FF4A10;
            case 2 -> 0x2A66C8FF;
            case 3 -> 0x1FE5383B;
            case 4 -> 0x347C3CF0;
            case 5 -> 0x2CFF7FB0;
            default -> 0;
        };
    }

    private static float hash(int i, int k) {
        double v = Math.sin(i * 12.9898 + k * 78.233) * 43758.5453;
        return (float) (v - Math.floor(v));
    }

    private static int fade(int rgb, float a) {
        int al = Math.max(0, Math.min(255, Math.round(a * 255)));
        return (al << 24) | (rgb & 0xFFFFFF);
    }

    /** Zeichnet den aktiven Modus in das Rechteck (x, y, w, h). a = Deckkraft des Fensters. */
    static void draw(GuiGraphicsExtractor ctx, int x, int y, int w, int h, float a) {
        int mode = mode();
        if (mode == 0 || a <= 0.02f || w < 40 || h < 40) return;
        double t = System.currentTimeMillis() / 1000.0;
        switch (mode) {
            case 1 -> fire(ctx, x, y, w, h, a, t);
            case 2 -> ice(ctx, x, y, w, h, a, t);
            case 3 -> christmas(ctx, x, y, w, h, a, t);
            case 5 -> sakura(ctx, x, y, w, h, a, t);
            default -> galaxy(ctx, x, y, w, h, a, t);
        }
    }

    private static int particleCount(int w, int h) {
        return Math.max(14, Math.min(70, w * h / 5200));
    }

    // ---------- Fire: aufsteigende Funken, Asche, Glut am unteren Rand ----------

    private static void fire(GuiGraphicsExtractor ctx, int x, int y, int w, int h, float a, double t) {
        ctx.fillGradient(x + 3, y + h - 46, x + w - 3, y + h - 3, 0x00FF4A10, fade(0xFF5A1F, 0.30f * a));
        int n = particleCount(w, h);
        for (int i = 0; i < n; i++) {
            float r1 = hash(i, 1), r2 = hash(i, 2), r3 = hash(i, 3);
            boolean ash = i % 3 == 0; // jede dritte Flocke ist graue Asche
            double speed = ash ? 9 + r2 * 9 : 18 + r2 * 30;
            double rise = (t * speed + r1 * (h + 20)) % (h + 20);
            double py = y + h - rise;
            double px = x + 4 + r1 * (w - 8) + Math.sin(t * (0.7 + r3) + i) * (ash ? 9 : 5);
            float life = (float) (1.0 - rise / (h + 20));
            float flick = 0.7f + 0.3f * (float) Math.sin(t * 9 + i * 3);
            int size = ash ? 1 : (r3 > 0.75f ? 3 : 2);
            int col = ash ? 0xB9B2A8 : Theme.mix(0xFF000000 | 0xFF5A1F, 0xFF000000 | 0xFFD84A, r2) & 0xFFFFFF;
            float al = (ash ? 0.45f : 0.9f) * life * flick * a;
            if (!ash && size >= 2) ctx.fill((int) px - 1, (int) py - 1, (int) px + size + 1, (int) py + size + 1, fade(col, al * 0.22f));
            ctx.fill((int) px, (int) py, (int) px + size, (int) py + size, fade(col, al));
        }
    }

    // ---------- Ice: Schneeflocken, Frostkanten, funkelnde Kristalle ----------

    private static void ice(GuiGraphicsExtractor ctx, int x, int y, int w, int h, float a, double t) {
        ctx.fillGradient(x + 3, y + 3, x + w - 3, y + 30, fade(0xBFEFFF, 0.26f * a), 0x00BFEFFF);
        ctx.fillGradient(x + 3, y + h - 24, x + w - 3, y + h - 3, 0x00BFEFFF, fade(0x9FD8FF, 0.20f * a));
        snow(ctx, x, y, w, h, a, t, 0xEAF8FF);
        int n = Math.max(6, particleCount(w, h) / 4);
        for (int i = 0; i < n; i++) { // Kristalle: kleine funkelnde Kreuze
            float tw = 0.5f + 0.5f * (float) Math.sin(t * (1.2 + hash(i, 4) * 2.2) + i * 5);
            int cx = x + 6 + (int) (hash(i, 5) * (w - 12)), cy = y + 6 + (int) (hash(i, 6) * (h - 12));
            int c = fade(0xFFFFFF, tw * 0.9f * a);
            ctx.fill(cx, cy - 2, cx + 1, cy + 3, c);
            ctx.fill(cx - 2, cy, cx + 3, cy + 1, c);
        }
    }

    private static void snow(GuiGraphicsExtractor ctx, int x, int y, int w, int h, float a, double t, int rgb) {
        int n = particleCount(w, h);
        for (int i = 0; i < n; i++) {
            float r1 = hash(i, 11), r2 = hash(i, 12), r3 = hash(i, 13);
            double speed = 8 + r2 * 16;
            double fall = (t * speed + r1 * (h + 12)) % (h + 12);
            double py = y - 6 + fall;
            double px = x + 3 + r1 * (w - 6) + Math.sin(t * (0.5 + r3) + i * 2) * 8;
            int size = r3 > 0.8f ? 3 : (r3 > 0.4f ? 2 : 1);
            float edge = (float) Math.min(1.0, Math.min(py - y, y + h - py) / 18.0);
            ctx.fill((int) px, (int) py, (int) px + size, (int) py + size, fade(rgb, (0.35f + 0.5f * r2) * Math.max(0f, edge) * a));
        }
    }

    // ---------- Christmas: Schnee und blinkende Lichterketten oben und unten ----------

    private static final int[] BULBS = {0xFF3B3B, 0x3DDC6B, 0xFFD23F, 0x4FA8FF};

    private static void christmas(GuiGraphicsExtractor ctx, int x, int y, int w, int h, float a, double t) {
        snow(ctx, x, y, w, h, a, t, 0xFFFFFF);
        lights(ctx, x + 8, y + 3, w - 16, a, t, false);
        lights(ctx, x + 8, y + h - 5, w - 16, a, t, true);
    }

    private static void lights(GuiGraphicsExtractor ctx, int x, int y, int w, float a, double t, boolean bottom) {
        int bulbs = Math.max(6, w / 28);
        // Draht mit leichtem Durchhang zwischen den Lampen
        int prevX = x, prevY = y;
        for (int i = 1; i <= bulbs * 3; i++) {
            float f = (float) i / (bulbs * 3);
            float seg = (f * bulbs) % 1f;
            int sag = (int) Math.round(Math.sin(seg * Math.PI) * 4);
            int cx = x + Math.round(f * w), cy = y + (bottom ? -sag : sag);
            ctx.fill(prevX, Math.min(prevY, cy), cx + 1, Math.max(prevY, cy) + 1, fade(0x1F6B3A, 0.9f * a));
            prevX = cx;
            prevY = cy;
        }
        for (int i = 0; i <= bulbs; i++) {
            int cx = x + Math.round((float) i / bulbs * w);
            int cy = y + (bottom ? -(i < bulbs ? 5 : 0) : (i < bulbs ? 5 : 0));
            int col = BULBS[i % BULBS.length];
            boolean on = ((int) (t * 1.6) + i) % 3 != 0; // die Lichter blinken der Reihe nach
            float b = on ? 0.75f + 0.25f * (float) Math.sin(t * 6 + i) : 0.25f;
            if (on) { // kleiner Lichthof aus zwei Rechtecken
                int hc = fade(col, 0.16f * a);
                ctx.fill(cx - 4, cy - 1, cx + 5, cy + 3, hc);
                ctx.fill(cx - 2, cy - 3, cx + 3, cy + 5, hc);
            }
            ctx.fill(cx - 1, cy - 1, cx + 2, cy + 3, fade(col, b * a));
            ctx.fill(cx, cy - 2, cx + 1, cy - 1, fade(0x1F6B3A, a)); // Fassung
        }
    }

    // ---------- Sakura: Blütenblätter, die taumeln und herabsinken ----------

    private static final int[] PETALS = {0xFFB3CD, 0xFF8FB8, 0xFFD6E4, 0xFF6FA3};

    private static void sakura(GuiGraphicsExtractor ctx, int x, int y, int w, int h, float a, double t) {
        ctx.fillGradient(x + 3, y + 3, x + w - 3, y + 36, fade(0xFFB7D0, 0.24f * a), 0x00FFB7D0);
        ctx.fillGradient(x + 3, y + h - 32, x + w - 3, y + h - 3, 0x00FF9EC4, fade(0xFF9EC4, 0.18f * a));
        int n = Math.max(10, particleCount(w, h) * 2 / 3);
        for (int i = 0; i < n; i++) {
            float r1 = hash(i, 41), r2 = hash(i, 42), r3 = hash(i, 43);
            double speed = 9 + r2 * 15;
            double fall = (t * speed + r1 * (h + 16)) % (h + 16);
            double py = y - 8 + fall;
            double px = x + 4 + r1 * (w - 8) + Math.sin(t * (0.5 + r3 * 0.8) + i * 2) * 13 + fall * 0.10;
            px = Math.max(x + 4, Math.min(x + w - 4, px));
            float edge = (float) Math.max(0.0, Math.min(1.0, Math.min(py - y, y + h - py) / 16.0));
            if (edge <= 0f) continue;
            float size = 2.6f + r3 * 2.6f;
            float flip = 0.35f + 0.65f * (float) Math.abs(Math.cos(t * (0.9 + r2 * 1.3) + i));
            int col = PETALS[i % PETALS.length];
            int al = Math.round(Math.max(0f, Math.min(1f, (0.55f + 0.4f * r2) * edge * a)) * 255);
            ctx.pose().pushMatrix();
            ctx.pose().translate((float) px, (float) py);
            ctx.pose().rotate((float) (t * (0.7 + r2) + i));
            ctx.pose().scale(flip, 1f);
            int sw = Math.max(3, Math.round(size * 2)), sh = Math.max(2, Math.round(size));
            int hw = sw / 2, hh = Math.max(1, sh / 2);
            int pc = (al << 24) | (col & 0xFFFFFF);
            ctx.fill(-hw + 1, -hh, hw - 1, hh, pc); // Blatt aus zwei Rechtecken: abgerundete Spitzen, nur 3 Zeichenaufrufe
            ctx.fill(-hw, -hh + 1, hw, hh - 1, pc);
            ctx.fill(-hw + 1, -hh, 0, -hh + 1, ((al / 2) << 24) | 0xFFFFFF);
            ctx.pose().popMatrix();
        }
    }

    // ---------- Galaxy: Sterne, Nebel, Sternschnuppen ----------

    private static void galaxy(GuiGraphicsExtractor ctx, int x, int y, int w, int h, float a, double t) {
        ctx.fillGradient(x + 3, y + 3, x + w - 3, y + h - 3, fade(0x2A1060, 0.30f * a), fade(0x0A1A5A, 0.30f * a));
        Fx.glow(ctx, x + w / 5, y + h / 4, w / 3, h / 3, Math.max(8, h / 6), 0xFFA855F7, 0.30f * a);
        Fx.glow(ctx, x + w / 2, y + h / 2, w / 3, h / 3, Math.max(8, h / 6), 0xFF4F7BFF, 0.28f * a);
        int n = Math.max(24, Math.min(64, w * h / 1400));
        for (int i = 0; i < n; i++) {
            float tw = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(t * (0.8 + hash(i, 21) * 2.4) + i * 7));
            int sx = x + 4 + (int) (hash(i, 22) * (w - 8)), sy = y + 4 + (int) (hash(i, 23) * (h - 8));
            int rgb = i % 4 == 0 ? 0xBFD4FF : (i % 4 == 1 ? 0xE9C8FF : 0xFFFFFF);
            int size = hash(i, 24) > 0.9f ? 2 : 1;
            ctx.fill(sx, sy, sx + size, sy + size, fade(rgb, tw * a));
            if (size == 2) {
                ctx.fill(sx - 1, sy, sx, sy + 1, fade(rgb, tw * 0.5f * a));
                ctx.fill(sx + 2, sy, sx + 3, sy + 1, fade(rgb, tw * 0.5f * a));
            }
        }
        // zwei Sternschnuppen, die in Abständen quer durchs Fenster ziehen
        for (int s = 0; s < 2; s++) {
            double cycle = 6.5 + s * 2.3;
            double ph = ((t + s * 3.1) % cycle) / 1.1;
            if (ph >= 1.0) continue;
            double sx = x + w * (0.15 + 0.55 * hash(s + (int) ((t + s * 3.1) / cycle), 31)) + ph * w * 0.35;
            double sy = y + h * (0.05 + 0.4 * hash(s + (int) ((t + s * 3.1) / cycle), 32)) + ph * h * 0.3;
            for (int k = 0; k < 14; k++) {
                float f = 1f - k / 14f;
                int px = (int) (sx - k * 2.4), py = (int) (sy - k * 0.9);
                if (px < x + 2 || py < y + 2 || px > x + w - 3 || py > y + h - 3) continue;
                ctx.fill(px, py, px + 2, py + 1, fade(0xFFFFFF, f * (1f - (float) ph * 0.4f) * a));
            }
        }
    }
}
