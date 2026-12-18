package de.texturemixer.gui;

import de.texturemixer.Category;
import de.texturemixer.MixerConfig;
import de.texturemixer.PackScanner;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * "Armor Customize": links der Spieler mit der gewählten Rüstung (mit dem Texturepack, das für diese Rüstung gewählt ist),
 * in der Mitte dieselbe Rüstung mit Armor Trim, rechts Muster und Material des Trims.
 */
public class ArmorCustomizeScreen extends Screen {
    private static final String[] PATTERNS = {
            "sentry", "dune", "coast", "wild", "ward", "eye", "vex", "tide", "snout",
            "rib", "spire", "wayfinder", "shaper", "silence", "raiser", "host", "flow", "bolt"};
    /** {Schlüssel (Palette), Name, Farbe}. */
    private static final Object[][] TRIM_MATERIALS = {
            {"quartz", "Quartz", 0xE3D4C4}, {"iron", "Iron", 0xCECACA}, {"netherite", "Netherite", 0x625859},
            {"redstone", "Redstone", 0x971607}, {"copper", "Copper", 0xB4684D}, {"gold", "Gold", 0xDEB12D},
            {"emerald", "Emerald", 0x11A036}, {"diamond", "Diamond", 0x6EECD2}, {"lapis", "Lapis", 0x416E97},
            {"amethyst", "Amethyst", 0x9A5CC6}, {"resin", "Resin", 0xFC7812}};
    private static final int SCALE = 3;

    private final Screen parent;
    private final Category armor;
    private final List<Category.Variant> bodies = new ArrayList<>();
    private List<PackScanner.PackInfo> packs = new ArrayList<>();
    private static final String[] PIECES = {"Helmet", "Chestplate", "Leggings", "Boots", "All"};
    private int mat = 0;
    /** Auswahl je Rüstungsteil (Helm, Brustplatte, Hose, Schuhe): Muster (-1 = kein Trim) und Trim-Material. */
    private final int[] pattern = {0, 0, 0, 0};
    private final int[] trimMat = {5, 5, 5, 5};
    private int piece = 4;          // 0..3 = ein Teil, 4 = alle zusammen
    private boolean wasLeft, mouseInit;
    /** Blickrichtung der Vorschau: steht still und dreht sich nur, solange man mit der Maus zieht. */
    private double yaw = Math.toRadians(35);
    private boolean rotating;
    private int lastDragX;

    private int pxL, pxR, pyT, pyB;
    private int tabY, boxY, boxH, leftX, midX, boxW, rightX, rightW;

    public ArmorCustomizeScreen(Screen parent, Category armor) {
        super(Component.literal("Armor Customize"));
        this.parent = parent;
        this.armor = armor;
        for (Category.Variant v : armor.variants()) {
            if (v.isBody()) bodies.add(v);
        }
        try {
            packs = PackScanner.scan();
        } catch (RuntimeException ignored) {
        }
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
        int w = Math.min(this.width - 16, 540);
        int h = Math.min(this.height - 16, 340);
        pxL = (this.width - w) / 2;
        pxR = pxL + w;
        pyT = (this.height - h) / 2;
        pyB = pyT + h;
        tabY = pyT + 34;
        boxY = pyT + 60;
        boxH = pyB - 16 - boxY;
        boxW = BodyView.W * SCALE + 8;
        leftX = pxL + 14;
        midX = leftX + boxW + 8;
        rightX = midX + boxW + 12;
        rightW = pxR - 14 - rightX;
    }

    private Category.Variant bodyVariant() {
        return bodies.get(Math.max(0, Math.min(mat, bodies.size() - 1)));
    }

    private PackScanner.PackInfo selectedPack(Category.Variant v) {
        String name = MixerConfig.get().selections.get(armor.fullId(v));
        if (name == null) return null;
        for (PackScanner.PackInfo p : packs) {
            if (p.name().equals(name)) return p;
        }
        return null;
    }

    private PreviewCache.Body baseBody() {
        Category.Variant v = bodyVariant();
        PackScanner.PackInfo p = selectedPack(v);
        PreviewCache.Body b = PreviewCache.peekBody(p, armor, v);
        return b != null ? b : PreviewCache.loadBody(p, armor, v);
    }

    private PreviewCache.Body trimmedBody(PreviewCache.Body base) {
        boolean any = false;
        for (int p : pattern) any |= p >= 0;
        if (!any) return base;
        String equip = bodyVariant().material();
        String armorMat = equip.equals("golden") ? "gold" : equip;
        // Helm (0), Brustplatte (1) und Schuhe (3) liegen auf der äußeren Textur, die Hose (2) auf der inneren
        int[] outerPieces = {0, 1, 3};
        String[] pat = new String[3];
        String[] mat = new String[3];
        boolean[] dark = new boolean[3];
        for (int i = 0; i < 3; i++) {
            int pc = outerPieces[i];
            pat[i] = pattern[pc] < 0 ? null : PATTERNS[pattern[pc]];
            mat[i] = (String) TRIM_MATERIALS[trimMat[pc]][0];
            dark[i] = armorMat.equals(mat[i]);
        }
        PreviewCache.Tex o = PreviewCache.trimOuter(pat, mat, dark);
        PreviewCache.Tex l = null;
        if (pattern[2] >= 0) {
            String lm = (String) TRIM_MATERIALS[trimMat[2]][0];
            l = PreviewCache.trim(PATTERNS[pattern[2]], lm, armorMat.equals(lm), true);
        }
        return base.withTrim(o, l);
    }

    private static String cap(String s) {
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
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

    // Anordnung der Auswahl rechts
    private int rTop() {
        return boxY + 22;
    }

    private int patX(int i, int colW) {
        return rightX + (i % 3) * (colW + 4);
    }

    private int patY(int i) {
        return rTop() + 24 + (i / 3) * 18;
    }

    private int patColW() {
        return (rightW - 8) / 3;
    }

    private int matsY() {
        return rTop() + 24 + 6 * 18 + 22;
    }

    private int pieceW() {
        return (rightW - 4 * 3) / 5;
    }

    /** Teile, die die aktuelle Auswahl betrifft. */
    private int[] targets() {
        return piece == 4 ? new int[] {0, 1, 2, 3} : new int[] {piece};
    }

    private int cur() {
        return piece == 4 ? 0 : piece;
    }

    private void click(int mx, int my) {
        // Rüstungsmaterial
        int x = leftX;
        for (int i = 0; i < bodies.size(); i++) {
            String label = bodies.get(i).group() == null ? "" : bodies.get(i).group();
            int w = tw(label) + 16;
            if (in(mx, my, x, tabY, w, 18)) {
                mat = i;
                return;
            }
            x += w + 4;
        }
        int cw = patColW();
        for (int i = 0; i < PIECES.length; i++) {
            if (in(mx, my, rightX + i * (pieceW() + 3), boxY - 2, pieceW(), 18)) {
                piece = i;
                return;
            }
        }
        if (in(mx, my, rightX, rTop() + 4, rightW, 16)) {
            // "No trim" liegt als Zeile über den Mustern
            for (int t : targets()) pattern[t] = -1;
            return;
        }
        for (int i = 0; i < PATTERNS.length; i++) {
            if (in(mx, my, patX(i, cw), patY(i), cw, 16)) {
                for (int t : targets()) pattern[t] = i;
                return;
            }
        }
        for (int i = 0; i < TRIM_MATERIALS.length; i++) {
            int sx = rightX + (i % 6) * ((rightW + 4) / 6);
            int sy = matsY() + (i / 6) * 22;
            if (in(mx, my, sx, sy, (rightW + 4) / 6 - 4, 18)) {
                for (int t : targets()) trimMat[t] = i;
                return;
            }
        }
        if (in(mx, my, pxR - 14 - 60, pyT + 6, 60, 18)) onClose();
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
            if (in(mx, my, leftX, boxY, boxW, boxH) || in(mx, my, midX, boxY, boxW, boxH)) {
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
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
    }

    private void box(GuiGraphicsExtractor ctx, int x, int y, int w, int h, PreviewCache.Body body, String label) {
        Fx.panel(ctx, x, y, w, h, Theme.preview(), Theme.border(), 5);
        ctx.fillGradient(x + 2, y + 2, x + w - 2, y + h - 2, Theme.previewTop(), Theme.previewBottom());
        txt(ctx, label, x + (w - tw(label)) / 2, y + 6, Theme.muted());
        if (body == null || body.isEmpty()) {
            String m = "No armor texture";
            txt(ctx, m, x + (w - tw(m)) / 2, y + h / 2, Theme.faint());
            return;
        }
        var pose = ctx.pose();
        pose.pushMatrix();
        pose.translate(x + (w - BodyView.W * SCALE) / 2f, y + 22);
        pose.scale(SCALE, SCALE);
        BodyView.draw(ctx, 0, 0, body, yaw, null);
        pose.popMatrix();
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
        txt(ctx, "ARMOR CUSTOMIZE", pxL + 14, pyT + 10, Theme.text());

        boolean backHov = in(mx, my, pxR - 14 - 60, pyT + 6, 60, 18);
        Fx.panel(ctx, pxR - 14 - 60, pyT + 6, 60, 18, backHov ? Theme.field() : Theme.button(),
                backHov ? Theme.hoverBorder() : Theme.border(), 4);
        txt(ctx, "Back", pxR - 14 - 60 + (60 - tw("Back")) / 2, pyT + 11, Theme.text());

        // Material oben
        int x = leftX;
        for (int i = 0; i < bodies.size(); i++) {
            String label = bodies.get(i).group() == null ? "" : bodies.get(i).group();
            int w = tw(label) + 16;
            boolean on = i == mat;
            boolean hov = in(mx, my, x, tabY, w, 18);
            if (on) Fx.glow(ctx, x, tabY, w, 18, 4, Theme.accent(), 0.5f);
            Fx.panel(ctx, x, tabY, w, 18, on ? Theme.accentFill() : (hov ? Theme.field() : Theme.button()),
                    on ? Theme.accent() : (hov ? Theme.hoverBorder() : Theme.border()), 4);
            txt(ctx, label, x + 8, tabY + 5, on ? Theme.accentText() : Theme.text());
            x += w + 4;
        }

        PreviewCache.Body base = baseBody();
        box(ctx, leftX, boxY, boxW, boxH, base, "Your armor");
        boolean anyTrim = false;
        for (int p : pattern) anyTrim |= p >= 0;
        box(ctx, midX, boxY, boxW, boxH, base == null ? null : trimmedBody(base), anyTrim ? "With trim" : "No trim");

        // Rüstungsteil wählen (jedes Teil bekommt sein eigenes Muster und Material)
        txt(ctx, "TRIM FOR", rightX, boxY - 12, Theme.muted());
        for (int i = 0; i < PIECES.length; i++) {
            int bx = rightX + i * (pieceW() + 3);
            boolean on = i == piece;
            boolean hov = in(mx, my, bx, boxY - 2, pieceW(), 18);
            Fx.panel(ctx, bx, boxY - 2, pieceW(), 18, on ? Theme.accentFill() : (hov ? Theme.field() : Theme.button()),
                    on ? Theme.accent() : (hov ? Theme.hoverBorder() : Theme.border()), 4);
            String pl = PIECES[i];
            String shown = tw(pl) > pieceW() - 6 ? pl.substring(0, Math.min(pl.length(), 5)) + "." : pl;
            txt(ctx, shown, bx + (pieceW() - tw(shown)) / 2, boxY + 3, on ? Theme.accentText() : Theme.text());
        }
        int sel = cur();
        // Muster
        int cw = patColW();
        boolean noneHov = in(mx, my, rightX, rTop() + 4, rightW, 16);
        boolean noneOn = pattern[sel] < 0;
        Fx.panel(ctx, rightX, rTop() + 4, rightW, 16, noneOn ? Theme.accentFill() : (noneHov ? Theme.field() : Theme.button()),
                noneOn ? Theme.accent() : (noneHov ? Theme.hoverBorder() : Theme.border()), 4);
        txt(ctx, "No trim", rightX + 8, rTop() + 8, noneOn ? Theme.accentText() : Theme.text());
        for (int i = 0; i < PATTERNS.length; i++) {
            int px = patX(i, cw);
            int py = patY(i);
            boolean on = i == pattern[sel];
            boolean hov = in(mx, my, px, py, cw, 16);
            Fx.panel(ctx, px, py, cw, 16, on ? Theme.accentFill() : (hov ? Theme.field() : Theme.button()),
                    on ? Theme.accent() : (hov ? Theme.hoverBorder() : Theme.border()), 4);
            txt(ctx, cap(PATTERNS[i]), px + 6, py + 4, on ? Theme.accentText() : Theme.text());
        }

        // Material
        txt(ctx, "TRIM MATERIAL: " + ((String) TRIM_MATERIALS[trimMat[sel]][1]).toUpperCase(Locale.ROOT), rightX, matsY() - 12, Theme.muted());
        int sw = (rightW + 4) / 6 - 4;
        for (int i = 0; i < TRIM_MATERIALS.length; i++) {
            int sx = rightX + (i % 6) * ((rightW + 4) / 6);
            int sy = matsY() + (i / 6) * 22;
            boolean on = i == trimMat[sel];
            boolean hov = in(mx, my, sx, sy, sw, 18);
            if (on) Fx.glow(ctx, sx, sy, sw, 18, 4, Theme.accent(), 0.6f);
            Fx.panel(ctx, sx, sy, sw, 18, 0xFF000000 | (Integer) TRIM_MATERIALS[i][2],
                    on ? Theme.accent() : (hov ? Theme.hoverBorder() : Theme.border()), 4);
            if (hov) txt(ctx, (String) TRIM_MATERIALS[i][1], rightX, matsY() + 46, Theme.text());
        }
        String hint = "Drag a preview to rotate";
        txt(ctx, hint, midX + boxW - tw(hint), pyB - 12, Theme.faint());
        PackScanner.PackInfo p = selectedPack(bodyVariant());
        txt(ctx, "Pack: " + (p == null ? "Default" : p.name()), leftX, pyB - 12, Theme.faint());
    }
}
