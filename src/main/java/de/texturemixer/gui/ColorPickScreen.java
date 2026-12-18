package de.texturemixer.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Kleiner Farbwähler (Farbfeld, Farbton, Hex, Palette) mit Vorschau, zum Beispiel für die Farbe des Enchantment-Glints.
 * "Done" gibt die Farbe zurück, "Default" gibt -1 zurück (= nichts ändern), ESC / "Cancel" verwirft.
 */
public class ColorPickScreen extends Screen {

    private static final int[] PALETTE = {
            0xFFFFFF, 0x000000, 0xFF3B30, 0xFF9500, 0xFFE100, 0x7CFF3A,
            0x00C853, 0x00E5FF, 0x2979FF, 0xB052FF, 0xFF4DB8};

    private enum Drag {NONE, SV, HUE}

    private record Ctl(int x, int y, int w, int h, Supplier<String> label,
                       BooleanSupplier selected, BooleanSupplier enabled) {}

    private final Screen parent;
    private final String title;
    private final Consumer<Integer> onPick;
    private final List<Ctl> ctls = new ArrayList<>();
    private final Map<String, Float> anim = new HashMap<>();

    private float hue, sat = 1f, val = 1f;
    private int rgb;

    private EditBox hex;
    private boolean hexBusy = false;
    private boolean focusHexNext = false;

    private int pxL, pxR, pyT, pyB;
    private int svX, svY, svW, svH, hueX, hueY, hueW, hueH;
    private int palX, palY, palW, palH, rx, rw;
    private int footY;

    private Drag drag = Drag.NONE;
    private boolean wasLeft, mouseInit = false;

    private final long openStart = nowMs();
    private long lastFrameNs = System.nanoTime();
    private float dt = 0.016f;
    private float gA = 0f;

    public ColorPickScreen(Screen parent, String title, int startRgb, Consumer<Integer> onPick) {
        super(Component.literal(title));
        this.parent = parent;
        this.title = title;
        this.onPick = onPick;
        setRgb(startRgb < 0 ? 0xB052FF : startRgb, false);
    }

    private static int hsv(float h, float s, float v) {
        h = h - (float) Math.floor(h);
        float c = v * s;
        float hh = h * 6f;
        float x = c * (1f - Math.abs(hh % 2f - 1f));
        float m = v - c;
        float r, g, b;
        switch ((int) hh) {
            case 0 -> { r = c; g = x; b = 0; }
            case 1 -> { r = x; g = c; b = 0; }
            case 2 -> { r = 0; g = c; b = x; }
            case 3 -> { r = 0; g = x; b = c; }
            case 4 -> { r = x; g = 0; b = c; }
            default -> { r = c; g = 0; b = x; }
        }
        int ri = Math.round((r + m) * 255f);
        int gi = Math.round((g + m) * 255f);
        int bi = Math.round((b + m) * 255f);
        return 0xFF000000 | (ri << 16) | (gi << 8) | bi;
    }

    /** Setzt die aktuelle Farbe. Bei Grau/Schwarz bleibt der bisherige Farbton erhalten. */
    private void setRgb(int color, boolean fromHex) {
        rgb = color & 0xFFFFFF;
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float b = (rgb & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float d = max - min;
        val = max;
        sat = max <= 0f ? 0f : d / max;
        if (d > 0.0001f) {
            float h;
            if (max == r) h = ((g - b) / d) % 6f;
            else if (max == g) h = (b - r) / d + 2f;
            else h = (r - g) / d + 4f;
            h /= 6f;
            if (h < 0f) h += 1f;
            hue = h;
        }
        if (!fromHex) syncHex();
    }

    private void fromHsv() {
        rgb = hsv(hue, sat, val) & 0xFFFFFF;
        syncHex();
    }

    private void syncHex() {
        if (hex == null) return;
        hexBusy = true;
        hex.setValue(String.format("%06X", rgb));
        hexBusy = false;
    }

    private void onHex(String text) {
        if (hexBusy) return;
        String t = text.trim();
        if (t.startsWith("#")) t = t.substring(1);
        if (t.length() == 6 && t.matches("[0-9a-fA-F]{6}")) {
            setRgb(Integer.parseInt(t, 16), true);
        }
    }

    private int ink() {
        return 0xFF000000 | rgb;
    }

    private Button hit(int x, int y, int w, int h, Runnable action) {
        Button b = Button.builder(Component.empty(), btn -> action.run()).bounds(x, y, w, h).build();
        b.setAlpha(0f);
        return this.addRenderableWidget(b);
    }

    private void addCtl(int x, int y, int w, int h, Supplier<String> label,
                        BooleanSupplier selected, BooleanSupplier enabled, Runnable action) {
        ctls.add(new Ctl(x, y, w, h, label, selected, enabled));
        hit(x, y, w, h, () -> {
            if (enabled.getAsBoolean()) action.run();
        });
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
        ctls.clear();
        int w = Math.min(this.width - 16, 300);
        pxL = (this.width - w) / 2;
        pxR = pxL + w;
        pyT = Math.max(8, (this.height - 190) / 2);
        pyB = pyT + 190;
        footY = pyB - 26;
        int bx = pxL + 12;
        int bw = w - 24;
        int y = pyT + 40;

        svH = 70;
        svW = Math.max(70, Math.min(160, bw - 84));
        svX = bx;
        svY = y;
        rx = bx + svW + 8;
        rw = bx + bw - rx;
        hex = hex != null ? hex : makeHex();
        hex.setX(rx + 12);
        hex.setY(svY + 36 + 5);
        hex.setWidth(Math.max(20, rw - 16));
        hex.setHeight(10);
        this.addWidget(hex);
        hit(rx, svY + 36, rw, 18, () -> focusHexNext = true);

        hueX = bx;
        hueW = bw;
        hueY = svY + svH + 6;
        hueH = 10;

        palX = bx;
        palY = hueY + hueH + 6;
        palW = (bw - (PALETTE.length - 1) * 2) / PALETTE.length;
        palH = 16;
        for (int k = 0; k < PALETTE.length; k++) {
            final int color = PALETTE[k];
            hit(palX + k * (palW + 2), palY, palW, palH, () -> setRgb(color, false));
        }

        int rxr = pxR - 12;
        addCtl(rxr - 56, footY, 56, 18, () -> "Done", () -> false, () -> true, this::finish);
        addCtl(rxr - 56 - 4 - 66, footY, 66, 18, () -> "Cancel", () -> false, () -> true, this::onClose);
        addCtl(pxL + 12, footY, 66, 18, () -> "Default", () -> false, () -> true, this::reset);
    }

    private EditBox makeHex() {
        EditBox f = new EditBox(this.font, 0, 0, 10, 10, Component.literal("Hex"));
        f.setBordered(false);
        f.setMaxLength(7);
        f.setTextColor(Theme.text());
        f.setValue(String.format("%06X", rgb));
        f.setResponder(this::onHex);
        return f;
    }

    private void finish() {
        onPick.accept(rgb);
        onClose();
    }

    private void reset() {
        onPick.accept(-1);
        onClose();
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        if (hex != null && hex.isFocused()) {
            unfocusHex();
            return false;
        }
        return true;
    }

    private void unfocusHex() {
        if (hex != null && hex.isFocused()) {
            this.setFocused(null);
            hex.setFocused(false);
        }
    }

    private void handleMouse(int mx, int my) {
        if (this.minecraft == null) return;
        boolean left = ClickState.left(this.minecraft);
        if (!mouseInit) {
            mouseInit = true;
            wasLeft = left;
            return;
        }
        boolean pressL = left && !wasLeft;
        wasLeft = left;
        if (drag == Drag.NONE && pressL) {
            if (inside(mx, my, svX, svY, svW, svH)) {
                unfocusHex();
                drag = Drag.SV;
            } else if (inside(mx, my, hueX, hueY, hueW, hueH)) {
                unfocusHex();
                drag = Drag.HUE;
            }
        }
        switch (drag) {
            case SV -> {
                if (!left) {
                    drag = Drag.NONE;
                } else {
                    sat = clamp01((mx - svX) / (float) (svW - 1));
                    val = 1f - clamp01((my - svY) / (float) (svH - 1));
                    fromHsv();
                }
            }
            case HUE -> {
                if (!left) {
                    drag = Drag.NONE;
                } else {
                    hue = clamp01((mx - hueX) / (float) (hueW - 1));
                    fromHsv();
                }
            }
            default -> {
            }
        }
    }

    private static long nowMs() {
        return System.nanoTime() / 1_000_000L;
    }

    private static float clamp01(float v) {
        return v < 0 ? 0 : Math.min(v, 1);
    }

    private static float easeOut(float t) {
        float u = 1 - clamp01(t);
        return 1 - u * u * u;
    }

    private float anim(String key, boolean on) {
        float t = on ? 1f : 0f;
        float v = anim.getOrDefault(key, 0f);
        v += (t - v) * Math.min(1f, dt * 16f);
        if (Math.abs(t - v) < 0.01f) v = t;
        anim.put(key, v);
        return v;
    }

    private static int a(int color, float f) {
        int al = Math.round((color >>> 24) * clamp01(f));
        return (al << 24) | (color & 0xFFFFFF);
    }

    private static int mix(int c1, int c2, float t) {
        t = clamp01(t);
        int r = 0;
        for (int sh = 24; sh >= 0; sh -= 8) {
            int x = (c1 >>> sh) & 0xFF;
            int y = (c2 >>> sh) & 0xFF;
            r |= (Math.round(x + (y - x) * t) & 0xFF) << sh;
        }
        return r;
    }

    private int c(int color) {
        return a(color, gA);
    }

    private int textW(String s) {
        return this.font.width(MonoFont.text(s));
    }

    private void txt(GuiGraphicsExtractor ctx, String s, int x, int y, int color) {
        if ((color >>> 24) < 8) return;
        ctx.text(this.font, MonoFont.text(s), x, y, color, false);
    }

    private void ctxt(GuiGraphicsExtractor ctx, String s, int cx, int y, int color) {
        if ((color >>> 24) < 8) return;
        ctx.text(this.font, MonoFont.text(s), cx - textW(s) / 2, y, color, false);
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void border(GuiGraphicsExtractor c, int x, int y, int w, int h, int color) {
        Fx.outline(c, x, y, w, h, 3, color);
    }

    private static void panel(GuiGraphicsExtractor c, int x, int y, int w, int h, int fill, int border) {
        Fx.panel(c, x, y, w, h, fill, border, 4);
    }

    private String fit(String s, int maxW) {
        if (textW(s) <= maxW) return s;
        while (s.length() > 1 && textW(s + "..") > maxW) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "..";
    }

    private void drawCtl(GuiGraphicsExtractor ctx, Ctl ct, int mx, int my) {
        boolean en = ct.enabled().getAsBoolean();
        boolean sel = ct.selected().getAsBoolean();
        boolean hov = en && inside(mx, my, ct.x(), ct.y(), ct.w(), ct.h());
        String key = "ctl:" + ct.x() + ":" + ct.y();
        float h = anim(key, hov);
        float s = anim(key + "s", sel);
        int bg = !en ? Theme.disabledFill() : mix(mix(Theme.button(), Theme.cardHover(), h), Theme.accent(), s);
        int bd = !en ? Theme.border() : mix(mix(Theme.border(), Theme.hoverBorder(), h), Theme.accent(), s);
        panel(ctx, ct.x(), ct.y(), ct.w(), ct.h(), c(bg), c(bd));
        int tc = !en ? Theme.disabledText() : mix(Theme.text(), Theme.onAccent(), s);
        ctxt(ctx, fit(ct.label().get(), ct.w() - 6), ct.x() + ct.w() / 2, ct.y() + (ct.h() - 8) / 2, c(tc));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
        long nowNs = System.nanoTime();
        dt = Math.min(0.1f, (nowNs - lastFrameNs) / 1e9f);
        lastFrameNs = nowNs;

        handleMouse(mx, my);
        if (focusHexNext && hex != null) {
            focusHexNext = false;
            this.setFocused(hex);
            hex.setFocused(true);
        }

        Theme.update();
        if (hex != null) hex.setTextColor(Theme.text());
        super.extractRenderState(ctx, mx, my, delta);
        float open = easeOut((nowMs() - openStart) / 200f);
        gA = open;
        ctx.fill(0, 0, this.width, this.height, a(Theme.scrim(), gA));

        Fx.window(ctx, pxL, pyT, pxR - pxL, pyB - pyT, 10, gA);
        Fx.roundRect(ctx, pxL + 1, pyT + 1, pxR - pxL - 2, 27, 9, c(Theme.header()), true, false);
        Fx.rectF(ctx, pxL + 8, pyT + 28f, pxR - pxL - 16, 0.6f, c(Theme.border()));
        Fx.rectF(ctx, pxL + 8, pyT + 27.7f, Math.max(1, Math.round((pxR - pxL - 16) * open)), 1f, c(Theme.accent()));
        Fx.roundRect(ctx, pxL + 7, pyT + 8, 3, 12, 2, c(Theme.accent()));
        txt(ctx, fit(title.toUpperCase(), (pxR - pxL) - 28), pxL + 14, pyT + 10, c(Theme.text()));

        drawPicker(ctx, mx, my, delta);
        for (Ctl ct : ctls) drawCtl(ctx, ct, mx, my);
    }

    private void drawPicker(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
        // Farbfeld: links Sättigung, oben Helligkeit
        border(ctx, svX - 1, svY - 1, svW + 2, svH + 2, c(Theme.border()));
        int step = 2;
        for (int x = 0; x < svW; x += step) {
            int w = Math.min(step, svW - x);
            float s = x / (float) Math.max(1, svW - 1);
            ctx.fillGradient(svX + x, svY, svX + x + w, svY + svH, c(hsv(hue, s, 1f)), c(0xFF000000));
        }
        int sx = svX + Math.round(sat * (svW - 1));
        int sy = svY + Math.round((1f - val) * (svH - 1));
        border(ctx, sx - 3, sy - 3, 7, 7, c(0xFF000000));
        border(ctx, sx - 2, sy - 2, 5, 5, c(0xFFFFFFFF));

        // Farbton
        border(ctx, hueX - 1, hueY - 1, hueW + 2, hueH + 2, c(Theme.border()));
        for (int x = 0; x < hueW; x++) {
            ctx.fill(hueX + x, hueY, hueX + x + 1, hueY + hueH, c(hsv(x / (float) Math.max(1, hueW - 1), 1f, 1f)));
        }
        int hx = hueX + Math.round(hue * (hueW - 1));
        border(ctx, hx - 2, hueY - 2, 5, hueH + 4, c(0xFF000000));
        border(ctx, hx - 1, hueY - 1, 3, hueH + 2, c(0xFFFFFFFF));

        // Aktuelle Farbe + Hex
        txt(ctx, "Color", rx, svY, c(Theme.muted()));
        panel(ctx, rx, svY + 11, rw, 20, c(ink()), c(Theme.border()));
        boolean hf = hex != null && hex.isFocused();
        float ha = anim("hex", hf);
        panel(ctx, rx, svY + 36, rw, 18, c(mix(Theme.field(), Theme.fieldFocus(), ha)), c(mix(Theme.border(), Theme.accent(), ha)));
        txt(ctx, "#", rx + 5, svY + 36 + 5, c(Theme.muted()));
        if (hex != null) hex.extractRenderState(ctx, mx, my, delta);

        // Palette
        for (int k = 0; k < PALETTE.length; k++) {
            int x = palX + k * (palW + 2);
            boolean sel = PALETTE[k] == rgb;
            boolean hov = inside(mx, my, x, palY, palW, palH);
            float hv = anim("pal" + k, hov);
            panel(ctx, x, palY, palW, palH, c(0xFF000000 | PALETTE[k]),
                    c(sel ? Theme.accent() : mix(Theme.border(), 0xFFAAB2C0, hv)));
            if (sel) border(ctx, x + 1, palY + 1, palW - 2, palH - 2, c(0xFF000000));
        }
    }
}
