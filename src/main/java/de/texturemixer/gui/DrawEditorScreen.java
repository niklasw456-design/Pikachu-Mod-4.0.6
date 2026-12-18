package de.texturemixer.gui;

import de.texturemixer.DrawSlots;
import de.texturemixer.TextureMixerClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Pixel-Editor für eigene Texturen (Standard 32 x 32). Werkzeuge: Stift, Radierer, Füllen, Pipette, Spiegeln,
 * Rückgängig. Farbe: Farbfeld, Farbton, Hex und Palette. Im Hintergrund liegt die Vanilla-Textur verblasst als Vorlage.
 *
 * Maus: Links = malen, Rechts = löschen. Erst "Done" speichert (als PNG im Pack "My Drawings"),
 * ESC / "Cancel" verwirft. Der Code der Bedienung folgt dem Editor für das Fadenkreuz.
 */
public class DrawEditorScreen extends Screen {

    private static final int[] PALETTE = {
            0xFFFFFF, 0x000000, 0xFF3B30, 0xFF9500, 0xFFE100, 0x7CFF3A,
            0x00C853, 0x00E5FF, 0x2979FF, 0xB052FF, 0xFF4DB8};

    private enum Tool {
        PEN("Pencil"), ERASER("Eraser"), FILL("Fill"), PICK("Picker");
        final String label;

        Tool(String label) {
            this.label = label;
        }
    }

    private enum Drag {NONE, CANVAS, CANVAS_ERASE, SV, HUE}

    private record Ctl(int x, int y, int w, int h, Supplier<String> label,
                       BooleanSupplier selected, BooleanSupplier enabled) {}

    private final Screen parent;
    private final Runnable onApply;
    private final String title;
    private final List<DrawSlots.Slot> slots;
    private final List<int[]> data = new ArrayList<>();
    private final List<int[]> templates = new ArrayList<>();
    private final List<Ctl> ctls = new ArrayList<>();
    private final Map<String, Float> anim = new HashMap<>();
    private final ArrayDeque<int[]> undo = new ArrayDeque<>();

    // aktuelle Leinwand
    private int cur = 0;
    private int W = 32, H = 32;
    private int[] px;
    private int[] tp;
    private boolean showTemplate = true;

    private float hue, sat = 1f, val = 1f;
    private int rgb = 0xFFE100;
    private Tool tool = Tool.PEN;
    private boolean symX, symY, grid = true;

    // Hex-Feld
    private EditBox hex;
    private boolean hexBusy = false;
    private boolean focusHexNext = false;

    // Layout (in init berechnet)
    private int pxL, pxR, pyT, pyB;
    private int cs, canvasX, canvasY, prevX, prevY, prevSize;
    private int svX, svY, svW, svH, hueX, hueY, hueW, hueH;
    private int palX, palY, palW, palH, bx, bw, rx, rw;
    private int footY;

    // Maus
    private Drag drag = Drag.NONE;
    private boolean wasLeft, wasRight, mouseInit = false;
    private int lastCx = -1, lastCy = -1;

    // Animation
    private final long openStart = nowMs();
    private long lastFrameNs = System.nanoTime();
    private float dt = 0.016f;
    private float gA = 0f;

    public DrawEditorScreen(Screen parent, String title, List<DrawSlots.Slot> slots, Runnable onApply) {
        super(Component.literal("Draw Your Own"));
        this.parent = parent;
        this.title = title;
        this.slots = slots;
        this.onApply = onApply;
        for (DrawSlots.Slot s : slots) {
            int[] d = DrawSlots.load(s);
            data.add(d != null ? d : new int[s.w() * s.h()]);
            templates.add(DrawSlots.vanillaPixels(s));
        }
        useSlot(0);
        setRgb(rgb, false);
    }

    private void useSlot(int i) {
        cur = Math.max(0, Math.min(i, slots.size() - 1));
        DrawSlots.Slot s = slots.get(cur);
        W = s.w();
        H = s.h();
        px = data.get(cur);
        tp = templates.get(cur);
        undo.clear();
    }

    // ---------- Farbe ----------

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

    // ---------- Aufbau ----------

    private Button hit(int x, int y, int w, int h, Runnable action) {
        Button b = Button.builder(Component.empty(), btn -> action.run()).bounds(x, y, w, h).build();
        b.setAlpha(0f); // Klickfläche, gezeichnet wird alles selbst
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

        int rightMin = 190;
        pyT = 8;
        pyB = this.height - 8;
        footY = pyB - 24;
        int bodyTop = pyT + 38;
        int bodyBot = footY - 8;

        // Zeichenfläche links so groß wie möglich
        int availH = bodyBot - bodyTop;
        int availW = this.width - 16 - 12 - 14 - 12 - rightMin;
        cs = Math.max(1, Math.min(16, Math.min(availH / H, availW / W)));
        int canvasW = cs * W;
        int canvasH = cs * H;

        int w = Math.max(360, 12 + canvasW + 14 + rightMin + 12);
        w = Math.min(w, this.width - 16);
        pxL = (this.width - w) / 2;
        pxR = pxL + w;
        int ax = pxL + 12;
        canvasX = ax;
        canvasY = bodyTop + Math.max(0, (availH - canvasH) / 2);

        // Rechte Spalte
        bx = ax + canvasW + 14;
        bw = Math.max(150, pxR - 12 - bx);
        int y = bodyTop;

        if (slots.size() > 1) {
            int n = slots.size();
            int sw = (bw - (n - 1) * 4) / n;
            for (int i = 0; i < n; i++) {
                final int idx = i;
                final String label = slots.get(i).label();
                addCtl(bx + i * (sw + 4), y, sw, 18, () -> label, () -> cur == idx, () -> true, () -> {
                    if (cur != idx) {
                        useSlot(idx);
                        this.rebuildWidgets();
                    }
                });
            }
            y += 22;
        }

        int tw = (bw - 12) / 4;
        int i = 0;
        for (Tool t : Tool.values()) {
            addCtl(bx + i * (tw + 4), y, tw, 18, () -> t.label, () -> tool == t, () -> true, () -> tool = t);
            i++;
        }
        y += 22;

        addCtl(bx, y, tw, 18, () -> "Mirror X", () -> symX, () -> true, () -> symX = !symX);
        addCtl(bx + (tw + 4), y, tw, 18, () -> "Mirror Y", () -> symY, () -> true, () -> symY = !symY);
        addCtl(bx + 2 * (tw + 4), y, tw, 18, () -> "Grid", () -> grid, () -> true, () -> grid = !grid);
        addCtl(bx + 3 * (tw + 4), y, tw, 18, () -> "Undo", () -> false, () -> !undo.isEmpty(), this::undo);
        y += 22 + 4;

        // Farbfeld (Sättigung / Helligkeit) links, rechts daneben Farbe + Hex
        int below = 4 + 10 + 4 + 16 + 6;
        svH = Math.max(40, Math.min(70, bodyBot - y - below));
        svW = Math.max(70, Math.min(128, bw - 84));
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
        hueY = svY + svH + 4;
        hueH = 10;

        palX = bx;
        palY = hueY + hueH + 4;
        palW = (bw - (PALETTE.length - 1) * 2) / PALETTE.length;
        palH = 16;
        for (int k = 0; k < PALETTE.length; k++) {
            final int color = PALETTE[k];
            hit(palX + k * (palW + 2), palY, palW, palH, () -> setRgb(color, false));
        }

        // kleine Vorschau in Originalgröße (nur wenn Platz ist)
        prevSize = Math.min(40, bodyBot - (palY + palH + 6));
        prevX = bx;
        prevY = palY + palH + 6;

        // Fußzeile
        int fx = pxL + 12;
        addCtl(fx, footY, 50, 18, () -> "Clear", () -> false, () -> true, this::clearAll);
        addCtl(fx + 54, footY, 62, 18, () -> "Template", () -> showTemplate, () -> tp != null, () -> showTemplate = !showTemplate);
        addCtl(fx + 54 + 66, footY, 82, 18, () -> "From Vanilla", () -> false, () -> tp != null, this::copyTemplate);

        int rxr = pxR - 12;
        addCtl(rxr - 56, footY, 56, 18, () -> "Done", () -> false, () -> true, this::finish);
        addCtl(rxr - 56 - 4 - 66, footY, 66, 18, () -> "Cancel", () -> false, () -> true, this::onClose);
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

    // ---------- Aktionen ----------

    private void pushUndo() {
        undo.push(px.clone());
        while (undo.size() > 40) undo.removeLast();
    }

    private void undo() {
        if (undo.isEmpty()) return;
        System.arraycopy(undo.pop(), 0, px, 0, px.length);
    }

    private void clearAll() {
        pushUndo();
        Arrays.fill(px, 0);
    }

    /** Übernimmt die Vanilla-Textur als Startpunkt zum Weiterzeichnen. */
    private void copyTemplate() {
        if (tp == null) return;
        pushUndo();
        System.arraycopy(tp, 0, px, 0, px.length);
    }

    private void finish() {
        try {
            for (int i = 0; i < slots.size(); i++) {
                int[] d = data.get(i);
                boolean any = false;
                for (int v : d) {
                    if ((v >>> 24) != 0) {
                        any = true;
                        break;
                    }
                }
                if (any) DrawSlots.save(slots.get(i), d);
                else DrawSlots.delete(slots.get(i));
            }
        } catch (IOException e) {
            TextureMixerClient.LOGGER.warn("Could not save the drawing", e);
        }
        PreviewCache.clear();
        onApply.run();
        onClose();
    }

    /** Schließt ohne zu speichern (ESC / Abbrechen). */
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

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_Z && event.hasControlDown()
                && !(hex != null && hex.isFocused())) {
            undo();
            return true;
        }
        return super.keyPressed(event);
    }

    // ---------- Malen ----------

    private void setPx(int x, int y, int v) {
        if (x < 0 || y < 0 || x >= W || y >= H) return;
        px[y * W + x] = v;
    }

    /** Setzt einen Pixel, bei aktiver Spiegelung auch die gespiegelten. */
    private void paint(int x, int y, int v) {
        setPx(x, y, v);
        if (symX) setPx(W - 1 - x, y, v);
        if (symY) setPx(x, H - 1 - y, v);
        if (symX && symY) setPx(W - 1 - x, H - 1 - y, v);
    }

    private void line(int x0, int y0, int x1, int y1, int v) {
        int dx = Math.abs(x1 - x0), dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            paint(x0, y0, v);
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                x0 += sx;
            }
            if (e2 < dx) {
                err += dx;
                y0 += sy;
            }
        }
    }

    private void fill(int x, int y, int v) {
        int target = px[y * W + x];
        if (target == v) return;
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{x, y});
        px[y * W + x] = v;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] d : dirs) {
                int nx = c[0] + d[0], ny = c[1] + d[1];
                if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue;
                if (px[ny * W + nx] != target) continue;
                px[ny * W + nx] = v;
                q.add(new int[]{nx, ny});
            }
        }
    }

    /** Index der Zelle unter der Maus (y * W + x) oder -1. */
    private int cellAt(int mx, int my) {
        int rx0 = mx - canvasX, ry0 = my - canvasY;
        if (rx0 < 0 || ry0 < 0 || rx0 >= cs * W || ry0 >= cs * H) return -1;
        return (ry0 / cs) * W + (rx0 / cs);
    }

    private void handleMouse(int mx, int my) {
        if (this.minecraft == null) return;
        boolean left = ClickState.left(this.minecraft);
        boolean right = ClickState.right(this.minecraft);
        if (!mouseInit) {
            // Der Klick, der den Editor geöffnet hat, soll nicht malen
            mouseInit = true;
            wasLeft = left;
            wasRight = right;
            return;
        }
        boolean pressL = left && !wasLeft;
        boolean pressR = right && !wasRight;
        wasLeft = left;
        wasRight = right;

        if (drag == Drag.NONE && (pressL || pressR)) {
            int cell = cellAt(mx, my);
            if (cell >= 0) {
                unfocusHex();
                startStroke(cell % W, cell / W, pressR);
            } else if (pressL && inside(mx, my, svX, svY, svW, svH)) {
                unfocusHex();
                drag = Drag.SV;
            } else if (pressL && inside(mx, my, hueX, hueY, hueW, hueH)) {
                unfocusHex();
                drag = Drag.HUE;
            }
        }

        switch (drag) {
            case CANVAS, CANVAS_ERASE -> {
                boolean held = drag == Drag.CANVAS ? left : right;
                if (!held) {
                    drag = Drag.NONE;
                    lastCx = -1;
                } else {
                    int cell = cellAt(mx, my);
                    if (cell < 0) {
                        lastCx = -1;
                    } else {
                        int cx = cell % W, cy = cell / W;
                        int v = (drag == Drag.CANVAS_ERASE || tool == Tool.ERASER) ? 0 : ink();
                        if (lastCx < 0) paint(cx, cy, v);
                        else line(lastCx, lastCy, cx, cy, v);
                        lastCx = cx;
                        lastCy = cy;
                    }
                }
            }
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

    private void startStroke(int cx, int cy, boolean erase) {
        if (tool == Tool.FILL) {
            pushUndo();
            fill(cx, cy, erase ? 0 : ink());
            return;
        }
        if (tool == Tool.PICK && !erase) {
            int v = px[cy * W + cx];
            if ((v >>> 24) == 0 && showTemplate && tp != null) v = tp[cy * W + cx]; // auch Farben der Vorlage aufnehmen
            if ((v >>> 24) != 0) setRgb(v, false);
            return;
        }
        pushUndo();
        drag = erase ? Drag.CANVAS_ERASE : Drag.CANVAS;
        lastCx = -1; // der erste Pixel wird in handleMouse gesetzt
    }

    // ---------- Zeichnen ----------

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
        super.extractRenderState(ctx, mx, my, delta); // Hintergrund; die Klickflächen sind unsichtbar
        float open = easeOut((nowMs() - openStart) / 200f);
        gA = open;
        ctx.fill(0, 0, this.width, this.height, a(Theme.scrim(), gA));

        Fx.window(ctx, pxL, pyT, pxR - pxL, pyB - pyT, 10, gA);
        Fx.roundRect(ctx, pxL + 1, pyT + 1, pxR - pxL - 2, 27, 9, c(Theme.header()), true, false);
        Fx.rectF(ctx, pxL + 8, pyT + 28f, pxR - pxL - 16, 0.6f, c(Theme.border()));
        Fx.rectF(ctx, pxL + 8, pyT + 27.7f, Math.max(1, Math.round((pxR - pxL - 16) * open)), 1f, c(Theme.accent()));
        Fx.roundRect(ctx, pxL + 7, pyT + 8, 3, 12, 2, c(Theme.accent()));
        String head = ("DRAW  ·  " + title + "  ·  " + W + "x" + H).toUpperCase();
        int maxHead = (pxR - pxL) - 28;
        txt(ctx, fit(head, maxHead), pxL + 14, pyT + 10, c(Theme.text()));
        String hint = "Left: draw  ·  Right: erase  ·  Ctrl+Z: undo";
        int hw = textW(hint);
        if (pxL + 14 + textW(head) + 16 + hw < pxR - 12) txt(ctx, hint, pxR - 12 - hw, pyT + 10, c(Theme.muted()));

        drawCanvas(ctx, mx, my);
        drawPicker(ctx, mx, my, delta);
        drawPreview(ctx);

        for (Ctl ct : ctls) drawCtl(ctx, ct, mx, my);
    }

    private void drawCanvas(GuiGraphicsExtractor ctx, int mx, int my) {
        int sw = cs * W, sh = cs * H;
        panel(ctx, canvasX - 2, canvasY - 2, sw + 4, sh + 4, c(Theme.card()), c(Theme.border()));

        // Hintergrund: Schachbrett bei kleinen Flächen, sonst einfarbig (spart Zeichenaufrufe)
        if (W * H <= 2048) {
            for (int y = 0; y < H; y++) {
                for (int x = 0; x < W; x++) {
                    int col = ((x + y) & 1) == 0 ? 0xFF121212 : 0xFF1B1705;
                    ctx.fill(canvasX + x * cs, canvasY + y * cs, canvasX + (x + 1) * cs, canvasY + (y + 1) * cs, c(col));
                }
            }
        } else {
            ctx.fill(canvasX, canvasY, canvasX + sw, canvasY + sh, c(0xFF161208));
        }

        // Vorlage: die Vanilla-Textur verblasst als Orientierung (wird nicht gespeichert)
        if (showTemplate && tp != null) {
            for (int y = 0; y < H; y++) {
                for (int x = 0; x < W; x++) {
                    int t = tp[y * W + x];
                    if ((t >>> 24) == 0) continue;
                    ctx.fill(canvasX + x * cs, canvasY + y * cs, canvasX + (x + 1) * cs, canvasY + (y + 1) * cs,
                            c(a(0xFF000000 | t, 0.38f)));
                }
            }
        }

        if (grid && cs >= 6) {
            int gl = c(0x28FFFFFF);
            for (int i = 1; i < W; i++) ctx.fill(canvasX + i * cs, canvasY, canvasX + i * cs + 1, canvasY + sh, gl);
            for (int i = 1; i < H; i++) ctx.fill(canvasX, canvasY + i * cs, canvasX + sw, canvasY + i * cs + 1, gl);
        }

        // Spiegelachsen
        if (symX) {
            int ax = canvasX + (W * cs) / 2;
            ctx.fill(ax, canvasY, ax + 1, canvasY + sh, c(a(Theme.accent(), 0.5f)));
        }
        if (symY) {
            int ay = canvasY + (H * cs) / 2;
            ctx.fill(canvasX, ay, canvasX + sw, ay + 1, c(a(Theme.accent(), 0.5f)));
        }

        // Pixel
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int v = px[y * W + x];
                if ((v >>> 24) == 0) continue;
                ctx.fill(canvasX + x * cs, canvasY + y * cs, canvasX + (x + 1) * cs, canvasY + (y + 1) * cs, c(v));
            }
        }

        // Zelle unter der Maus
        int cell = cellAt(mx, my);
        if (cell >= 0) {
            int x = cell % W, y = cell / W;
            int gx = canvasX + x * cs, gy = canvasY + y * cs;
            if (tool == Tool.PEN || tool == Tool.FILL) {
                ctx.fill(gx, gy, gx + cs, gy + cs, c(a(ink(), 0.4f)));
            }
            border(ctx, gx, gy, cs, cs, c(0xCCFFFFFF));
        }
    }

    /** Kleine Vorschau: die Zeichnung in (möglichst) Originalgröße auf dunklem Hintergrund. */
    private void drawPreview(GuiGraphicsExtractor ctx) {
        if (prevSize < 16) return;
        txt(ctx, "Preview", prevX + prevSize + 8, prevY + 4, c(Theme.muted()));
        panel(ctx, prevX, prevY, prevSize, prevSize, c(0xFF2B2B2B), c(Theme.border()));
        int step = Math.max(1, (int) Math.ceil(Math.max(W, H) / (double) (prevSize - 2)));
        int pw = W / step, ph = H / step;
        int ox = prevX + (prevSize - pw) / 2, oy = prevY + (prevSize - ph) / 2;
        for (int y = 0; y < ph; y++) {
            for (int x = 0; x < pw; x++) {
                int v = px[(y * step) * W + (x * step)];
                if ((v >>> 24) == 0) continue;
                ctx.fill(ox + x, oy + y, ox + x + 1, oy + y + 1, c(v));
            }
        }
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
