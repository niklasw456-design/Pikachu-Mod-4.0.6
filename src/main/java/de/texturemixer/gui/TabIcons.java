package de.texturemixer.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Selbst gezeichnete 16x16-Symbole für die Oberflächen-Reiter (Herzen, Hunger, Hotbar, ...),
 * damit das Symbol wirklich zur Kategorie passt (es gibt dafür keine passenden Minecraft-Items).
 * Gezeichnet wird nur mit Rechtecken, unabhängig von Packs.
 */
final class TabIcons {
    private TabIcons() {
    }

    private static final String[] HEART = {
            ".DD..DD.",
            "DRWDDRRD",
            "DRRRRRRD",
            "DRRRRRRD",
            ".DRRRRD.",
            "..DRRD..",
            "...DD...",
    };
    private static final int[] HEART_COLORS = {0xFF2A0508, 0xFFE8202A, 0xFFFFB4B8};

    private static final String[] PIKA = {
            "DB....BD",
            "DB....BD",
            "DYDDDDYD",
            "DYYYYYYD",
            "DYDYYDYD",
            "DRYYYYRD",
            ".DYWWYD.",
            "..DDDD..",
    };
    private static final int[] PIKA_COLORS = {0xFF3B2A00, 0xFFFFD52F, 0xFFE53935, 0xFFFFFFFF, 0xFF253047};

    private static final String[] NOTE = {
            "...DDDDD",
            "...DWWWD",
            "...DDDDD",
            "...D...D",
            "...D...D",
            ".DDD.DDD",
            "DWWD.DWWD",
            ".DD...DD",
    };
    private static final int[] NOTE_COLORS = {0xFF3B2A00, 0xFFFFC400};

    private static final String[] DRUMSTICK = {
            "...DDDD.",
            "..DLBBBD",
            "..DBBBBD",
            "..DBBBBD",
            ".DWDBBD.",
            "DWWD.DD.",
            "DWD.....",
            ".D......",
    };
    private static final int[] DRUMSTICK_COLORS = {0xFF3B1F0B, 0xFFE09A4A, 0xFFB5651D, 0xFFF2EBDD};

    // ---- 16x16-Symbole (jedes Kästchen = 1 Pixel, scharf auch im großen Rad) ----
    private static final String[] PIKACHU16 = {
            "..DKD......DKD..",
            "..DKD......DKD..",
            "..DKD......DKD..",
            "..DYD......DYD..",
            "..DYYD....DYYD..",
            "...DYDDDDDDYD...",
            "..DYYYYYYYYYYD..",
            ".DYYYYYYYYYYYYD.",
            ".DYYKKYYYYKKYYD.",
            ".DYYKWYYYYKWYYD.",
            ".DYYYYYKKYYYYYD.",
            ".DYRRYYYYYYRRYD.",
            ".DYRRYYDDYYRRYD.",
            "..DYYYYYYYYYYD..",
            "...DDYYYYYYDD...",
            ".....DDDDDD.....",
    };
    private static final int[] PIKACHU16_COLORS = {0xFF4A3300, 0xFFFFD52F, 0xFF253047, 0xFFFFFFFF, 0xFFE53935};

    private static final String[] GHOST16 = {
            "................",
            ".....DDDDDD.....",
            "....DWWWWWWD....",
            "...DWWWWWWWWD...",
            "..DWWWWWWWWWWD..",
            "..DWWKKWWKKWWD..",
            "..DWWKKWWKKWWD..",
            "..DWWWWWWWWWWD..",
            "..DWWWWDDWWWWD..",
            "..DWWWWDDWWWWD..",
            "..DBWWWWWWWWBD..",
            "..DBBWWWWWWBBD..",
            "..DBBBWWWWBBBD..",
            "..DBDBBDDBBDBD..",
            "..DD.DB..BD.DD..",
            "................",
    };
    private static final int[] GHOST16_COLORS = {0xFF1B3A5C, 0xFFDDF3FF, 0xFF8FD3FF, 0xFF10213A};

    private static final String[] PALETTE16 = {
            "................",
            "....DDDDDDDD....",
            "..DDTTTTTTTTDD..",
            ".DTTTTTTTTTTTTD.",
            "DTTRRTTTYYTTTTTD",
            "DTRRRRTTYYTTTTTD",
            "DTTRRTTTTTTUUTTD",
            "DTTTTTTTTTTUUUTD",
            "DTGGTTTDDDTTUUTD",
            "DTGGGTDDDDDTTTTD",
            ".DTGGTTDDDTTTTD.",
            ".DTTTTTTTTTTTD..",
            "..DTTTTTTTTTD...",
            "...DDTTTTTDD....",
            ".....DDDDDD.....",
            "................",
    };
    private static final int[] PALETTE16_COLORS = {0xFF3B2A00, 0xFFE8C990, 0xFFE8202A, 0xFFFFC400, 0xFF2BD94A, 0xFF3B82F6, 0xFF3B2A00};

    private static final String[] NOTE16 = noteArt();
    private static final int[] NOTE16_COLORS = {0xFF3B2A00, 0xFFFFC400, 0xFFFFEE99};

    /** Zwei verbundene Achtelnoten, aus Formen zusammengesetzt. */
    private static String[] noteArt() {
        char[][] g = new char[16][16];
        for (char[] row : g) java.util.Arrays.fill(row, '.');
        rect(g, 4, 1, 14, 4, 'D');
        rect(g, 5, 2, 13, 3, 'G');
        rect(g, 6, 2, 12, 2, 'L');
        rect(g, 4, 5, 6, 12, 'D');
        rect(g, 5, 5, 5, 12, 'G');
        rect(g, 12, 5, 14, 12, 'D');
        rect(g, 13, 5, 13, 12, 'G');
        ellipse(g, 2.5f, 12.5f, 3.4f, 2.6f, 'D');
        ellipse(g, 2.5f, 12.5f, 2.4f, 1.6f, 'G');
        ellipse(g, 10.5f, 12.5f, 3.4f, 2.6f, 'D');
        ellipse(g, 10.5f, 12.5f, 2.4f, 1.6f, 'G');
        g[12][1] = 'L';
        g[12][9] = 'L';
        String[] rows = new String[16];
        for (int i = 0; i < 16; i++) rows[i] = new String(g[i]);
        return rows;
    }

    private static void rect(char[][] g, int x1, int y1, int x2, int y2, char ch) {
        for (int y = y1; y <= y2; y++) for (int x = x1; x <= x2; x++) g[y][x] = ch;
    }

    private static void ellipse(char[][] g, float cx, float cy, float rx, float ry, char ch) {
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                float dx = (x + 0.5f - cx) / rx, dy = (y + 0.5f - cy) / ry;
                if (dx * dx + dy * dy <= 1f) g[y][x] = ch;
            }
        }
    }

    /** Pikachu-Gesicht in den Farben der Cosmetics-Einstellungen (16x16, Skalierung über die Matrix des Aufrufers). */
    static void pikachuSprite(GuiGraphicsExtractor c, int x, int y, de.texturemixer.cosmetic.PikachuCosmetic.Settings s) {
        int[] cols = {0xFF4A3300, s.color(0), s.color(2), s.color(4), s.color(3)};
        pixels16(c, x, y, PIKACHU16, "DYKWR", cols);
    }

    /** 16x16, ein Kästchen = 1 Pixel. */
    private static void pixels16(GuiGraphicsExtractor c, int x, int y, String[] rows, String keys, int[] colors) {
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            int col = 0;
            while (col < row.length()) {
                char ch = row.charAt(col);
                int end = col;
                while (end < row.length() && row.charAt(end) == ch) end++;
                int k = keys.indexOf(ch);
                if (k >= 0) c.fill(x + col, y + r, x + end, y + r + 1, colors[k]);
                col = end;
            }
        }
    }

    /** @return true, wenn für diese Kategorie ein eigenes Symbol gezeichnet wurde */
    static boolean draw(GuiGraphicsExtractor c, String id, int x, int y) {
        switch (id) {
            case "hud_menu" -> c.blit(RenderPipelines.GUI_TEXTURED,
                    Identifier.fromNamespaceAndPath("texturemixer", "textures/gui/hud_tab.png"),
                    x, y, 0f, 0f, 16, 16, 64, 64, 64, 64);
            case "end_crystal" -> img(c, "crystal", x, y);
            case "obsidian" -> img(c, "obsidian", x, y);
            case "crying_obsidian" -> img(c, "crying_obsidian", x, y);
            case "cobweb" -> img(c, "cobweb", x, y);
            case "kill_fx" -> img(c, "skull", x, y);
            case "custom_sky" -> img(c, "sky", x, y);
            case "glint" -> img128(c, "glint", x, y);
            case "hit_sounds" -> img128(c, "hit_sounds", x, y);
            case "fire" -> flicker(c, x, y);
            case "theme_toggle" -> img128(c, Theme.dark() ? "sun" : "moon", x, y);
            case "cosmetics" -> pixels16(c, x, y, PIKACHU16, "DYKWR", PIKACHU16_COLORS);
            case "music" -> pixels16(c, x, y, NOTE16, "DGL", NOTE16_COLORS);
            case "pop_chams" -> pixels16(c, x, y, GHOST16, "DWBK", GHOST16_COLORS);
            case "style" -> pixels16(c, x, y, PALETTE16, "DTRYGUH", PALETTE16_COLORS);
            case "hearts" -> pixels(c, x, y, HEART, "DRW", HEART_COLORS);
            case "hunger" -> pixels(c, x, y, DRUMSTICK, "DLBW", DRUMSTICK_COLORS);
            case "hotbar" -> hotbar(c, x, y);
            case "hotbar_selection" -> selection(c, x, y);
            case "inventory" -> inventory(c, x, y);
            case "xp_bar" -> xpBar(c, x, y);
            case "crosshair" -> crosshair(c, x, y);
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void img(GuiGraphicsExtractor c, String name, int x, int y) {
        c.blit(RenderPipelines.GUI_TEXTURED,
                Identifier.fromNamespaceAndPath("texturemixer", "textures/gui/" + name + "_tab.png"),
                x, y, 0f, 0f, 16, 16, 64, 64, 64, 64);
    }

    private static void img128(GuiGraphicsExtractor c, String name, int x, int y) {
        c.blit(RenderPipelines.GUI_TEXTURED,
                Identifier.fromNamespaceAndPath("texturemixer", "textures/gui/" + name + "_tab.png"),
                x, y, 0f, 0f, 16, 16, 128, 128, 128, 128);
    }

    /** Das Feuer-Bild, das leise flackert: die Flamme streckt und staucht sich ein wenig, der Boden bleibt stehen. */
    private static void flicker(GuiGraphicsExtractor c, int x, int y) {
        double t = (System.currentTimeMillis() % 100000L) / 1000.0;
        float sy = 1f + 0.045f * (float) (Math.sin(t * 7.0) + 0.6 * Math.sin(t * 13.0 + 1.0));
        float sx = 1f - 0.012f * (float) Math.sin(t * 7.0);
        c.pose().pushMatrix();
        c.pose().translate(x + 8f, y + 15f);
        c.pose().scale(sx, sy);
        c.pose().translate(-8f, -15f);
        img128(c, "fire", 0, 0);
        c.pose().popMatrix();
    }

    private static void row(GuiGraphicsExtractor c, int cx, int y, float hw, int color) {
        int x0 = Math.round(cx - hw), x1 = Math.round(cx + hw);
        if (x1 > x0) c.fill(x0, y, x1, y + 1, color);
    }

    /**
     * Animiertes Feuer: drei ineinanderliegende Flammen (rot, orange, gelb) mit weich schwankender Spitze und
     * aufsteigenden Funken. Gezeichnet auf einem 64x64-Raster, das auf 16x16 verkleinert wird.
     */
    private static void fire(GuiGraphicsExtractor c, int x, int y) {
        double t = (System.currentTimeMillis() % 100000L) / 1000.0;
        c.pose().pushMatrix();
        c.pose().translate((float) x, (float) y);
        c.pose().scale(0.25f, 0.25f);
        int[] colors = {0xFFE0360F, 0xFFFF7A14, 0xFFFFC52E, 0xFFFFF2A8};
        float[] width = {1.0f, 0.74f, 0.5f, 0.28f};
        float[] topShift = {0f, 9f, 20f, 31f};
        for (int layer = 0; layer < 4; layer++) {
            double flick = Math.sin(t * (9.0 + layer * 1.7) + layer) * 3.0 + Math.sin(t * 5.3 + layer * 2.0) * 2.0;
            float top = 4f + topShift[layer] + (float) flick * (1f - layer * 0.18f);
            float bottom = 61f - layer * 1.5f;
            for (int yy = Math.round(top); yy <= bottom; yy++) {
                float v = (yy - top) / Math.max(1f, bottom - top);
                double sway = Math.sin(t * 6.0 + v * 4.0 + layer * 0.9) * 5.0 * (1.0 - v) * (1f - layer * 0.15f);
                float hw = (float) (26.0 * width[layer] * Math.pow(Math.sin(Math.PI * Math.pow(v, 0.72)), 0.85));
                row(c, 32 + Math.round((float) sway), yy, hw, colors[layer]);
            }
        }
        // Funken steigen auf
        for (int i = 0; i < 4; i++) {
            double ph = (t * 0.9 + i * 0.27) % 1.0;
            int sx = 32 + (int) Math.round(Math.sin(i * 2.4 + t * 2.0) * (10 + 5 * i));
            int sy = 34 - (int) Math.round(ph * 32);
            int sz = ph < 0.7 ? 3 : 2;
            c.fill(sx, sy, sx + sz, sy + sz, (((int) (255 * (1.0 - ph))) << 24) | 0xFFD34D);
        }
        c.pose().popMatrix();
    }

    /** Pixelbild mit Faktor 2, mittig im 16x16-Feld. */
    private static void pixels(GuiGraphicsExtractor c, int x, int y, String[] rows, String keys, int[] colors) {
        int w = rows[0].length() * 2;
        int h = rows.length * 2;
        int ox = x + (16 - w) / 2;
        int oy = y + (16 - h) / 2;
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            int col = 0;
            while (col < row.length()) {
                char ch = row.charAt(col);
                int end = col;
                while (end < row.length() && row.charAt(end) == ch) end++;
                int k = keys.indexOf(ch);
                if (k >= 0) {
                    c.fill(ox + col * 2, oy + r * 2, ox + end * 2, oy + r * 2 + 2, colors[k]);
                }
                col = end;
            }
        }
    }

    private static void frame(GuiGraphicsExtractor c, int x1, int y1, int x2, int y2, int t, int color) {
        c.fill(x1, y1, x2, y1 + t, color);
        c.fill(x1, y2 - t, x2, y2, color);
        c.fill(x1, y1 + t, x1 + t, y2 - t, color);
        c.fill(x2 - t, y1 + t, x2, y2 - t, color);
    }

    /** Leiste mit drei Slots. */
    private static void hotbar(GuiGraphicsExtractor c, int x, int y) {
        c.fill(x, y + 4, x + 16, y + 12, 0xFF111111);
        c.fill(x + 1, y + 5, x + 15, y + 11, 0xFF2E2E2E);
        for (int i = 0; i < 3; i++) {
            int sx = x + 1 + i * 5;
            c.fill(sx, y + 6, sx + 4, y + 10, 0xFF5C5C5C);
        }
    }

    /** Heller Auswahlrahmen. */
    private static void selection(GuiGraphicsExtractor c, int x, int y) {
        frame(c, x + 1, y + 1, x + 15, y + 15, 1, 0xFF111111);
        frame(c, x + 2, y + 2, x + 14, y + 14, 2, 0xFFFFFFFF);
    }

    /** Kleines Inventar-Fenster mit 3x3 Slots. */
    private static void inventory(GuiGraphicsExtractor c, int x, int y) {
        int ox = x;
        int oy = y;
        c.fill(ox, oy, ox + 15, oy + 15, 0xFF111111);
        c.fill(ox + 1, oy + 1, ox + 14, oy + 14, 0xFFC6C6C6);
        c.fill(ox + 1, oy + 1, ox + 14, oy + 2, 0xFFFFFFFF);
        c.fill(ox + 1, oy + 1, ox + 2, oy + 14, 0xFFFFFFFF);
        c.fill(ox + 1, oy + 13, ox + 14, oy + 14, 0xFF555555);
        c.fill(ox + 13, oy + 1, ox + 14, oy + 14, 0xFF555555);
        for (int r = 0; r < 3; r++) {
            for (int q = 0; q < 3; q++) {
                int sx = ox + 3 + q * 4;
                int sy = oy + 3 + r * 4;
                c.fill(sx, sy, sx + 3, sy + 3, 0xFF8B8B8B);
            }
        }
    }

    /** Waagerechte Leiste, links grün gefüllt. */
    private static void xpBar(GuiGraphicsExtractor c, int x, int y) {
        c.fill(x, y + 5, x + 16, y + 11, 0xFF111111);
        c.fill(x + 1, y + 6, x + 15, y + 10, 0xFF4A4A4A);
        c.fill(x + 1, y + 6, x + 10, y + 10, 0xFF63E020);
        c.fill(x + 1, y + 6, x + 10, y + 7, 0xFFB4FF7A);
    }

    /** Fadenkreuz-Plus mit dunklem Rand. */
    private static void crosshair(GuiGraphicsExtractor c, int x, int y) {
        c.fill(x + 1, y + 6, x + 15, y + 10, 0xFF111111);
        c.fill(x + 6, y + 1, x + 10, y + 15, 0xFF111111);
        c.fill(x + 2, y + 7, x + 14, y + 9, 0xFFFFFFFF);
        c.fill(x + 7, y + 2, x + 9, y + 14, 0xFFFFFFFF);
    }
}
