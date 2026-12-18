package de.texturemixer.gui;

import com.mojang.blaze3d.platform.NativeImage;
import de.texturemixer.GlintGen;
import de.texturemixer.MixerConfig;
import de.texturemixer.PackApplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Reiter "Glint": fertige, fließende Glints aus eigenem Code (Galaxy, Aqua, Liquid Chrome ...), die mit einem
 * Texturpack nicht möglich sind. Dazu Sichtbarkeit und Farbe. Die Vorschau läuft wie der Glint im Spiel.
 */
public class GlintScreen extends Screen {
    private static final int COLS = 4;
    private static final int TILE = 64; // Größe eines Musters in der Vorschau (Bildschirmpixel)

    private final Screen parent;
    private int pxL, pxR, pyT, pyB, rx, rw;
    private boolean wasLeft, mouseInit, drag;
    private final DynamicTexture[] tex = new DynamicTexture[GlintGen.NAMES.length];
    private final Identifier[] ids = new Identifier[GlintGen.NAMES.length];
    private float shownStrength = Float.NaN;
    private int shownTint = Integer.MIN_VALUE;

    public GlintScreen(Screen parent) {
        super(Component.literal("Glint"));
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
        int h = Math.min(this.height - 16, 310);
        pxL = (this.width - w) / 2;
        pxR = pxL + w;
        pyT = (this.height - h) / 2;
        pyB = pyT + h;
        rx = pxL + 14;
        rw = w - 28;
        for (int i = 0; i < tex.length; i++) {
            if (tex[i] == null || ids[i] == null) {
                NativeImage img = new NativeImage(GlintGen.SIZE, GlintGen.SIZE, false);
                tex[i] = new DynamicTexture(() -> "Glint preview", img);
                ids[i] = Identifier.fromNamespaceAndPath("texturemixer", "glint_preview_" + i);
                this.minecraft.getTextureManager().register(ids[i], tex[i]);
            }
        }
        shownStrength = Float.NaN; // Vorschau neu berechnen
    }

    /** Berechnet die Vorschaubilder neu, wenn sich Sichtbarkeit oder Farbe geändert haben. */
    private void updatePreviews() {
        float st = c().glintStrength;
        int tint = c().glintColor;
        if (st == shownStrength && tint == shownTint) return;
        shownStrength = st;
        shownTint = tint;
        for (int i = 0; i < tex.length; i++) {
            NativeImage img = tex[i].getPixels();
            if (img == null) continue;
            int[] px = GlintGen.pixels(i, st, tint >= 0 ? tint & 0xFFFFFF : -1);
            for (int y = 0; y < GlintGen.SIZE; y++) {
                for (int x = 0; x < GlintGen.SIZE; x++) img.setPixel(x, y, px[y * GlintGen.SIZE + x]);
            }
            tex[i].upload();
        }
    }

    @Override
    public void removed() {
        for (int i = 0; i < tex.length; i++) {
            if (ids[i] != null && this.minecraft != null) this.minecraft.getTextureManager().release(ids[i]);
            tex[i] = null;
            ids[i] = null;
        }
        super.removed();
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

    private int cardW() {
        return (rw - (COLS - 1) * 6) / COLS;
    }

    private int cardH() {
        return TILE + 18;
    }

    private int cardX(int i) {
        return rx + (i % COLS) * (cardW() + 6);
    }

    private int cardY(int i) {
        return pyT + 38 + (i / COLS) * (cardH() + 6);
    }

    private int sliderY() {
        return cardY(COLS) + cardH() + 12;
    }

    private int colorY() {
        return sliderY() + 28;
    }

    private void changed() {
        c().save();
        PackApplier.pending = true; // die Texturen laden neu, wenn das Menü geschlossen wird
    }

    private float strengthAt(int mx) {
        int x0 = rx + 92, w = rw - 92 - 50;
        double t = Math.max(0.0, Math.min(1.0, (mx - x0) / (double) w));
        return Math.round((0.2 + t * 1.8) * 20.0) / 20.0f;
    }

    private void click(int mx, int my) {
        // Karten: 0 = Standard, 1.. = Muster
        for (int i = 0; i <= GlintGen.NAMES.length; i++) {
            if (in(mx, my, cardX(i), cardY(i), cardW(), cardH())) {
                c().glintPreset = i - 1;
                changed();
                return;
            }
        }
        if (in(mx, my, rx + 92, sliderY(), rw - 92 - 50, 20)) {
            drag = true;
            c().glintStrength = strengthAt(mx);
            return;
        }
        int hw = (rw - 6) / 2;
        if (in(mx, my, rx, colorY(), hw, 20)) {
            int cur = c().glintColor < 0 ? 0xFFFFFF : c().glintColor;
            this.minecraft.gui.setScreen(new ColorPickScreen(this, "Glint Color", cur, rgb -> {
                if (rgb >= 0) {
                    c().glintColor = rgb & 0xFFFFFF;
                    changed();
                }
            }));
            return;
        }
        if (in(mx, my, rx + hw + 6, colorY(), hw, 20)) {
            c().glintColor = -1;
            changed();
            return;
        }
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
        if (drag && left) c().glintStrength = strengthAt(mx);
        if (drag && !left) {
            drag = false;
            changed();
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

    /** Zeichnet das Muster gekachelt und diagonal wandernd, wie der Glint auf einem Gegenstand. */
    private void scrolling(GuiGraphicsExtractor ctx, Identifier id, int x, int y, int w, int h, long now, float speed) {
        int off = (int) ((now * speed) % TILE);
        int offY = (int) ((now * speed * 0.55f) % TILE);
        ctx.enableScissor(x, y, x + w, y + h);
        for (int ty = y - TILE + offY; ty < y + h; ty += TILE) {
            for (int tx = x - TILE + off; tx < x + w; tx += TILE) {
                ctx.blit(RenderPipelines.GUI_TEXTURED, id, tx, ty, 0f, 0f, TILE, TILE,
                        GlintGen.SIZE, GlintGen.SIZE, GlintGen.SIZE, GlintGen.SIZE);
            }
        }
        ctx.disableScissor();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
        handleMouse(mx, my);
        // Der Klick kann den Bildschirm gewechselt oder geschlossen haben (Texturen sind dann freigegeben)
        if (this.minecraft == null || this.minecraft.gui.screen() != this || ids[0] == null) return;
        Theme.update();
        updatePreviews();
        long now = System.currentTimeMillis();
        MixerConfig c = c();
        ctx.fill(0, 0, this.width, this.height, Theme.scrim());
        Fx.window(ctx, pxL, pyT, pxR - pxL, pyB - pyT, 10, 1f);
        Fx.roundRect(ctx, pxL + 1, pyT + 1, pxR - pxL - 2, 27, 9, Theme.header(), true, false);
        Fx.rectF(ctx, pxL + 8, pyT + 28f, pxR - pxL - 16, 0.6f, Theme.border());
        Fx.rectF(ctx, pxL + 8, pyT + 27.7f, 60, 1f, Theme.accent());
        txt(ctx, "GLINT", pxL + 14, pyT + 10, Theme.text());

        for (int i = 0; i <= GlintGen.NAMES.length; i++) {
            int x = cardX(i), y = cardY(i), w = cardW(), h = cardH();
            boolean sel = c.glintPreset == i - 1;
            boolean hov = in(mx, my, x, y, w, h);
            if (sel) Fx.glow(ctx, x, y, w, h, 5, Theme.accent(), 0.6f);
            Fx.panel(ctx, x, y, w, h, hov ? Theme.field() : Theme.button(),
                    sel ? Theme.accent() : (hov ? Theme.hoverBorder() : Theme.border()), 5);
            int px = x + (w - (w - 8)) / 2, pw = w - 8, ph = TILE;
            if (i == 0) {
                ctx.fill(px, y + 4, px + pw, y + 4 + ph, 0xFF000000);
                String t = "Minecraft";
                txt(ctx, t, px + (pw - tw(t)) / 2, y + 4 + ph / 2 - 8, 0xFFB38AFF);
                t = "default";
                txt(ctx, t, px + (pw - tw(t)) / 2, y + 4 + ph / 2 + 2, 0xFFB38AFF);
            } else {
                ctx.fill(px, y + 4, px + pw, y + 4 + ph, 0xFF000000);
                scrolling(ctx, ids[i - 1], px, y + 4, pw, ph, now, 0.018f + 0.004f * i);
            }
            String name = i == 0 ? "Default" : GlintGen.NAMES[i - 1];
            txt(ctx, name, x + (w - tw(name)) / 2, y + 4 + ph + 5, sel ? Theme.accentText() : Theme.text());
        }

        // Sichtbarkeit
        int sy = sliderY();
        txt(ctx, "Visibility", rx, sy + 6, Theme.text());
        int sx = rx + 92, sw = rw - 92 - 50;
        float v = (c.glintStrength - 0.2f) / 1.8f;
        Fx.roundRect(ctx, sx, sy + 8, sw, 4, 2, Theme.border());
        int fillW = Math.round(sw * Math.max(0f, Math.min(1f, v)));
        Fx.roundRect(ctx, sx, sy + 8, Math.max(4, fillW), 4, 2, Theme.accent());
        int kx = sx + fillW;
        if (drag || in(mx, my, sx, sy, sw, 20)) Fx.glow(ctx, kx - 5, sy + 5, 10, 10, 5, Theme.accent(), 0.6f);
        Fx.roundRect(ctx, kx - 5, sy + 5, 10, 10, 5, Theme.accent());
        txt(ctx, Math.round(c.glintStrength * 100) + "%", sx + sw + 8, sy + 6, Theme.text());

        // Farbe
        int hw = (rw - 6) / 2;
        int cy = colorY();
        String colLabel = c.glintColor >= 0 ? String.format("Color #%06X", c.glintColor) : "Pick color...";
        button(ctx, rx, cy, hw, colLabel, c.glintColor >= 0, in(mx, my, rx, cy, hw, 20));
        button(ctx, rx + hw + 6, cy, hw, "Original colors", c.glintColor < 0, in(mx, my, rx + hw + 6, cy, hw, 20));
        txt(ctx, "Applies to items, armor and mobs. Textures reload when you close the menu.", rx, cy + 23, Theme.faint());

        button(ctx, rx, pyB - 30, rw, "Back", false, in(mx, my, rx, pyB - 30, rw, 22));
    }
}
