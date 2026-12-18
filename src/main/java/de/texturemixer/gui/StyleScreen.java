package de.texturemixer.gui;

import de.texturemixer.MixerConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Reiter "Style": Farbe der Menüs (Akzent). Standard ist Gelb. Die Änderung gilt sofort in allen Menüs. */
public class StyleScreen extends Screen {
    /** {Name, RGB}. Gelb ist der Standard (wird als "keine eigene Farbe" gespeichert). */
    private static final Object[][] PRESETS = {
            {"Yellow", 0xFFC400}, {"Orange", 0xFF8A1F}, {"Red", 0xFF3B3B},
            {"Pink", 0xFF5FA8}, {"Purple", 0xA855F7}, {"Blue", 0x3B82F6},
            {"Cyan", 0x22D3EE}, {"Green", 0x34D399}, {"White", 0xF2F2F2}};
    private static final int COLS = 3;

    private final Screen parent;
    private int pxL, pxR, pyT, pyB, gx, gy, cw, leftW, rx2, rw2;
    private boolean wasLeft, mouseInit;
    private String toolMsg = "";

    public StyleScreen(Screen parent) {
        super(Component.literal("Style"));
        this.parent = parent;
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
        int w = Math.min(this.width - 16, 560);
        int h = Math.min(this.height - 16, 300);
        pxL = (this.width - w) / 2;
        pxR = pxL + w;
        pyT = (this.height - h) / 2;
        pyB = pyT + h;
        gx = pxL + 14;
        gy = pyT + 56;
        leftW = Math.min(300, (w - 28 - 14) * 11 / 20);
        cw = (leftW - (COLS - 1) * 6) / COLS;
        rx2 = gx + leftW + 14;
        rw2 = pxR - 14 - rx2;
    }

    private MixerConfig cfg() {
        return MixerConfig.get();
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

    private int customY() {
        return gy + 3 * 28 + 6;
    }

    private int toolsY() {
        return customY() + 62;
    }

    private int lookY() {
        return gy;
    }

    private int modeY() {
        return gy + 66;
    }

    private void clickRight(int mx, int my) {
        int half = (rw2 - 6) / 2;
        for (int i = 0; i < 2; i++) {
            if (in(mx, my, rx2 + i * (half + 6), lookY(), half, 22)) {
                cfg().uiStyle = i;
                cfg().save();
                return;
            }
        }
        for (int i = 0; i < Modes.NAMES.length; i++) {
            if (in(mx, my, rx2, modeY() + i * 26, rw2, 22)) {
                cfg().uiMode = i;
                cfg().save();
                return;
            }
        }
    }

    private void click(int mx, int my) {
        if (mx >= rx2 - 7) {
            clickRight(mx, my);
            return;
        }
        int tw3 = (leftW - 12) / 3;
        for (int i = 0; i < 3; i++) {
            if (in(mx, my, gx + i * (tw3 + 6), toolsY(), tw3, 20)) {
                toolMsg = switch (i) {
                    case 0 -> de.texturemixer.SetupTools.randomMix();
                    case 1 -> de.texturemixer.SetupTools.export();
                    default -> de.texturemixer.SetupTools.importSetup();
                };
                return;
            }
        }
        for (int i = 0; i < PRESETS.length; i++) {
            int x = gx + (i % COLS) * (cw + 6);
            int y = gy + (i / COLS) * 28;
            if (in(mx, my, x, y, cw, 22)) {
                cfg().accentColor = i == 0 ? -1 : (Integer) PRESETS[i][1];
                cfg().save();
                return;
            }
        }
        int half = (leftW - 6) / 2;
        if (in(mx, my, gx, customY(), half, 20)) {
            this.minecraft.gui.setScreen(new ColorPickScreen(this, "Menu Color", Theme.rgb(), rgb -> {
                cfg().accentColor = rgb & 0xFFFFFF;
                cfg().save();
            }));
        } else if (in(mx, my, gx + half + 6, customY(), half, 20)) {
            cfg().accentColor = -1;
            cfg().save();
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
        if (press) click(mx, my);
    }

    @Override
    public void onClose() {
        cfg().save();
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
        handleMouse(mx, my);
        Theme.update();
        ctx.fill(0, 0, this.width, this.height, Theme.scrim());
        Fx.window(ctx, pxL, pyT, pxR - pxL, pyB - pyT, 10, 1f);
        Fx.roundRect(ctx, pxL + 1, pyT + 1, pxR - pxL - 2, 27, 9, Theme.header(), true, false);
        Fx.rectF(ctx, pxL + 8, pyT + 28f, pxR - pxL - 16, 0.6f, Theme.border());
        Fx.rectF(ctx, pxL + 8, pyT + 27.7f, 60, 1f, Theme.accent());
        txt(ctx, "STYLE", pxL + 14, pyT + 10, Theme.text());
        txt(ctx, "Pick the menu color. The default is yellow.", gx, pyT + 36, Theme.muted());

        int current = Theme.rgb();
        for (int i = 0; i < PRESETS.length; i++) {
            int x = gx + (i % COLS) * (cw + 6);
            int y = gy + (i / COLS) * 28;
            int rgb = (Integer) PRESETS[i][1];
            boolean on = (rgb & 0xFFFFFF) == current;
            boolean hov = in(mx, my, x, y, cw, 22);
            if (on) Fx.glow(ctx, x, y, cw, 22, 5, 0xFF000000 | rgb, 0.7f);
            Fx.panel(ctx, x, y, cw, 22, hov ? Theme.field() : Theme.button(),
                    on ? (0xFF000000 | rgb) : (hov ? Theme.hoverBorder() : Theme.border()), 5);
            Fx.roundRect(ctx, x + 5, y + 5, 12, 12, 4, 0xFF000000 | rgb);
            txt(ctx, (String) PRESETS[i][0], x + 23, y + 7, on ? Theme.accentText() : Theme.text());
        }

        int half = (leftW - 6) / 2;
        boolean h1 = in(mx, my, gx, customY(), half, 20);
        boolean h2 = in(mx, my, gx + half + 6, customY(), half, 20);
        Fx.panel(ctx, gx, customY(), half, 20, h1 ? Theme.field() : Theme.button(), h1 ? Theme.hoverBorder() : Theme.border(), 4);
        txt(ctx, "Custom color...", gx + (half - tw("Custom color...")) / 2, customY() + 6, Theme.text());
        Fx.panel(ctx, gx + half + 6, customY(), half, 20, h2 ? Theme.field() : Theme.button(), h2 ? Theme.hoverBorder() : Theme.border(), 4);
        txt(ctx, "Reset to yellow", gx + half + 6 + (half - tw("Reset to yellow")) / 2, customY() + 6, Theme.text());

        // Vorschau
        int py = customY() + 30;
        Fx.panel(ctx, gx, py, 90, 20, Theme.accentFill(), Theme.accent(), 4);
        txt(ctx, "Selected", gx + 8, py + 6, Theme.accentText());
        Fx.panel(ctx, gx + 98, py, 90, 20, Theme.accent(), Theme.accent(), 4);
        txt(ctx, "Button", gx + 98 + 8, py + 6, Theme.onAccent());

        // Rechte Spalte: Look (Classic / iOS Style) und Menü-Modus (Fire, Ice, Christmas, Galaxy)
        Fx.rectF(ctx, rx2 - 7, pyT + 36f, 0.6f, pyB - pyT - 50f, Theme.border());
        txt(ctx, "LOOK", rx2, lookY() - 12, Theme.muted());
        int half2 = (rw2 - 6) / 2;
        String[] looks = {"Classic", "iOS Style"};
        for (int i = 0; i < 2; i++) {
            int x = rx2 + i * (half2 + 6);
            boolean on = cfg().uiStyle == i;
            boolean hv = in(mx, my, x, lookY(), half2, 22);
            Fx.panel(ctx, x, lookY(), half2, 22, on ? Theme.accentFill() : (hv ? Theme.field() : Theme.button()),
                    on ? Theme.accent() : (hv ? Theme.hoverBorder() : Theme.border()), 6);
            txt(ctx, looks[i], x + (half2 - tw(looks[i])) / 2, lookY() + 7, on ? Theme.accentText() : Theme.text());
        }
        txt(ctx, "MODE", rx2, modeY() - 12, Theme.muted());
        for (int i = 0; i < Modes.NAMES.length; i++) {
            int y = modeY() + i * 26;
            boolean on = Modes.mode() == i;
            boolean hv = in(mx, my, rx2, y, rw2, 22);
            if (on && i != 0) Fx.glow(ctx, rx2, y, rw2, 22, 6, Theme.accent(), 0.6f);
            Fx.panel(ctx, rx2, y, rw2, 22, on ? Theme.accentFill() : (hv ? Theme.field() : Theme.button()),
                    on ? Theme.accent() : (hv ? Theme.hoverBorder() : Theme.border()), 6);
            Fx.roundRect(ctx, rx2 + 7, y + 6, 10, 10, 5, 0xFF000000 | Modes.DOTS[i]);
            txt(ctx, Modes.NAMES[i] + (i == 0 ? "" : " Mode"), rx2 + 24, y + 7, on ? Theme.accentText() : Theme.text());
        }

        // Werkzeuge: Zufalls-Mix, Export, Import
        txt(ctx, "TOOLS", gx, toolsY() - 12, Theme.muted());
        String[] names = {"Random mix", "Export setup", "Import setup"};
        int tw3 = (leftW - 12) / 3;
        for (int i = 0; i < 3; i++) {
            int x = gx + i * (tw3 + 6);
            boolean hv = in(mx, my, x, toolsY(), tw3, 20);
            Fx.panel(ctx, x, toolsY(), tw3, 20, hv ? Theme.field() : Theme.button(), hv ? Theme.hoverBorder() : Theme.border(), 4);
            txt(ctx, names[i], x + (tw3 - tw(names[i])) / 2, toolsY() + 6, Theme.text());
        }
        String shown = toolMsg;
        int maxW = leftW;
        while (shown.length() > 8 && tw(shown) > maxW) shown = shown.substring(0, shown.length() - 2);
        txt(ctx, shown, gx, toolsY() + 26, Theme.muted());
    }
}
