package de.texturemixer.gui;

import de.texturemixer.MixerConfig;
import de.texturemixer.cosmetic.PikachuCosmetic;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Reiter "Cosmetics": Pikachu auf der Schulter (an/aus, Schulter, Position, Größe). Sichtbar in der Außenansicht (F5). */
public class CosmeticsScreen extends Screen {
    private static final int ROW = 27;
    /** {Name, min, max}. */
    private static final Object[][] SLIDERS = {
            {"Height", -6.0, 12.0}, {"Forward", -8.0, 8.0}, {"Side", -10.0, 10.0}, {"Size", 0.2, 0.75}};
    private static final String[] PLACES = {"Shoulder", "Head"};
    private static final String[] IDLES = {"Nothing", "Sleep", "Dance", "Both"};
    private static final String[] HATS = {"None", "Santa", "Shades", "Crown", "Party"};
    private static final String[] ANIMS = {"Idle", "Wave", "Sleep", "Dance"};
    private static final String[] PAGES = {"Placement", "Look & Motion", "Behavior"};
    private int page = 0;

    private final Screen parent;
    private int pxL, pxR, pyT, pyB, rx, rw, ctlX, ctlW;
    private boolean wasLeft, mouseInit;
    private int drag = -1;
    private boolean dragIdle;
    // Vorschau: Figur steht still und dreht sich nur beim Ziehen mit der Maus
    private int pvX, pvY, pvW, pvH;
    private double yaw = Math.toRadians(25);
    private boolean rotating;
    private int lastDragX;
    private boolean armorOn = true;
    private de.texturemixer.Category armorCat;
    private PreviewCache.Body armorBody;

    public CosmeticsScreen(Screen parent) {
        super(Component.literal("Cosmetics"));
        this.parent = parent;
    }

    private PikachuCosmetic.Settings s() {
        return PikachuCosmetic.cfg();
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
        int w = Math.min(this.width - 16, 580);
        int h = Math.min(this.height - 16, 300);
        pxL = (this.width - w) / 2;
        pxR = pxL + w;
        pyT = (this.height - h) / 2;
        pyB = pyT + h;
        rx = pxL + 14;
        pvW = Math.min(196, Math.max(120, w / 3));
        rw = w - 28 - pvW - 12; // links die Einstellungen, rechts die Vorschau
        ctlX = rx + 110;
        ctlW = rx + rw - ctlX;
        pvX = rx + rw + 12;
        pvY = pyT + 38;
        pvH = pyB - 36 - pvY;
        for (de.texturemixer.Category c : de.texturemixer.Category.ALL) {
            if (c.id().equals("armor")) armorCat = c;
        }
    }

    private int rowY(int i) {
        return pyT + 40 + i * ROW;
    }

    private int tw(String s) {
        return this.font.width(MonoFont.text(s));
    }

    private void txt(GuiGraphicsExtractor ctx, String t, int x, int y, int color) {
        ctx.text(this.font, MonoFont.text(t), x, y, color, false);
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private double get(int i) {
        PikachuCosmetic.Settings s = s();
        return switch (i) {
            case 0 -> s.height;
            case 1 -> s.forward;
            case 2 -> s.side;
            default -> s.size;
        };
    }

    private void set(int i, double v) {
        PikachuCosmetic.Settings s = s();
        switch (i) {
            case 0 -> s.height = v;
            case 1 -> s.forward = v;
            case 2 -> s.side = v;
            default -> s.size = v;
        }
    }

    private int pageBtnX(int i) {
        int x = pxR - 14;
        for (int k = PAGES.length - 1; k >= i; k--) x -= tw(PAGES[k]) + 14 + (k == i ? 0 : 4);
        return x;
    }

    private void click(int mx, int my) {
        PikachuCosmetic.Settings s = s();
        if (in(mx, my, pvX, pyB - 30, pvW, 22) && armorCat != null) {
            armorOn = !armorOn;
            return;
        }
        int hw = (rw - 6) / 2;
        for (int i = 0; i < PAGES.length; i++) {
            if (in(mx, my, pageBtnX(i), pyT + 5, tw(PAGES[i]) + 14, 18)) {
                page = i;
                return;
            }
        }
        if (page == 0) {
            if (in(mx, my, rx, rowY(0), rw, 20)) {
                s.enabled = !s.enabled;
                MixerConfig.get().save();
            }
            int tw3 = (rw - 6) / 2;
            for (int i = 0; i < 2; i++) {
                if (in(mx, my, rx + i * (tw3 + 6), rowY(1), tw3, 20) && s.place != i) {
                    s.setPlace(i);
                    MixerConfig.get().save();
                }
            }
            if (s.place == 0) {
                if (in(mx, my, rx, rowY(2), hw, 20)) {
                    s.left = true;
                    MixerConfig.get().save();
                }
                if (in(mx, my, rx + hw + 6, rowY(2), hw, 20)) {
                    s.left = false;
                    MixerConfig.get().save();
                }
            }
            for (int i = 0; i < SLIDERS.length; i++) {
                if (in(mx, my, ctlX, rowY(3 + i), ctlW - 50, 20)) drag = i;
            }
            if (in(mx, my, rx, rowY(7), rw, 20)) {
                s.reset();
                MixerConfig.get().save();
            }
        } else if (page == 2) {
            if (in(mx, my, rx, rowY(0), hw, 20)) {
                s.walk = !s.walk;
                MixerConfig.get().save();
            }
            if (in(mx, my, rx + hw + 6, rowY(0), hw, 20)) {
                s.scare = !s.scare;
                MixerConfig.get().save();
            }
            int q4 = (rw - 18) / 4;
            for (int i = 0; i < IDLES.length; i++) {
                if (in(mx, my, rx + i * (q4 + 6), rowY(2), q4, 20)) {
                    s.idleMode = i;
                    MixerConfig.get().save();
                }
            }
            if (in(mx, my, ctlX, rowY(3), ctlW - 50, 20)) dragIdle = true;
            int q5 = (rw - 24) / 5;
            for (int i = 0; i < HATS.length; i++) {
                if (in(mx, my, rx + i * (q5 + 6), rowY(5), q5, 20)) {
                    s.hat = i;
                    MixerConfig.get().save();
                }
            }
        } else {
            if (in(mx, my, rx, rowY(0), hw, 20)) {
                s.animations = !s.animations;
                MixerConfig.get().save();
            }
            if (in(mx, my, rx + hw + 6, rowY(0), hw, 20)) {
                s.cheer = !s.cheer;
                MixerConfig.get().save();
            }
            int q = (rw - 18) / 4;
            for (int i = 0; i < ANIMS.length; i++) {
                if (in(mx, my, rx + i * (q + 6), rowY(1), q, 20)) {
                    s.anim = i;
                    MixerConfig.get().save();
                }
            }
            for (int i = 0; i < 6; i++) {
                int bx = rx + (i % 2) * (hw + 6), by = rowY(2 + i / 2);
                if (in(mx, my, bx, by, hw, 20)) {
                    final int idx = i;
                    this.minecraft.gui.setScreen(new ColorPickScreen(this, PikachuCosmetic.COLOR_NAMES[i],
                            s.color(i) & 0xFFFFFF, rgb -> {
                        if (rgb >= 0) s.setColor(idx, rgb);
                        else if (s.colors != null) s.colors[idx] = PikachuCosmetic.DEFAULT_COLORS[idx];
                        MixerConfig.get().save();
                        PikachuCosmetic.refreshTexture();
                    }));
                    return;
                }
            }
            if (in(mx, my, rx, rowY(5), rw, 20)) {
                s.colors = null;
                MixerConfig.get().save();
                PikachuCosmetic.refreshTexture();
            }
        }
        if (in(mx, my, rx, pyB - 30, rw, 22)) onClose();
    }

    /** Rüstung für die Vorschau: die Vanilla-Rüstung der ersten Körper-Variante (Diamant, sonst die erste). */
    private PreviewCache.Body armor() {
        if (!armorOn || armorCat == null) return null;
        if (armorBody == null) {
            de.texturemixer.Category.Variant pick = null;
            for (de.texturemixer.Category.Variant v : armorCat.variants()) {
                if (!v.isBody()) continue;
                if (pick == null || "diamond".equals(v.material())) pick = v;
            }
            if (pick == null) return null;
            try {
                armorBody = PreviewCache.loadBody(null, armorCat, pick);
            } catch (RuntimeException e) {
                armorOn = false;
                return null;
            }
        }
        return armorBody == null || armorBody.isEmpty() ? null : armorBody;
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
        if (press) {
            if (in(mx, my, pvX, pvY, pvW, pvH)) {
                rotating = true;
                lastDragX = mx;
            } else {
                click(mx, my);
            }
        }
        if (rotating) {
            if (left) {
                yaw += (mx - lastDragX) * 0.03;
                lastDragX = mx;
            } else {
                rotating = false;
            }
        }
        if (!left) {
            if (drag >= 0 || dragIdle) MixerConfig.get().save();
            drag = -1;
            dragIdle = false;
        }
        if (left && dragIdle && page == 2) {
            double v = Math.max(0.0, Math.min(1.0, (mx - ctlX) / (double) (ctlW - 50)));
            s().idleSeconds = Math.round(3 + v * 57);
        }
        if (left && drag >= 0 && page == 0) {
            double min = (Double) SLIDERS[drag][1], max = (Double) SLIDERS[drag][2];
            double v = Math.max(0.0, Math.min(1.0, (mx - ctlX) / (double) (ctlW - 50)));
            set(drag, Math.round((min + v * (max - min)) * 100.0) / 100.0);
        }
    }

    @Override
    public void onClose() {
        MixerConfig.get().save();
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

    private void button2(GuiGraphicsExtractor ctx, int x, int y, int w, int h, String label, boolean on, boolean hov) {
        Fx.panel(ctx, x, y, w, h, on ? Theme.accentFill() : (hov ? Theme.field() : Theme.button()),
                on ? Theme.accent() : (hov ? Theme.hoverBorder() : Theme.border()), 4);
        txt(ctx, label, x + (w - tw(label)) / 2, y + 5, on ? Theme.accentText() : Theme.text());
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

    /** Skin mit Pikachu (und Rüstung, wenn an); dreht sich nur beim Ziehen mit der Maus. */
    private void drawPreview(GuiGraphicsExtractor ctx, int mx, int my) {
        PikachuCosmetic.Settings s = s();
        Fx.panel(ctx, pvX, pvY, pvW, pvH, Theme.preview(), Theme.border(), 5);
        ctx.fillGradient(pvX + 2, pvY + 2, pvX + pvW - 2, pvY + pvH - 2, Theme.previewTop(), Theme.previewBottom());
        int scale = Math.max(1, (pvH - 34) / BodyView.H);
        // Scissor VOR der Matrix setzen: Er wird mit der aktuellen Matrix umgerechnet, sonst liegt er daneben und die Figur ist unsichtbar
        ctx.enableScissor(pvX + 2, pvY + 2, pvX + pvW - 2, pvY + pvH - 2);
        var pose = ctx.pose();
        pose.pushMatrix();
        pose.translate(pvX + (pvW - BodyView.W * scale) / 2f, pvY + 22);
        pose.scale(scale, scale);
        BodyView.draw(ctx, 0, 0, armor(), yaw, s.enabled ? pikachuOverlay(s) : null);
        pose.popMatrix();
        ctx.disableScissor();
        String hint = "Drag to rotate";
        txt(ctx, hint, pvX + (pvW - tw(hint)) / 2, pvY + 5, Theme.faint());
        String label = armorCat == null ? "Armor: n/a" : "Armor: " + (armorOn ? "ON" : "OFF");
        button(ctx, pvX, pyB - 30, pvW, label, armorOn && armorCat != null, in(mx, my, pvX, pyB - 30, pvW, 22));
    }

    /** Pikachu als kleines Bild an der Stelle, die die Einstellungen im Spiel ergeben (Maße in Skin-Pixeln). */
    private BodyView.Overlay pikachuOverlay(PikachuCosmetic.Settings s) {
        final double ax = s.place == 0 ? (s.left ? s.side : -s.side) : s.side;
        final double ay = 8.0 - s.height;
        final double az = s.forward;
        final double width = 6.0 * (s.size / 0.4);
        return new BodyView.Overlay() {
            @Override
            public boolean behind(double cos, double sin) {
                return az * cos - ax * sin < 0; // Tiefe zum Betrachter: kleiner 0 = hinter der Figur
            }

            @Override
            public void draw(GuiGraphicsExtractor c, float originX, float originY, double cos, double sin) {
                float k = (float) (width * BodyView.Z / 16.0);
                float sx = originX + (float) (ax * cos + az * sin) * BodyView.Z;
                float sy = originY + (float) ay * BodyView.Z;
                if (s.animations) sy += (float) Math.sin(System.currentTimeMillis() / 300.0) * 0.6f;
                var p = c.pose();
                p.pushMatrix();
                p.translate(sx - 8 * k, sy - 16 * k); // Fuß mittig auf dem Ankerpunkt
                p.scale(k, k);
                TabIcons.pikachuSprite(c, 0, 0, s);
                p.popMatrix();
            }
        };
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
        handleMouse(mx, my);
        Theme.update();
        PikachuCosmetic.Settings s = s();
        ctx.fill(0, 0, this.width, this.height, Theme.scrim());
        Fx.window(ctx, pxL, pyT, pxR - pxL, pyB - pyT, 10, 1f);
        Fx.roundRect(ctx, pxL + 1, pyT + 1, pxR - pxL - 2, 27, 9, Theme.header(), true, false);
        Fx.rectF(ctx, pxL + 8, pyT + 28f, pxR - pxL - 16, 0.6f, Theme.border());
        Fx.rectF(ctx, pxL + 8, pyT + 27.7f, 60, 1f, Theme.accent());
        txt(ctx, "COSMETICS", pxL + 14, pyT + 10, Theme.text());

        int hw = (rw - 6) / 2;
        for (int i = 0; i < PAGES.length; i++) {
            int bx = pageBtnX(i), bw = tw(PAGES[i]) + 14;
            button2(ctx, bx, pyT + 5, bw, 18, PAGES[i], page == i, in(mx, my, bx, pyT + 5, bw, 18));
        }
        if (page == 0) {
            button(ctx, rx, rowY(0), rw, "Pikachu: " + (s.enabled ? "ON" : "OFF"), s.enabled, in(mx, my, rx, rowY(0), rw, 20));
            int tw3 = (rw - 6) / 2;
            for (int i = 0; i < 2; i++) {
                int bx = rx + i * (tw3 + 6);
                button(ctx, bx, rowY(1), tw3, PLACES[i], s.place == i, in(mx, my, bx, rowY(1), tw3, 20));
            }
            if (s.place == 0) {
                button(ctx, rx, rowY(2), hw, "Left shoulder", s.left, in(mx, my, rx, rowY(2), hw, 20));
                button(ctx, rx + hw + 6, rowY(2), hw, "Right shoulder", !s.left, in(mx, my, rx + hw + 6, rowY(2), hw, 20));
            } else {
                txt(ctx, "Sits on top of your head.", rx, rowY(2) + 6, Theme.faint());
            }
            for (int i = 0; i < SLIDERS.length; i++) {
                double min = (Double) SLIDERS[i][1], max = (Double) SLIDERS[i][2];
                txt(ctx, (String) SLIDERS[i][0], rx, rowY(3 + i) + 6, Theme.text());
                slider(ctx, ctlX, rowY(3 + i), ctlW - 50, (float) Math.max(0, Math.min(1, (get(i) - min) / (max - min))),
                        String.format(java.util.Locale.ROOT, "%.2f", get(i)),
                        drag == i || in(mx, my, ctlX, rowY(3 + i), ctlW - 50, 20));
            }
            button(ctx, rx, rowY(7), rw, "Reset", false, in(mx, my, rx, rowY(7), rw, 20));
            txt(ctx, "Only you can see Pikachu, in third person (F5).", rx, rowY(8) + 2, Theme.faint());
        } else if (page == 2) {
            button(ctx, rx, rowY(0), hw, "Walks along: " + (s.walk ? "ON" : "OFF"), s.walk, in(mx, my, rx, rowY(0), hw, 20));
            button(ctx, rx + hw + 6, rowY(0), hw, "Scared by hits: " + (s.scare ? "ON" : "OFF"), s.scare, in(mx, my, rx + hw + 6, rowY(0), hw, 20));
            txt(ctx, "When you stand still", rx, rowY(1) + 6, Theme.muted());
            int q4 = (rw - 18) / 4;
            for (int i = 0; i < IDLES.length; i++) {
                int bx = rx + i * (q4 + 6);
                button(ctx, bx, rowY(2), q4, IDLES[i], s.idleMode == i, in(mx, my, bx, rowY(2), q4, 20));
            }
            txt(ctx, "Starts after", rx, rowY(3) + 6, Theme.text());
            slider(ctx, ctlX, rowY(3), ctlW - 50, (float) Math.max(0, Math.min(1, (s.idleSeconds - 3) / 57.0)),
                    (int) s.idleSeconds + " s", dragIdle || in(mx, my, ctlX, rowY(3), ctlW - 50, 20));
            txt(ctx, "Hat", rx, rowY(4) + 6, Theme.muted());
            int q5 = (rw - 24) / 5;
            for (int i = 0; i < HATS.length; i++) {
                int bx = rx + i * (q5 + 6);
                button(ctx, bx, rowY(5), q5, HATS[i], s.hat == i, in(mx, my, bx, rowY(5), q5, 20));
            }
            txt(ctx, "Santa = Christmas hat. Hats show in game, not here.", rx, rowY(6) + 2, Theme.faint());
        } else {
            button(ctx, rx, rowY(0), hw, "Idle motion: " + (s.animations ? "ON" : "OFF"), s.animations, in(mx, my, rx, rowY(0), hw, 20));
            button(ctx, rx + hw + 6, rowY(0), hw, "Cheers at kills: " + (s.cheer ? "ON" : "OFF"), s.cheer, in(mx, my, rx + hw + 6, rowY(0), hw, 20));
            int q = (rw - 18) / 4;
            for (int i = 0; i < ANIMS.length; i++) {
                int bx = rx + i * (q + 6);
                button(ctx, bx, rowY(1), q, ANIMS[i], s.anim == i, in(mx, my, bx, rowY(1), q, 20));
            }
            for (int i = 0; i < 6; i++) {
                int bx = rx + (i % 2) * (hw + 6), by = rowY(2 + i / 2);
                boolean hov = in(mx, my, bx, by, hw, 20);
                Fx.panel(ctx, bx, by, hw, 20, hov ? Theme.field() : Theme.button(), hov ? Theme.hoverBorder() : Theme.border(), 4);
                Fx.roundRect(ctx, bx + 5, by + 4, 12, 12, 3, 0xFF000000 | s.color(i));
                txt(ctx, PikachuCosmetic.COLOR_NAMES[i], bx + 22, by + 6, Theme.text());
            }
            button(ctx, rx, rowY(5), rw, "Reset colors", false, in(mx, my, rx, rowY(5), rw, 20));
            txt(ctx, "Click a part to change its color.", rx, rowY(6) + 2, Theme.faint());
        }

        drawPreview(ctx, mx, my);
        button(ctx, rx, pyB - 30, rw, "Back", false, in(mx, my, rx, pyB - 30, rw, 22));
    }
}
