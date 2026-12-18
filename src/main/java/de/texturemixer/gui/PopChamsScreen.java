package de.texturemixer.gui;

import de.texturemixer.MixerConfig;
import de.texturemixer.killfx.PopChams;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Reiter "Pop Chams": Einstellungen für den Geist, der beim Totem-Pop zurückbleibt. */
public class PopChamsScreen extends Screen {
    private final Screen parent;
    private int pxL, pxR, pyT, pyB, rx, rw, ctlX, ctlW;
    private boolean wasLeft, mouseInit;
    private int drag = -1; // 0 = Deckkraft, 1 = Dauer

    private static final int ROW = 28;

    public PopChamsScreen(Screen parent) {
        super(Component.literal("Pop Chams"));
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
        int w = Math.min(this.width - 16, 380);
        int h = Math.min(this.height - 16, 336);
        pxL = (this.width - w) / 2;
        pxR = pxL + w;
        pyT = (this.height - h) / 2;
        pyB = pyT + h;
        rx = pxL + 14;
        rw = w - 28;
        ctlX = pxL + w / 2 - 20;
        ctlW = pxR - 14 - ctlX;
    }

    private int rowY(int i) {
        return pyT + 40 + i * ROW;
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

    private void pick(String title, int current, java.util.function.Consumer<Integer> set) {
        this.minecraft.gui.setScreen(new ColorPickScreen(this, title, current < 0 ? 0xFFFFFF : current, rgb -> {
            if (rgb >= 0) {
                set.accept(rgb & 0xFFFFFF);
                c().save();
            }
        }));
    }

    private float sliderValue(int mx, int x, int w) {
        return Math.max(0f, Math.min(1f, (mx - x) / (float) w));
    }

    private void click(int mx, int my) {
        MixerConfig c = c();
        int half = (ctlW - 6) / 2;
        // 0: An/Aus
        if (in(mx, my, ctlX, rowY(0), ctlW, 20)) {
            c.popChamsOn = !c.popChamsOn;
            c.save();
        }
        // 1: Deckkraft, 4: Dauer (Schieberegler)
        if (in(mx, my, ctlX, rowY(1), ctlW - 40, 20)) {
            drag = 0;
        }
        if (in(mx, my, ctlX, rowY(4), ctlW - 40, 20)) {
            drag = 1;
        }
        // 2: Füllfarbe, 3: Umrissfarbe
        if (in(mx, my, ctlX + 24, rowY(2), half - 24, 20)) pick("Fill Color", c.popFill, v -> c.popFill = v);
        if (in(mx, my, ctlX + half + 6, rowY(2), half, 20)) {
            c.popFill = -1;
            c.save();
        }
        if (in(mx, my, ctlX + 24, rowY(3), half - 24, 20)) pick("Outline Color", c.popOutline, v -> c.popOutline = v);
        if (in(mx, my, ctlX + half + 6, rowY(3), half, 20)) {
            c.popOutline = -1;
            c.save();
        }
        // 5: Verblassen, 6: Soul Ride
        if (in(mx, my, ctlX, rowY(5), ctlW, 20)) {
            c.popFade = !c.popFade;
            c.save();
        }
        if (in(mx, my, ctlX, rowY(6), ctlW, 20)) {
            c.popSoulRide = !c.popSoulRide;
            c.save();
        }
        // 7: Farbe der Totem-Pop-Partikel
        if (in(mx, my, ctlX + 24, rowY(7), half - 24, 20)) {
            pick("Totem Particle Color", c.totemParticleColor, v -> c.totemParticleColor = v);
        }
        if (in(mx, my, ctlX + half + 6, rowY(7), half, 20)) {
            c.totemParticleColor = -1;
            c.save();
        }
        // unten
        int bw = (rw - 6) / 2;
        if (in(mx, my, rx, pyB - 32, bw, 22)) PopChams.spawnTest();
        if (in(mx, my, rx + bw + 6, pyB - 32, bw, 22)) onClose();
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
            float v = sliderValue(mx, ctlX, ctlW - 40);
            if (drag == 0) c().popOpacity = Math.round((0.05f + v * 0.95f) * 100f) / 100f;
            else c().popDuration = Math.round((1f + v * 14f) * 2f) / 2f;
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

    private void toggle(GuiGraphicsExtractor ctx, int x, int y, int w, boolean on, boolean hov, String yes, String no) {
        Fx.panel(ctx, x, y, w, 20, on ? Theme.accentFill() : (hov ? Theme.field() : Theme.button()),
                on ? Theme.accent() : (hov ? Theme.hoverBorder() : Theme.border()), 4);
        String l = on ? yes : no;
        txt(ctx, l, x + (w - tw(l)) / 2, y + 6, on ? Theme.accentText() : Theme.text());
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

    private void colorRow(GuiGraphicsExtractor ctx, int y, int mx, int my, int rgb, String pickLabel, String noneLabel) {
        int half = (ctlW - 6) / 2;
        Fx.panel(ctx, ctlX, y, 20, 20, rgb >= 0 ? (0xFF000000 | rgb) : Theme.button(), Theme.border(), 4);
        if (rgb < 0) txt(ctx, "-", ctlX + 8, y + 6, Theme.muted());
        boolean h1 = in(mx, my, ctlX + 24, y, half - 24, 20);
        Fx.panel(ctx, ctlX + 24, y, half - 24, 20, h1 ? Theme.field() : Theme.button(), h1 ? Theme.hoverBorder() : Theme.border(), 4);
        txt(ctx, pickLabel, ctlX + 24 + (half - 24 - tw(pickLabel)) / 2, y + 6, Theme.text());
        boolean h2 = in(mx, my, ctlX + half + 6, y, half, 20);
        boolean none = rgb < 0;
        toggle(ctx, ctlX + half + 6, y, half, none, h2, noneLabel, noneLabel);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
        handleMouse(mx, my);
        Theme.update();
        MixerConfig c = c();
        ctx.fill(0, 0, this.width, this.height, Theme.scrim());
        Fx.window(ctx, pxL, pyT, pxR - pxL, pyB - pyT, 10, 1f);
        Fx.roundRect(ctx, pxL + 1, pyT + 1, pxR - pxL - 2, 27, 9, Theme.header(), true, false);
        Fx.rectF(ctx, pxL + 8, pyT + 28f, pxR - pxL - 16, 0.6f, Theme.border());
        Fx.rectF(ctx, pxL + 8, pyT + 27.7f, 60, 1f, Theme.accent());
        txt(ctx, "POP CHAMS", pxL + 14, pyT + 10, Theme.text());

        String[] labels = {"Pop Chams", "Opacity", "Fill color", "Outline color", "Stay time", "Fade out at end", "Soul Ride", "Totem particles"};
        for (int i = 0; i < labels.length; i++) txt(ctx, labels[i], rx, rowY(i) + 6, Theme.text());

        toggle(ctx, ctlX, rowY(0), ctlW, c.popChamsOn, in(mx, my, ctlX, rowY(0), ctlW, 20), "ON", "OFF");
        float ov = (c.popOpacity - 0.05f) / 0.95f;
        slider(ctx, ctlX, rowY(1), ctlW - 40, ov, Math.round(c.popOpacity * 100) + "%",
                drag == 0 || in(mx, my, ctlX, rowY(1), ctlW - 40, 20));
        colorRow(ctx, rowY(2), mx, my, c.popFill, "Pick", "None");
        colorRow(ctx, rowY(3), mx, my, c.popOutline, "Pick", "None");
        float dv = (c.popDuration - 1f) / 14f;
        slider(ctx, ctlX, rowY(4), ctlW - 40, dv, (c.popDuration == Math.floor(c.popDuration)
                ? String.valueOf((int) c.popDuration) : String.valueOf(c.popDuration)) + " s",
                drag == 1 || in(mx, my, ctlX, rowY(4), ctlW - 40, 20));
        toggle(ctx, ctlX, rowY(5), ctlW, c.popFade, in(mx, my, ctlX, rowY(5), ctlW, 20), "ON", "OFF");
        toggle(ctx, ctlX, rowY(6), ctlW, c.popSoulRide, in(mx, my, ctlX, rowY(6), ctlW, 20), "ON", "OFF");
        colorRow(ctx, rowY(7), mx, my, c.totemParticleColor, "Pick", "Default");
        txt(ctx, "Soul Ride: stands still, arms go to a T pose, then rises and fades after 5 blocks.",
                rx, rowY(8) + 2, Theme.faint());

        int bw = (rw - 6) / 2;
        boolean b1 = in(mx, my, rx, pyB - 32, bw, 22);
        boolean b2 = in(mx, my, rx + bw + 6, pyB - 32, bw, 22);
        Fx.panel(ctx, rx, pyB - 32, bw, 22, b1 ? Theme.accentFill() : Theme.button(), b1 ? Theme.accent() : Theme.border(), 4);
        txt(ctx, "Spawn test ghost", rx + (bw - tw("Spawn test ghost")) / 2, pyB - 25, b1 ? Theme.accentText() : Theme.text());
        Fx.panel(ctx, rx + bw + 6, pyB - 32, bw, 22, b2 ? Theme.field() : Theme.button(), b2 ? Theme.hoverBorder() : Theme.border(), 4);
        txt(ctx, "Back", rx + bw + 6 + (bw - tw("Back")) / 2, pyB - 25, Theme.text());
    }
}
