package de.texturemixer.music;

import de.texturemixer.MixerConfig;
import de.texturemixer.gui.MonoFont;
import de.texturemixer.gui.MusicScreen;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * Zeigt den aktuellen Satz des laufenden Liedes. Es erscheinen nur Wörter, die schon dran sind (kein Spoiler):
 * das gerade gesungene Wort ist gelb und leuchtet, schon gesungene Wörter sind weiß.
 */
public final class MusicHud {
    private MusicHud() {
    }

    private static final FontDescription UNIFORM = new FontDescription.Resource(Identifier.withDefaultNamespace("uniform"));
    private static int lineIndex = -1;
    private static String lineKey = "";
    private static Media.Track cachedTrack;
    private static Lyrics.Result cachedResult;

    // Der Aufbau einer Zeile (Wörter, Breiten) ändert sich nur mit Zeile und Schrift, nicht mit jedem Frame
    private static final class Layout {
        Lyrics.Line line;
        String sig;
        Component[] comp;
        int[] wx;
        int total;
    }

    private static final Layout[] LAYOUTS = {new Layout(), new Layout()}; // 0 = Anzeige im Spiel, 1 = Vorschau im Menü
    private static final int[][] GLOW_NEAR = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
    private static final int[][] GLOW_FAR = {{-2, 0}, {2, 0}, {0, -2}, {0, 2}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};

    public static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,
                Identifier.fromNamespaceAndPath("texturemixer", "music_lyrics"), MusicHud::render);
    }

    private static void render(GuiGraphicsExtractor ctx, DeltaTracker tick) {
        MixerConfig c = MixerConfig.get();
        if (!c.musicOn) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (mc.gui.screen() instanceof MusicScreen) return; // dort gibt es die Vorschau
        Media.want();
        Media.Track t = Media.current();
        if (t == null || !t.playing()) return;
        int cw = ctx.guiWidth(), ch = ctx.guiHeight();
        boolean atTop = "top".equals(c.musicPos);
        float sc = scale(c);
        int lineY = atTop ? 14 : ch - 78 - Math.round(9 * sc);
        if (c.musicCover || c.musicProgress) {
            drawCard(ctx, mc.font, t, cw / 2, atTop ? lineY + Math.round(9 * sc) + 8 : lineY - 30, c);
        }
        if (t != cachedTrack) {
            cachedTrack = t;
            cachedResult = Lyrics.get(t);
        }
        Lyrics.Result res = cachedResult;
        if (res.state != Lyrics.State.READY) return;

        long pos = Media.positionMs(t) + c.musicOffsetMs;
        List<Lyrics.Line> lines = res.lines;
        String key = t.key();
        if (!key.equals(lineKey)) {
            lineKey = key;
            lineIndex = -1;
        }
        int i = find(lines, pos);
        if (i < 0) return;
        Lyrics.Line line = lines.get(i);

        long rel = pos - line.start;
        float in = ease(clamp(rel / 260f));
        long holdUntil = Math.min(line.nextStart, line.end() + 1400);
        float out = 1f;
        if (holdUntil < line.nextStart) out = clamp((holdUntil - pos) / 380f);
        if (out <= 0f) return;
        float alpha = in * out;

        int w = ctx.guiWidth();
        int h = ctx.guiHeight();
        float scale = scale(c);
        boolean top = "top".equals(c.musicPos);
        int y = top ? 14 : h - 78 - Math.round(9 * scale);
        drawLine(ctx, mc.font, line, rel, alpha, w / 2, y + Math.round((1f - in) * 5f), 0);
    }

    private static final int CARD_W = 168;

    /** Kleine Karte: Cover, Titel, Künstler und Fortschrittsleiste (je nach Einstellung). */
    private static void drawCard(GuiGraphicsExtractor ctx, Font font, Media.Track t, int cx, int y, MixerConfig c) {
        int x0 = cx - CARD_W / 2;
        int textX = x0;
        int accent = 0xFF000000 | (c.musicCurrentColor & 0xFFFFFF);
        if (c.musicCover) {
            net.minecraft.resources.Identifier tex = Cover.texture();
            ctx.fill(x0 - 1, y - 1, x0 + 25, y + 25, 0x90000000);
            if (tex != null) {
                ctx.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex, x0, y, 0f, 0f, 24, 24,
                        Cover.SIZE, Cover.SIZE, Cover.SIZE, Cover.SIZE);
            }
            textX = x0 + 30;
        }
        int textW = x0 + CARD_W - textX;
        String title = font.plainSubstrByWidth(t.title(), textW);
        String artist = font.plainSubstrByWidth(t.artist(), textW);
        ctx.text(font, Component.literal(title), textX, y + 2, 0xFFFFFFFF, true);
        if (!artist.isEmpty()) ctx.text(font, Component.literal(artist), textX, y + 13, 0xFFB0B0B0, true);
        if (c.musicProgress && t.durMs() > 0) {
            float f = Math.max(0f, Math.min(1f, Media.positionMs(t) / (float) t.durMs()));
            int by = c.musicCover ? y + 26 : y + 24;
            ctx.fill(x0, by, x0 + CARD_W, by + 2, 0x70000000);
            ctx.fill(x0, by, x0 + Math.round(CARD_W * f), by + 2, accent);
        }
    }

    private static int find(List<Lyrics.Line> lines, long pos) {
        int lo = 0, hi = lines.size() - 1, best = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (lines.get(mid).start <= pos) {
                best = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return best;
    }

    public static float scale(MixerConfig c) {
        return 1.15f * c.musicSize / 100f;
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static float ease(float t) {
        return t * t * (3f - 2f * t);
    }

    private static int lerp(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static int argb(float alpha, int rgb) {
        int a = Math.round(clamp(alpha) * 255f);
        return (Math.max(a, 4) << 24) | (rgb & 0xFFFFFF);
    }

    private static Style style(MixerConfig c) {
        Style s = Style.EMPTY;
        if ("mono".equals(c.musicFont)) s = MonoFont.STYLE;
        else if ("uniform".equals(c.musicFont)) s = Style.EMPTY.withFont(UNIFORM);
        return s.withBold(c.musicBold).withItalic(c.musicItalic)
                .withUnderlined(c.musicUnderline).withStrikethrough(c.musicStrike);
    }

    /** slot: 0 = HUD im Spiel, 1 = Vorschau im Menü (eigener Zwischenspeicher für den Zeilenaufbau). */
    public static void drawLine(GuiGraphicsExtractor ctx, Font font, Lyrics.Line line, long rel, float alpha, int cx, int y,
                                int slot) {
        if (alpha <= 0.01f) return;
        MixerConfig c = MixerConfig.get();
        float scale = scale(c);
        int n = line.words.length;
        Layout lay = LAYOUTS[slot];
        String sig = c.musicFont + (c.musicBold ? "b" : "") + (c.musicItalic ? "i" : "")
                + (c.musicUnderline ? "u" : "") + (c.musicStrike ? "s" : "");
        if (lay.line != line || !sig.equals(lay.sig)) {
            Style base = style(c);
            lay.line = line;
            lay.sig = sig;
            lay.comp = new Component[n];
            lay.wx = new int[n];
            int total = 0;
            for (int i = 0; i < n; i++) {
                lay.comp[i] = Component.literal(line.words[i] + (i < n - 1 ? " " : "")).setStyle(base);
                lay.wx[i] = total;
                total += font.width(lay.comp[i]);
            }
            lay.total = total;
        }
        Component[] comp = lay.comp;
        int[] wx = lay.wx;
        int cur = c.musicCurrentColor & 0xFFFFFF;
        int sung = c.musicSungColor & 0xFFFFFF;
        ctx.pose().pushMatrix();
        ctx.pose().translate(cx - lay.total * scale / 2f, (float) y);
        ctx.pose().scale(scale, scale);
        for (int i = 0; i < n; i++) {
            float reveal = ease(clamp((rel - line.ws[i] + 40) / 180f));
            if (reveal <= 0f) continue; // noch nicht dran: nicht anzeigen
            float done = rel >= line.we[i] ? ease(clamp((rel - line.we[i]) / 320f)) : 0f;
            int rgb = lerp(cur, sung, done);
            float a = alpha * reveal;
            float g = (1f - done) * a;
            if (c.musicGlow && g > 0.03f) {
                int gc = argb(0.30f * g, cur);
                int gc2 = argb(0.13f * g, cur);
                for (int[] d : GLOW_FAR) ctx.text(font, comp[i], wx[i] + d[0], d[1], gc2, false);
                for (int[] d : GLOW_NEAR) ctx.text(font, comp[i], wx[i] + d[0], d[1], gc, false);
            }
            ctx.text(font, comp[i], wx[i], 0, argb(a, rgb), c.musicShadow);
        }
        ctx.pose().popMatrix();
    }
}
