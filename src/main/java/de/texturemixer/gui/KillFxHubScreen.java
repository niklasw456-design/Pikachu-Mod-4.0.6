package de.texturemixer.gui;

import de.texturemixer.killfx.KillFx;
import de.texturemixer.gui.PanelScreen.Row;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Reiter "Kill Effect": oben rechts zwei Felder (Pop Effect / Kill Effect), darunter rechteckige Felder.
 * Jedes Feld öffnet ein Fenster mit allen Einstellungen des Effekts.
 */
public class KillFxHubScreen extends Screen {
    private record Field(String name, String desc, BooleanSupplier on, Supplier<Screen> open) {}

    private final Screen parent;
    private int pxL, pxR, pyT, pyB, rx, rw;
    private int tab = 0; // 0 = Pop Effect (Standard), 1 = Kill Effect, 2 = Hit Effect
    private boolean wasLeft, mouseInit;
    private int scroll;
    private static final int FIELD_H = 40;

    public KillFxHubScreen(Screen parent) {
        super(Component.literal("Kill Effect"));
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
        int w = Math.min(this.width - 16, 380);
        int h = Math.min(this.height - 16, 400);
        pxL = (this.width - w) / 2;
        pxR = pxL + w;
        pyT = (this.height - h) / 2;
        pyB = pyT + h;
        rx = pxL + 14;
        rw = w - 28;
    }

    private List<Field> fields() {
        if (tab == 0) {
            return List.of(
                    new Field("Pop Ring", "Ring when a totem pops", () -> KillFx.ringEnabled, () -> popRing()),
                    new Field("Pop Chams", "Ghost that stays behind", () -> de.texturemixer.MixerConfig.get().popChamsOn,
                            () -> new PopChamsScreen(this)));
        }
        if (tab == 2) {
            return List.of(new Field("Hit Sparks", "Glowing sparks and a ring on every hit", () -> KillFx.hitEnabled, () -> hit()));
        }
        return List.of(
                new Field("Lightning", "Bolt and thunder when a player dies", () -> KillFx.boltEnabled, () -> lightning()),
                new Field("Death Hologram", "Hologram shakes, then bursts into cubes", () -> KillFx.holoEnabled, () -> hologram()),
                new Field("Portal", "A portal opens and pulls the player in", () -> KillFx.portalEnabled, () -> portal()),
                new Field("Tombstone", "A tombstone falls and squashes the player", () -> KillFx.tombEnabled, () -> tomb()),
                new Field("Kill Message", "Text on screen when a player dies", () -> KillFx.msgEnabled, () -> message()),
                new Field("Black Hole", "A black hole pulls the player in and collapses", () -> KillFx.holeEnabled, () -> hole()),
                new Field("Soul Rise", "The soul rises as a glowing ghost", () -> KillFx.soulEnabled, () -> soul()),
                new Field("Glitch", "The player glitches, splits and collapses", () -> KillFx.glitchEnabled, () -> glitch()),
                new Field("Freeze", "The player freezes, then shatters into ice", () -> KillFx.freezeEnabled, () -> freeze()));
    }

    // ---------- Fenster der einzelnen Effekte ----------

    private PanelScreen panel(String title, String testKey) {
        PanelScreen p = new PanelScreen(this, title).onSave(KillFx::save);
        p.test(() -> KillFx.test(testKey), KillFx.testSeconds(testKey));
        return p;
    }

    private Screen popRing() {
        PanelScreen p = panel("Pop Ring", "ring");
        p.add(Row.toggle("Enabled", () -> KillFx.ringEnabled, v -> KillFx.ringEnabled = v));
        p.add(Row.cycle("Style", KillFx.RING_STYLES, () -> KillFx.ringStyle, v -> KillFx.ringStyle = v));
        p.add(Row.color("Color", () -> KillFx.color, v -> KillFx.color = v));
        p.add(Row.slider("Size", 0.5, 8, 1, " blocks", () -> KillFx.size, v -> KillFx.size = (float) v));
        p.add(Row.slider("Duration", 0.4, 4, 1, " s", () -> KillFx.ringSeconds, v -> KillFx.ringSeconds = (float) v));
        p.add(Row.slider("Thickness", 0.3, 3, 1, "x", () -> KillFx.thickness, v -> KillFx.thickness = (float) v));
        return p;
    }

    private Screen lightning() {
        PanelScreen p = panel("Lightning", "bolt");
        p.add(Row.toggle("Enabled", () -> KillFx.boltEnabled, v -> KillFx.boltEnabled = v));
        p.add(Row.cycle("Look", new String[] {"Custom", "Vanilla"}, () -> KillFx.boltStyle, v -> KillFx.boltStyle = v));
        p.add(Row.color("Color", () -> KillFx.boltColor, v -> KillFx.boltColor = v));
        p.add(Row.toggle("Auto core color", () -> KillFx.boltCoreAuto, v -> KillFx.boltCoreAuto = v));
        p.add(Row.color("Core color", () -> KillFx.boltCoreColor, v -> KillFx.boltCoreColor = v));
        p.add(Row.header("Strike"));
        p.add(Row.slider("Duration", 0.5, 4, 1, " s", () -> KillFx.boltSeconds, v -> KillFx.boltSeconds = (float) v));
        p.add(Row.slider("Strikes", 1, 5, 0, "", () -> KillFx.boltCount, v -> KillFx.boltCount = (int) v));
        p.add(Row.slider("Ground reach", 1, 10, 1, " blocks", () -> KillFx.boltReach, v -> KillFx.boltReach = (float) v));
        p.add(Row.slider("Ground arms", 3, 14, 0, "", () -> KillFx.boltArms, v -> KillFx.boltArms = (int) v));
        p.add(Row.toggle("Sparks", () -> KillFx.boltSparks, v -> KillFx.boltSparks = v));
        p.add(Row.header("Sound"));
        p.add(Row.slider("Thunder volume", 0, 100, 0, "%", () -> KillFx.thunderVolume, v -> KillFx.thunderVolume = (int) v));
        return p;
    }

    private Screen hologram() {
        PanelScreen p = panel("Death Hologram", "holo");
        p.add(Row.toggle("Enabled", () -> KillFx.holoEnabled, v -> KillFx.holoEnabled = v));
        p.add(Row.color("Color", () -> KillFx.holoColor, v -> KillFx.holoColor = v));
        p.add(Row.header("Timing"));
        p.add(Row.slider("Stands still", 0.2, 4, 1, " s", () -> KillFx.holoStill, v -> KillFx.holoStill = (float) v));
        p.add(Row.slider("Shakes", 0.5, 5, 1, " s", () -> KillFx.holoShake, v -> KillFx.holoShake = (float) v));
        p.add(Row.slider("Cubes stay", 1, 8, 1, " s", () -> KillFx.holoLife, v -> KillFx.holoLife = (float) v));
        p.add(Row.header("Cubes"));
        p.add(Row.slider("Amount", 200, 4000, 0, "", () -> KillFx.holoCubes, v -> KillFx.holoCubes = (int) v));
        p.add(Row.slider("Size", 0.03, 0.2, 2, " blocks", () -> KillFx.holoCubeSize, v -> KillFx.holoCubeSize = (float) v));
        p.add(Row.slider("Range", 1, 8, 1, " blocks", () -> KillFx.holoRange, v -> KillFx.holoRange = (float) v));
        p.add(Row.header("Sound"));
        p.add(Row.slider("Volume", 0, 100, 0, "%", () -> KillFx.holoVolume, v -> KillFx.holoVolume = (int) v));
        return p;
    }

    private Screen portal() {
        PanelScreen p = panel("Portal", "portal");
        p.add(Row.toggle("Enabled", () -> KillFx.portalEnabled, v -> KillFx.portalEnabled = v));
        p.add(Row.color("Main color", () -> KillFx.portalColor, v -> KillFx.portalColor = v));
        p.add(Row.color("Second color", () -> KillFx.portalColor2, v -> KillFx.portalColor2 = v));
        p.add(Row.slider("Size", 0.6, 3, 1, " blocks", () -> KillFx.portalSize, v -> KillFx.portalSize = (float) v));
        p.add(Row.slider("Duration", 1.5, 8, 1, " s", () -> KillFx.portalSeconds, v -> KillFx.portalSeconds = (float) v));
        p.add(Row.slider("Spin speed", 0.3, 3, 1, "x", () -> KillFx.portalSpeed, v -> KillFx.portalSpeed = (float) v));
        p.add(Row.header("Sound"));
        p.add(Row.slider("Volume", 0, 100, 0, "%", () -> KillFx.portalVolume, v -> KillFx.portalVolume = (int) v));
        return p;
    }

    private Screen message() {
        PanelScreen p = panel("Kill Message", "msg");
        p.add(Row.toggle("Enabled", () -> KillFx.msgEnabled, v -> KillFx.msgEnabled = v));
        p.add(Row.cycle("Text", KillMessage.TEXTS, () -> KillFx.msgText, v -> KillFx.msgText = v));
        p.add(Row.color("Color", () -> KillFx.msgColor, v -> KillFx.msgColor = v));
        p.add(Row.header("Position and size"));
        p.add(Row.slider("Horizontal", 5, 95, 0, "%", () -> KillFx.msgX, v -> KillFx.msgX = (float) v));
        p.add(Row.slider("Vertical", 5, 95, 0, "%", () -> KillFx.msgY, v -> KillFx.msgY = (float) v));
        p.add(Row.slider("Size", 0.6, 3, 1, "x", () -> KillFx.msgSize, v -> KillFx.msgSize = (float) v));
        p.add(Row.slider("Shown for", 1, 6, 1, " s", () -> KillFx.msgSeconds, v -> KillFx.msgSeconds = (float) v));
        return p;
    }

    private Screen hit() {
        PanelScreen p = panel("Hit Sparks", "hit");
        p.add(Row.toggle("Enabled", () -> KillFx.hitEnabled, v -> KillFx.hitEnabled = v));
        p.add(Row.toggle("Only my own hits", () -> KillFx.hitOwnOnly, v -> KillFx.hitOwnOnly = v));
        p.add(Row.toggle("Rainbow", () -> KillFx.hitRainbow, v -> KillFx.hitRainbow = v));
        p.add(Row.color("Color", () -> KillFx.hitColor, v -> KillFx.hitColor = v));
        p.add(Row.header("Critical hits"));
        p.add(Row.toggle("Bigger sparks on crits", () -> KillFx.hitCrit, v -> KillFx.hitCrit = v));
        p.add(Row.color("Crit color", () -> KillFx.hitCritColor, v -> KillFx.hitCritColor = v));
        p.add(Row.header("Sparks"));
        p.add(Row.slider("Amount", 4, 80, 0, "", () -> KillFx.hitAmount, v -> KillFx.hitAmount = (int) v));
        p.add(Row.slider("Size", 0.3, 3, 1, "x", () -> KillFx.hitSize, v -> KillFx.hitSize = (float) v));
        p.add(Row.slider("Speed", 0.3, 3, 1, "x", () -> KillFx.hitSpeed, v -> KillFx.hitSpeed = (float) v));
        p.add(Row.slider("Lifetime", 0.3, 2.5, 1, " s", () -> KillFx.hitSeconds, v -> KillFx.hitSeconds = (float) v));
        p.add(Row.slider("Brightness", 0.3, 2, 1, "x", () -> KillFx.hitBright, v -> KillFx.hitBright = (float) v));
        p.add(Row.header("Ring"));
        p.add(Row.toggle("Energy ring and flash", () -> KillFx.hitRing, v -> KillFx.hitRing = v));
        return p;
    }

    private Screen hole() {
        PanelScreen p = panel("Black Hole", "hole");
        p.add(Row.toggle("Enabled", () -> KillFx.holeEnabled, v -> KillFx.holeEnabled = v));
        p.add(Row.color("Color", () -> KillFx.holeColor, v -> KillFx.holeColor = v));
        p.add(Row.slider("Size", 0.5, 3, 1, "x", () -> KillFx.holeSize, v -> KillFx.holeSize = (float) v));
        p.add(Row.slider("Duration", 2, 8, 1, " s", () -> KillFx.holeSeconds, v -> KillFx.holeSeconds = (float) v));
        p.add(Row.header("Sound"));
        p.add(Row.slider("Volume", 0, 100, 0, "%", () -> KillFx.holeVolume, v -> KillFx.holeVolume = (int) v));
        return p;
    }

    private Screen soul() {
        PanelScreen p = panel("Soul Rise", "soul");
        p.add(Row.toggle("Enabled", () -> KillFx.soulEnabled, v -> KillFx.soulEnabled = v));
        p.add(Row.color("Color", () -> KillFx.soulColor, v -> KillFx.soulColor = v));
        p.add(Row.slider("Size", 0.5, 3, 1, "x", () -> KillFx.soulSize, v -> KillFx.soulSize = (float) v));
        p.add(Row.slider("Duration", 2, 8, 1, " s", () -> KillFx.soulSeconds, v -> KillFx.soulSeconds = (float) v));
        p.add(Row.header("Sound"));
        p.add(Row.slider("Volume", 0, 100, 0, "%", () -> KillFx.soulVolume, v -> KillFx.soulVolume = (int) v));
        return p;
    }

    private Screen glitch() {
        PanelScreen p = panel("Glitch", "glitch");
        p.add(Row.toggle("Enabled", () -> KillFx.glitchEnabled, v -> KillFx.glitchEnabled = v));
        p.add(Row.color("Accent color", () -> KillFx.glitchColor, v -> KillFx.glitchColor = v));
        p.add(Row.slider("Size", 0.5, 3, 1, "x", () -> KillFx.glitchSize, v -> KillFx.glitchSize = (float) v));
        p.add(Row.slider("Duration", 1, 6, 1, " s", () -> KillFx.glitchSeconds, v -> KillFx.glitchSeconds = (float) v));
        p.add(Row.header("Sound"));
        p.add(Row.slider("Volume", 0, 100, 0, "%", () -> KillFx.glitchVolume, v -> KillFx.glitchVolume = (int) v));
        return p;
    }

    private Screen freeze() {
        PanelScreen p = panel("Freeze", "freeze");
        p.add(Row.toggle("Enabled", () -> KillFx.freezeEnabled, v -> KillFx.freezeEnabled = v));
        p.add(Row.color("Ice color", () -> KillFx.freezeColor, v -> KillFx.freezeColor = v));
        p.add(Row.slider("Size", 0.5, 3, 1, "x", () -> KillFx.freezeSize, v -> KillFx.freezeSize = (float) v));
        p.add(Row.slider("Duration", 2, 8, 1, " s", () -> KillFx.freezeSeconds, v -> KillFx.freezeSeconds = (float) v));
        p.add(Row.header("Sound"));
        p.add(Row.slider("Volume", 0, 100, 0, "%", () -> KillFx.freezeVolume, v -> KillFx.freezeVolume = (int) v));
        return p;
    }

    private Screen tomb() {
        PanelScreen p = panel("Tombstone", "tomb");
        p.add(Row.toggle("Enabled", () -> KillFx.tombEnabled, v -> KillFx.tombEnabled = v));
        p.add(Row.color("Stone color", () -> KillFx.tombColor, v -> KillFx.tombColor = v));
        p.add(Row.slider("Start height", 5, 40, 0, " blocks", () -> KillFx.tombHeight, v -> KillFx.tombHeight = (float) v));
        p.add(Row.slider("Fall time", 0.4, 2.5, 1, " s", () -> KillFx.tombFall, v -> KillFx.tombFall = (float) v));
        p.add(Row.slider("Stone size", 0.6, 2, 1, "x", () -> KillFx.tombSize, v -> KillFx.tombSize = (float) v));
        p.add(Row.slider("Lies flat for", 1, 8, 1, " s", () -> KillFx.tombStay, v -> KillFx.tombStay = (float) v));
        p.add(Row.header("Sound"));
        p.add(Row.slider("Volume", 0, 100, 0, "%", () -> KillFx.tombVolume, v -> KillFx.tombVolume = (int) v));
        return p;
    }

    // ---------- Maus und Zeichnen ----------

    private int tabW() {
        return 68;
    }

    private int tabX(int i) {
        return pxR - 10 - 3 * tabW() - 8 + i * (tabW() + 4);
    }

    private int fieldY(int i) {
        return pyT + 36 + i * (FIELD_H + 8) - scroll;
    }

    private int areaT() {
        return pyT + 32;
    }

    private int areaB() {
        return pyB - 36;
    }

    private int maxScroll() {
        int n = fields().size();
        return Math.max(0, 4 + n * (FIELD_H + 8) - (areaB() - areaT()));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) (verticalAmount * 24)));
        return true;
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

    private void click(int mx, int my) {
        for (int i = 0; i < 3; i++) {
            if (in(mx, my, tabX(i), pyT + 5, tabW(), 18)) {
                tab = i;
                scroll = 0;
                return;
            }
        }
        List<Field> fs = fields();
        for (int i = 0; i < fs.size(); i++) {
            if (my >= areaT() && my < areaB() && in(mx, my, rx, fieldY(i), rw, FIELD_H)) {
                this.minecraft.gui.setScreen(fs.get(i).open().get());
                return;
            }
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
    }

    @Override
    public void onClose() {
        KillFx.save();
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
        handleMouse(mx, my);
        if (this.minecraft == null || this.minecraft.gui.screen() != this) return;
        Theme.update();
        ctx.fill(0, 0, this.width, this.height, Theme.scrim());
        Fx.window(ctx, pxL, pyT, pxR - pxL, pyB - pyT, 10, 1f);
        Fx.roundRect(ctx, pxL + 1, pyT + 1, pxR - pxL - 2, 27, 9, Theme.header(), true, false);
        Fx.rectF(ctx, pxL + 8, pyT + 28f, pxR - pxL - 16, 0.6f, Theme.border());
        Fx.rectF(ctx, pxL + 8, pyT + 27.7f, 60, 1f, Theme.accent());
        txt(ctx, "KILL EFFECT", pxL + 14, pyT + 10, Theme.text());

        String[] names = {"Pop Effect", "Kill Effect", "Hit Effect"};
        for (int i = 0; i < 3; i++) {
            boolean on = tab == i;
            boolean hov = in(mx, my, tabX(i), pyT + 5, tabW(), 18);
            Fx.panel(ctx, tabX(i), pyT + 5, tabW(), 18, on ? Theme.accentFill() : (hov ? Theme.field() : Theme.button()),
                    on ? Theme.accent() : (hov ? Theme.hoverBorder() : Theme.border()), 9);
            txt(ctx, names[i], tabX(i) + (tabW() - tw(names[i])) / 2, pyT + 10, on ? Theme.accentText() : Theme.text());
        }

        scroll = Math.max(0, Math.min(maxScroll(), scroll));
        ctx.enableScissor(pxL + 2, areaT(), pxR - 2, areaB());
        List<Field> fs = fields();
        for (int i = 0; i < fs.size(); i++) {
            Field f = fs.get(i);
            int y = fieldY(i);
            boolean hov = my >= areaT() && my < areaB() && in(mx, my, rx, y, rw, FIELD_H);
            Fx.panel(ctx, rx, y, rw, FIELD_H, hov ? Theme.cardHover() : Theme.card(), hov ? Theme.hoverBorder() : Theme.border(), 7);
            txt(ctx, f.name(), rx + 12, y + 9, Theme.text());
            txt(ctx, f.desc(), rx + 12, y + 23, Theme.muted());
            boolean on = f.on().getAsBoolean();
            String chip = on ? "ON" : "OFF";
            int cw = tw(chip) + 12;
            Fx.panel(ctx, rx + rw - cw - 28, y + 11, cw, 18, on ? Theme.accentFill() : Theme.button(), on ? Theme.accent() : Theme.border(), 9);
            txt(ctx, chip, rx + rw - cw - 22, y + 16, on ? Theme.accentText() : Theme.muted());
            txt(ctx, ">", rx + rw - 16, y + 16, hov ? Theme.accent() : Theme.muted());
        }
        ctx.disableScissor();
        if (maxScroll() > 0) { // schmale Leiste rechts zeigt die Scroll-Position
            int th = areaB() - areaT() - 8;
            int bh = Math.max(16, th * th / (th + maxScroll()));
            int by = areaT() + 4 + (th - bh) * scroll / maxScroll();
            Fx.roundRect(ctx, pxR - 8, by, 3, bh, 1, Theme.accent());
        }

        boolean hb = in(mx, my, rx, pyB - 30, rw, 22);
        Fx.panel(ctx, rx, pyB - 30, rw, 22, hb ? Theme.field() : Theme.button(), hb ? Theme.hoverBorder() : Theme.border(), 5);
        txt(ctx, "Back", rx + (rw - tw("Back")) / 2, pyB - 23, Theme.text());
    }
}
