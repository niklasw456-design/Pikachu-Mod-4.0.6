package de.texturemixer.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Allgemeines Einstellungsfenster mit Zeilen (Schalter, Regler, Auswahl, Farbe, Knopf), scrollbar.
 * Optional mit "Test"-Knopf: Das Fenster blendet sich dann für die angegebene Zeit aus, damit man den Effekt in der Welt sieht.
 */
public class PanelScreen extends Screen {

    /** Eine Zeile des Fensters. */
    public static final class Row {
        final int kind; // 0 Überschrift, 1 Schalter, 2 Regler, 3 Auswahl, 4 Farbe, 5 Knopf
        String label = "";
        BooleanSupplier getB;
        Consumer<Boolean> setB;
        DoubleSupplier getD;
        DoubleConsumer setD;
        double min, max;
        int decimals;
        String unit = "";
        String[] opts;
        IntSupplier getI;
        IntConsumer setI;
        Runnable run;

        private Row(int kind) {
            this.kind = kind;
        }

        public static Row header(String text) {
            Row r = new Row(0);
            r.label = text;
            return r;
        }

        public static Row toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
            Row r = new Row(1);
            r.label = label;
            r.getB = get;
            r.setB = set;
            return r;
        }

        public static Row slider(String label, double min, double max, int decimals, String unit, DoubleSupplier get, DoubleConsumer set) {
            Row r = new Row(2);
            r.label = label;
            r.min = min;
            r.max = max;
            r.decimals = decimals;
            r.unit = unit;
            r.getD = get;
            r.setD = set;
            return r;
        }

        public static Row cycle(String label, String[] opts, IntSupplier get, IntConsumer set) {
            Row r = new Row(3);
            r.label = label;
            r.opts = opts;
            r.getI = get;
            r.setI = set;
            return r;
        }

        public static Row color(String label, IntSupplier get, IntConsumer set) {
            Row r = new Row(4);
            r.label = label;
            r.getI = get;
            r.setI = set;
            return r;
        }

        public static Row action(String label, Runnable run) {
            Row r = new Row(5);
            r.label = label;
            r.run = run;
            return r;
        }

        int height() {
            return kind == 0 ? 20 : 26;
        }
    }

    private final Screen parent;
    private final String heading;
    private final List<Row> rows = new ArrayList<>();
    private Runnable onSave = () -> { };
    private Runnable test;
    private float testSeconds;
    private long peekUntil;

    private int pxL, pxR, pyT, pyB, rx, rw, ctlX, ctlW, areaT, areaB;
    private int scroll;
    private int dragRow = -1;
    private boolean wasLeft, mouseInit;

    public PanelScreen(Screen parent, String title) {
        super(Component.literal(title));
        this.parent = parent;
        this.heading = title;
    }

    public PanelScreen add(Row r) {
        rows.add(r);
        return this;
    }

    public PanelScreen onSave(Runnable r) {
        this.onSave = r;
        return this;
    }

    /** Test-Knopf: startet den Effekt und blendet das Fenster für "seconds" Sekunden aus. */
    public PanelScreen test(Runnable run, float seconds) {
        this.test = run;
        this.testSeconds = seconds;
        return this;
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
        int h = Math.min(this.height - 16, 330);
        pxL = (this.width - w) / 2;
        pxR = pxL + w;
        pyT = (this.height - h) / 2;
        pyB = pyT + h;
        rx = pxL + 14;
        rw = w - 28;
        ctlX = rx + rw * 45 / 100;
        ctlW = rx + rw - ctlX;
        areaT = pyT + 36;
        areaB = pyB - 38;
    }

    private int contentH() {
        int h = 0;
        for (Row r : rows) h += r.height();
        return h;
    }

    private int maxScroll() {
        return Math.max(0, contentH() - (areaB - areaT));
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

    private static String fmt(Row r, double v) {
        String num = r.decimals <= 0 ? Long.toString(Math.round(v)) : String.format(Locale.ROOT, "%." + r.decimals + "f", v);
        return num + r.unit;
    }

    private static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    private int rowY(int idx) {
        int y = areaT - scroll;
        for (int i = 0; i < idx; i++) y += rows.get(i).height();
        return y;
    }

    private void setSlider(Row r, int mx) {
        double v = (mx - ctlX) / (double) (ctlW - 52);
        v = Math.max(0, Math.min(1, v));
        double val = r.min + (r.max - r.min) * v;
        if (r.decimals <= 0) val = Math.round(val);
        else {
            double step = Math.pow(10, -Math.min(2, r.decimals));
            val = Math.round(val / step) * step;
        }
        r.setD.accept(val);
    }

    private int footerW() {
        return test != null ? (rw - 8) / 2 : rw;
    }

    private void click(int mx, int my) {
        if (in(mx, my, rx, pyB - 30, footerW(), 22)) {
            onClose();
            return;
        }
        if (test != null && in(mx, my, rx + footerW() + 8, pyB - 30, footerW(), 22)) {
            onSave.run();
            test.run();
            peekUntil = System.currentTimeMillis() + (long) (testSeconds * 1000);
            return;
        }
        if (my < areaT || my >= areaB) return;
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int y = rowY(i);
            if (my < y || my >= y + r.height()) continue;
            switch (r.kind) {
                case 1 -> {
                    if (in(mx, my, ctlX, y, ctlW, 22) || in(mx, my, rx, y, ctlX - rx, 22)) r.setB.accept(!r.getB.getAsBoolean());
                }
                case 2 -> {
                    if (mx >= ctlX - 4 && mx <= ctlX + ctlW - 40) {
                        dragRow = i;
                        setSlider(r, mx);
                    }
                }
                case 3 -> {
                    if (in(mx, my, ctlX, y + 1, ctlW, 20)) r.setI.accept((r.getI.getAsInt() + 1) % r.opts.length);
                }
                case 4 -> {
                    if (in(mx, my, ctlX, y + 1, ctlW, 20)) {
                        this.minecraft.gui.setScreen(new ColorPickScreen(this, r.label, r.getI.getAsInt() & 0xFFFFFF, rgb -> {
                            if (rgb >= 0) r.setI.accept(rgb & 0xFFFFFF);
                        }));
                    }
                }
                case 5 -> {
                    if (in(mx, my, ctlX, y + 1, ctlW, 20)) r.run.run();
                }
                default -> { }
            }
            return;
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
        boolean press = left && !wasLeft;
        wasLeft = left;
        if (System.currentTimeMillis() < peekUntil) { // Fenster ist ausgeblendet: Klick bringt es zurück
            if (press) peekUntil = 0;
            return;
        }
        if (press) click(mx, my);
        if (dragRow >= 0) {
            if (left && dragRow < rows.size()) setSlider(rows.get(dragRow), mx);
            else dragRow = -1;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(scrollY) * 20));
        return true;
    }

    @Override
    public void onClose() {
        onSave.run();
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public boolean isPauseScreen() {
        return false; // die Welt läuft im Hintergrund weiter, damit Test-Effekte sichtbar sind
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
        handleMouse(mx, my);
        Theme.update();
        if (System.currentTimeMillis() < peekUntil) {
            String hint = "Click anywhere to return";
            txt(ctx, hint, (this.width - tw(hint)) / 2, this.height - 22, Theme.muted());
            return;
        }
        scroll = Math.max(0, Math.min(maxScroll(), scroll));
        ctx.fill(0, 0, this.width, this.height, Theme.scrim());
        Fx.window(ctx, pxL, pyT, pxR - pxL, pyB - pyT, 10, 1f);
        Fx.roundRect(ctx, pxL + 1, pyT + 1, pxR - pxL - 2, 27, 9, Theme.header(), true, false);
        Fx.rectF(ctx, pxL + 8, pyT + 28f, pxR - pxL - 16, 0.6f, Theme.border());
        Fx.rectF(ctx, pxL + 8, pyT + 27.7f, 60, 1f, Theme.accent());
        txt(ctx, heading.toUpperCase(Locale.ROOT), pxL + 14, pyT + 10, Theme.text());

        ctx.enableScissor(pxL + 2, areaT, pxR - 2, areaB);
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int y = rowY(i);
            if (y + r.height() < areaT || y > areaB) continue;
            boolean hov = my >= areaT && my < areaB && in(mx, my, rx, y, rw, r.height());
            switch (r.kind) {
                case 0 -> txt(ctx, r.label.toUpperCase(Locale.ROOT), rx, y + 9, Theme.muted());
                case 1 -> {
                    txt(ctx, r.label, rx, y + 7, Theme.text());
                    boolean on = r.getB.getAsBoolean();
                    int sx = ctlX, sy = y + 4;
                    Fx.roundRect(ctx, sx, sy, 34, 16, 8, on ? Theme.accent() : Theme.border());
                    Fx.roundRect(ctx, on ? sx + 19 : sx + 3, sy + 3, 12, 10, 5, on ? Theme.onAccent() : Theme.muted());
                    txt(ctx, on ? "On" : "Off", sx + 42, y + 7, on ? Theme.accentText() : Theme.muted());
                }
                case 2 -> {
                    double v = r.getD.getAsDouble();
                    txt(ctx, r.label, rx, y + 7, Theme.text());
                    int trackW = ctlW - 52;
                    float f = (float) Math.max(0, Math.min(1, (v - r.min) / (r.max - r.min)));
                    Fx.roundRect(ctx, ctlX, y + 10, trackW, 4, 2, Theme.border());
                    int fillW = Math.round(trackW * f);
                    Fx.roundRect(ctx, ctlX, y + 10, Math.max(4, fillW), 4, 2, Theme.accent());
                    int kx = ctlX + fillW;
                    if (hov || dragRow == i) Fx.glow(ctx, kx - 5, y + 7, 10, 10, 5, Theme.accent(), 0.6f);
                    Fx.roundRect(ctx, kx - 5, y + 7, 10, 10, 5, Theme.accent());
                    txt(ctx, fmt(r, v), ctlX + trackW + 8, y + 7, Theme.text());
                }
                case 3 -> {
                    txt(ctx, r.label, rx, y + 7, Theme.text());
                    boolean h2 = in(mx, my, ctlX, y + 1, ctlW, 20);
                    Fx.panel(ctx, ctlX, y + 1, ctlW, 20, h2 ? Theme.field() : Theme.button(), h2 ? Theme.hoverBorder() : Theme.border(), 5);
                    String o = r.opts[Math.max(0, Math.min(r.opts.length - 1, r.getI.getAsInt()))];
                    txt(ctx, o, ctlX + (ctlW - tw(o)) / 2, y + 7, Theme.text());
                }
                case 4 -> {
                    txt(ctx, r.label, rx, y + 7, Theme.text());
                    boolean h2 = in(mx, my, ctlX, y + 1, ctlW, 20);
                    Fx.panel(ctx, ctlX, y + 1, ctlW, 20, h2 ? Theme.field() : Theme.button(), h2 ? Theme.hoverBorder() : Theme.border(), 5);
                    int c = r.getI.getAsInt() & 0xFFFFFF;
                    Fx.roundRect(ctx, ctlX + 5, y + 5, 12, 12, 4, 0xFF000000 | c);
                    txt(ctx, hex(c), ctlX + 23, y + 7, Theme.text());
                }
                case 5 -> {
                    boolean h2 = in(mx, my, ctlX, y + 1, ctlW, 20);
                    Fx.panel(ctx, ctlX, y + 1, ctlW, 20, h2 ? Theme.field() : Theme.button(), h2 ? Theme.hoverBorder() : Theme.border(), 5);
                    txt(ctx, r.label, ctlX + (ctlW - tw(r.label)) / 2, y + 7, Theme.text());
                }
                default -> { }
            }
        }
        ctx.disableScissor();

        // Scrollbalken, wenn der Inhalt länger ist als das Fenster
        if (maxScroll() > 0) {
            int trackH = areaB - areaT;
            int barH = Math.max(16, trackH * trackH / contentH());
            int barY = areaT + (int) ((trackH - barH) * (scroll / (float) maxScroll()));
            Fx.roundRect(ctx, pxR - 8, barY, 3, barH, 1, Theme.border());
        }

        int fw = footerW();
        boolean hb = in(mx, my, rx, pyB - 30, fw, 22);
        Fx.panel(ctx, rx, pyB - 30, fw, 22, hb ? Theme.field() : Theme.button(), hb ? Theme.hoverBorder() : Theme.border(), 5);
        txt(ctx, "Back", rx + (fw - tw("Back")) / 2, pyB - 23, Theme.text());
        if (test != null) {
            int tx = rx + fw + 8;
            boolean ht = in(mx, my, tx, pyB - 30, fw, 22);
            Fx.panel(ctx, tx, pyB - 30, fw, 22, ht ? Theme.accent() : Theme.accentFill(), Theme.accent(), 5);
            txt(ctx, "Test", tx + (fw - tw("Test")) / 2, pyB - 23, ht ? Theme.onAccent() : Theme.accentText());
        }
    }
}
