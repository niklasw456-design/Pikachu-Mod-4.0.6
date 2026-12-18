package de.texturemixer.gui;

import de.texturemixer.MixerConfig;
import de.texturemixer.music.Lyrics;
import de.texturemixer.music.Media;
import de.texturemixer.music.MusicHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** Reiter "Music": Lyrics des laufenden Liedes anzeigen (Quelle, Position, Schrift, Farben, Leuchten). */
public class MusicScreen extends Screen {
    private static final String[] FONTS = {"default", "uniform", "mono"};
    private static final String[] FONT_NAMES = {"Default", "Uniform", "Mono"};
    private static final int ROW = 25;

    private final Screen parent;
    private int pxL, pxR, pyT, pyB, rx, rw, ctlX, ctlW;
    private boolean wasLeft, mouseInit;
    private int drag = -1; // 0 = Größe, 1 = Zeitverschiebung
    private Lyrics.Line demo;

    public MusicScreen(Screen parent) {
        super(Component.literal("Music"));
        this.parent = parent;
    }

    private MixerConfig c() {
        return MixerConfig.get();
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        boolean r = super.mouseClicked(event, doubleClick);
        ClickState.set(event.button(), true);
        return r;
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        ClickState.set(event.button(), false);
        return super.mouseReleased(event);
    }

    @Override
    protected void init() {
        ClickState.reset();
        int w = Math.min(this.width - 16, 400);
        int h = Math.min(this.height - 16, 352);
        pxL = (this.width - w) / 2;
        pxR = pxL + w;
        pyT = (this.height - h) / 2;
        pyB = pyT + h;
        rx = pxL + 14;
        rw = w - 28;
        ctlX = rx + 92;
        ctlW = pxR - 14 - ctlX;
        demo = new Lyrics.Line(0, "This is how your lyrics will look", 6000);
        Media.want();
    }

    private int rowY(int i) {
        return pyT + 38 + i * ROW;
    }

    private int tw(String s) {
        return this.font.width(MonoFont.text(s));
    }

    private void txt(GuiGraphicsExtractor ctx, String s, int x, int y, int color) {
        ctx.text(this.font, MonoFont.text(s), x, y, color, false);
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void pick(String title, int current, Consumer<Integer> set) {
        this.minecraft.gui.setScreen(new ColorPickScreen(this, title, current < 0 ? 0xFFFFFF : current, rgb -> {
            if (rgb >= 0) {
                set.accept(rgb & 0xFFFFFF);
                c().save();
            }
        }));
    }

    private int half() {
        return (rw - 6) / 2;
    }

    private int quarter() {
        return (rw - 18) / 4;
    }

    private void click(int mx, int my) {
        MixerConfig c = c();
        int hw = half();
        // 0: An/Aus | Position
        if (in(mx, my, rx, rowY(0), hw, 20)) {
            c.musicOn = !c.musicOn;
            if (c.musicOn) Media.want();
            c.save();
        }
        if (in(mx, my, rx + hw + 6, rowY(0), hw, 20)) {
            c.musicPos = "top".equals(c.musicPos) ? "hotbar" : "top";
            c.save();
        }
        // 1: Quelle | Schrift
        if (in(mx, my, rx, rowY(1), hw, 20)) {
            c.musicSource = (c.musicSource + 1) % Media.SOURCES.length;
            c.save();
        }
        if (in(mx, my, rx + hw + 6, rowY(1), hw, 20)) {
            int i = 0;
            for (int k = 0; k < FONTS.length; k++) if (FONTS[k].equals(c.musicFont)) i = k;
            c.musicFont = FONTS[(i + 1) % FONTS.length];
            c.save();
        }
        // 2: Größe (Regler)
        if (in(mx, my, ctlX, rowY(2), ctlW - 44, 20)) drag = 0;
        // 3: Fett, Kursiv, Unterstrichen, Durchgestrichen
        int q = quarter();
        for (int k = 0; k < 4; k++) {
            if (in(mx, my, rx + k * (q + 6), rowY(3), q, 20)) {
                switch (k) {
                    case 0 -> c.musicBold = !c.musicBold;
                    case 1 -> c.musicItalic = !c.musicItalic;
                    case 2 -> c.musicUnderline = !c.musicUnderline;
                    default -> c.musicStrike = !c.musicStrike;
                }
                c.save();
            }
        }
        // 4: Schatten | Leuchten | Cover | Leiste
        for (int k = 0; k < 4; k++) {
            if (in(mx, my, rx + k * (q + 6), rowY(4), q, 20)) {
                switch (k) {
                    case 0 -> c.musicShadow = !c.musicShadow;
                    case 1 -> c.musicGlow = !c.musicGlow;
                    case 2 -> c.musicCover = !c.musicCover;
                    default -> c.musicProgress = !c.musicProgress;
                }
                c.save();
            }
        }
        // 5/6: Farben
        int cw = (ctlW - 24 - 6) / 2;
        if (in(mx, my, ctlX + 24, rowY(5), cw, 20)) pick("Current Word Color", c.musicCurrentColor, v -> c.musicCurrentColor = v);
        if (in(mx, my, ctlX + 24 + cw + 6, rowY(5), cw, 20)) {
            c.musicCurrentColor = 0xFFD000;
            c.save();
        }
        if (in(mx, my, ctlX + 24, rowY(6), cw, 20)) pick("Sung Words Color", c.musicSungColor, v -> c.musicSungColor = v);
        if (in(mx, my, ctlX + 24 + cw + 6, rowY(6), cw, 20)) {
            c.musicSungColor = 0xFFFFFF;
            c.save();
        }
        // 7: Zeitverschiebung (Regler)
        if (in(mx, my, ctlX, rowY(7), ctlW - 44, 20)) drag = 1;
        // unten: Zurück
        if (in(mx, my, rx, pyB - 30, rw, 22)) onClose();
    }

    private void handleMouse(int mx, int my) {
        if (this.minecraft == null) return;
        boolean left = ClickState.left(this.minecraft);
        if (!mouseInit) {
            mouseInit = true;
            wasLeft = left;
            return;
        }
        boolean press = left && !wasLeft;
        wasLeft = left;
        if (press) click(mx, my);
        if (!left) {
            if (drag >= 0) c().save();
            drag = -1;
        }
        if (left && drag >= 0) {
            float v = Math.max(0f, Math.min(1f, (mx - ctlX) / (float) (ctlW - 44)));
            if (drag == 0) c().musicSize = Math.round((50 + v * 250) / 5f) * 5;
            else c().musicOffsetMs = Math.round((-2000 + v * 4000) / 50f) * 50;
        }
    }

    @Override
    public void onClose() {
        c().save();
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
    }

    private void button(GuiGraphicsExtractor ctx, int x, int y, int w, String label, boolean on, boolean hov) {
        Fx.panel(ctx, x, y, w, 20, on ? Theme.accentFill() : (hov ? Theme.field() : Theme.button()),
                on ? Theme.accent() : (hov ? Theme.hoverBorder() : Theme.border()), 4);
        txt(ctx, label, x + (w - tw(label)) / 2, y + 6, on ? Theme.accentText() : Theme.text());
    }

    private void slider(GuiGraphicsExtractor ctx, int x, int y, int w, float v, String label, boolean hov) {
        Fx.roundRect(ctx, x, y + 8, w, 4, 2, Theme.border());
        int fillW = Math.round(w * v);
        Fx.roundRect(ctx, x, y + 8, Math.max(4, fillW), 4, 2, Theme.accent());
        int kx = x + fillW;
        if (hov) Fx.glow(ctx, kx - 5, y + 5, 10, 10, 5, Theme.accent(), 0.6f);
        Fx.roundRect(ctx, kx - 5, y + 5, 10, 10, 5, Theme.accent());
        txt(ctx, label, x + w + 8, y + 6, Theme.text());
    }

    private void colorRow(GuiGraphicsExtractor ctx, int y, int mx, int my, int rgb) {
        int cw = (ctlW - 24 - 6) / 2;
        Fx.panel(ctx, ctlX, y, 20, 20, 0xFF000000 | rgb, Theme.border(), 4);
        boolean h1 = in(mx, my, ctlX + 24, y, cw, 20);
        boolean h2 = in(mx, my, ctlX + 24 + cw + 6, y, cw, 20);
        button(ctx, ctlX + 24, y, cw, "Pick", false, h1);
        button(ctx, ctlX + 24 + cw + 6, y, cw, "Default", false, h2);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
        handleMouse(mx, my);
        Theme.update();
        Media.want();
        MixerConfig c = c();
        ctx.fill(0, 0, this.width, this.height, Theme.scrim());
        Fx.window(ctx, pxL, pyT, pxR - pxL, pyB - pyT, 10, 1f);
        Fx.roundRect(ctx, pxL + 1, pyT + 1, pxR - pxL - 2, 27, 9, Theme.header(), true, false);
        Fx.rectF(ctx, pxL + 8, pyT + 28f, pxR - pxL - 16, 0.6f, Theme.border());
        Fx.rectF(ctx, pxL + 8, pyT + 27.7f, 60, 1f, Theme.accent());
        txt(ctx, "MUSIC", pxL + 14, pyT + 10, Theme.text());

        int hw = half();
        int q = quarter();
        button(ctx, rx, rowY(0), hw, "Lyrics: " + (c.musicOn ? "ON" : "OFF"), c.musicOn, in(mx, my, rx, rowY(0), hw, 20));
        button(ctx, rx + hw + 6, rowY(0), hw, "Position: " + ("top".equals(c.musicPos) ? "Top center" : "Above hotbar"),
                false, in(mx, my, rx + hw + 6, rowY(0), hw, 20));
        button(ctx, rx, rowY(1), hw, "Source: " + Media.SOURCES[Math.floorMod(c.musicSource, Media.SOURCES.length)],
                false, in(mx, my, rx, rowY(1), hw, 20));
        int fi = 0;
        for (int k = 0; k < FONTS.length; k++) if (FONTS[k].equals(c.musicFont)) fi = k;
        button(ctx, rx + hw + 6, rowY(1), hw, "Font: " + FONT_NAMES[fi], false, in(mx, my, rx + hw + 6, rowY(1), hw, 20));

        txt(ctx, "Size", rx, rowY(2) + 6, Theme.text());
        slider(ctx, ctlX, rowY(2), ctlW - 44, (c.musicSize - 50) / 250f, c.musicSize + "%",
                drag == 0 || in(mx, my, ctlX, rowY(2), ctlW - 44, 20));

        String[] st = {"Bold", "Italic", "Underline", "Strike"};
        boolean[] on = {c.musicBold, c.musicItalic, c.musicUnderline, c.musicStrike};
        for (int k = 0; k < 4; k++) {
            int x = rx + k * (q + 6);
            button(ctx, x, rowY(3), q, st[k], on[k], in(mx, my, x, rowY(3), q, 20));
        }
        String[] st4 = {"Shadow", "Glow", "Cover", "Progress"};
        boolean[] on4 = {c.musicShadow, c.musicGlow, c.musicCover, c.musicProgress};
        for (int k = 0; k < 4; k++) {
            int x = rx + k * (q + 6);
            button(ctx, x, rowY(4), q, st4[k], on4[k], in(mx, my, x, rowY(4), q, 20));
        }

        txt(ctx, "Current word", rx, rowY(5) + 6, Theme.text());
        colorRow(ctx, rowY(5), mx, my, c.musicCurrentColor & 0xFFFFFF);
        txt(ctx, "Sung words", rx, rowY(6) + 6, Theme.text());
        colorRow(ctx, rowY(6), mx, my, c.musicSungColor & 0xFFFFFF);

        txt(ctx, "Sync", rx, rowY(7) + 6, Theme.text());
        slider(ctx, ctlX, rowY(7), ctlW - 44, (c.musicOffsetMs + 2000) / 4000f,
                (c.musicOffsetMs > 0 ? "+" : "") + c.musicOffsetMs + " ms",
                drag == 1 || in(mx, my, ctlX, rowY(7), ctlW - 44, 20));

        // Status
        int sy = rowY(8) + 2;
        String status = Media.status();
        Media.Track t = Media.current();
        if (t != null) status += "   |   " + Lyrics.statusOf(Lyrics.get(t));
        String shown = status;
        while (shown.length() > 8 && tw(shown) > rw) shown = shown.substring(0, shown.length() - 2);
        if (!shown.equals(status)) shown = shown.substring(0, Math.max(0, shown.length() - 1)) + "...";
        txt(ctx, shown, rx, sy, Theme.muted());

        // Vorschau
        int pvY = sy + 14;
        int pvH = pyB - 36 - pvY;
        Fx.panel(ctx, rx, pvY, rw, pvH, Theme.field(), Theme.border(), 5);
        long loop = System.currentTimeMillis() % 8500L;
        float in = Math.min(1f, loop / 260f);
        float out = loop > 6300 ? Math.max(0f, (7500 - loop) / 380f) : 1f;
        float scale = MusicHud.scale(c);
        int ty = pvY + (pvH - Math.round(9 * scale)) / 2;
        MusicHud.drawLine(ctx, this.font, demo, Math.min(loop, 6000), in * out, rx + rw / 2, ty, 1);

        boolean bh = in(mx, my, rx, pyB - 30, rw, 22);
        button(ctx, rx, pyB - 30, rw, "Back", false, bh);
    }
}
