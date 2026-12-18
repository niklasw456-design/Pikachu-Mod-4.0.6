package de.texturemixer.gui;

import de.texturemixer.MixerConfig;
import de.texturemixer.TextureMixerClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Willkommensbildschirm: erscheint beim ersten Öffnen des Mod-Menüs und danach nur noch, wenn die Mod eine neue
 * Version hat. Nach drei Sekunden erscheint unten rechts der Knopf "Continue" und führt ins eigentliche Menü.
 */
public class WelcomeScreen extends Screen {
    /** Die wichtigsten Neuerungen der aktuellen Version (wird mit jeder Version angepasst). */
    private static final String[] NEWS = {
            "Smooth HUD: gliding hotbar and soft health, food and armor bars",
            "Menu lag fixed (iOS, Christmas, Galaxy, Sakura)",
            "Hit Effect: glowing sparks and an energy ring on every hit",
            "Four new kill effects and a kill message",
            "Reset button in the main menu"};

    private final Screen parent;
    private final boolean firstTime;
    private long opened;

    private WelcomeScreen(Screen parent, boolean firstTime) {
        super(Component.literal("Welcome"));
        this.parent = parent;
        this.firstTime = firstTime;
    }

    public static String version() {
        return FabricLoader.getInstance().getModContainer(TextureMixerClient.MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");
    }

    /** Das Fenster, das beim Öffnen des Mod-Menüs erscheinen soll: Willkommen (falls neu) oder gleich das Menü. */
    public static Screen entry(Screen parent) {
        MixerConfig c = MixerConfig.get();
        String v = version();
        if (v.isEmpty() || v.equals(c.welcomeSeenVersion)) return new WheelScreen(parent);
        return new WelcomeScreen(parent, c.welcomeSeenVersion == null || c.welcomeSeenVersion.isEmpty());
    }

    @Override
    protected void init() {
        if (opened == 0) opened = System.currentTimeMillis();
    }

    private float t() {
        return (System.currentTimeMillis() - opened) / 1000f;
    }

    private static float smooth(float a, float b, float x) {
        float k = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
        return k * k * (3 - 2 * k);
    }

    private static int fade(int rgb, float a) {
        return (Math.max(0, Math.min(255, Math.round(a * 255))) << 24) | (rgb & 0xFFFFFF);
    }

    private int btnW() {
        return this.font.width(MonoFont.text("Continue to the mod  >")) + 28;
    }

    private int btnX() {
        return this.width - 18 - btnW();
    }

    private int btnY() {
        return this.height - 18 - 26;
    }

    private boolean buttonReady() {
        return t() > 3.0f;
    }

    private void proceed() {
        MixerConfig c = MixerConfig.get();
        c.welcomeSeenVersion = version();
        c.save();
        this.minecraft.gui.setScreen(new WheelScreen(parent));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && buttonReady()
                && event.x() >= btnX() && event.x() < btnX() + btnW() && event.y() >= btnY() && event.y() < btnY() + 26) {
            proceed();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
        Theme.update();
        float t = t();
        int acc = Theme.rgb();
        float in = smooth(0f, 0.8f, t);
        // Hintergrund: dunkler Verlauf mit langsam wandernden Lichtflecken in der Akzentfarbe
        ctx.fillGradient(0, 0, this.width, this.height, fade(0x070A12, 0.93f * in), fade(0x0E1424, 0.93f * in));
        for (int i = 0; i < 4; i++) {
            float ph = t * (0.12f + 0.04f * i) + i * 1.7f;
            int gx = (int) (this.width * (0.5f + 0.34f * Math.sin(ph)));
            int gy = (int) (this.height * (0.5f + 0.28f * Math.cos(ph * 0.8f + i)));
            int gw = this.width / 3, gh = this.height / 3;
            Fx.glow(ctx, gx - gw / 2, gy - gh / 2, gw, gh, Math.min(gw, gh) / 2, 0xFF000000 | (i % 2 == 0 ? acc : Theme.mix(0xFF000000 | acc, 0xFF8060FF, 0.5f) & 0xFFFFFF), 0.16f * in);
        }
        Modes.draw(ctx, 0, 0, this.width, this.height, in);

        // Großes "Welcome": Buchstabe für Buchstabe, mit leichtem Aufsteigen und Leuchten
        String word = firstTime ? "Welcome" : "Welcome back";
        float scale = Math.max(2f, Math.min(5f, this.width / 170f));
        int total = this.font.width(MonoFont.text(word));
        float baseX = (this.width - total * scale) / 2f;
        float baseY = this.height * 0.30f;
        for (int i = 0; i < word.length(); i++) {
            float a = smooth(0.4f + i * 0.07f, 1.0f + i * 0.07f, t);
            if (a <= 0f) continue;
            String pre = word.substring(0, i), ch = word.substring(i, i + 1);
            float cx = baseX + this.font.width(MonoFont.text(pre)) * scale;
            float rise = (1f - a) * 14f + (float) Math.sin(t * 1.6f + i * 0.5f) * 1.2f * a;
            ctx.pose().pushMatrix();
            ctx.pose().translate(cx, baseY + rise);
            ctx.pose().scale(scale, scale);
            ctx.text(this.font, MonoFont.text(ch), 0, 0, fade(acc, 0.35f * a), false);
            ctx.text(this.font, MonoFont.text(ch), 0, -1, fade(0xFFFFFF, a), false);
            ctx.pose().popMatrix();
        }
        // Leuchtende Linie unter dem Wort, wächst von der Mitte
        float lg = smooth(1.2f, 2.0f, t);
        int lw = (int) (total * scale * lg);
        int ly = (int) (baseY + 9 * scale + 8);
        Fx.glow(ctx, (this.width - lw) / 2, ly - 2, lw, 5, 3, 0xFF000000 | acc, 0.55f * lg);
        Fx.rectF(ctx, (this.width - lw) / 2f, ly, lw, 1.4f, fade(acc, 0.95f * lg));

        // Version
        String ver = "Pikachu Mod  " + version();
        float va = smooth(1.5f, 2.2f, t);
        ctx.text(this.font, MonoFont.text(ver), (this.width - this.font.width(MonoFont.text(ver))) / 2, ly + 12, fade(0xFFFFFF, 0.75f * va), false);

        // Neuerungen (nur bei einem Update)
        if (!firstTime) {
            int y = ly + 34;
            String head = "WHAT'S NEW";
            float ha = smooth(2.0f, 2.6f, t);
            ctx.text(this.font, MonoFont.text(head), (this.width - this.font.width(MonoFont.text(head))) / 2, y, fade(acc, ha), false);
            for (int i = 0; i < NEWS.length; i++) {
                float a = smooth(2.2f + i * 0.25f, 2.9f + i * 0.25f, t);
                String line = NEWS[i];
                int lwid = this.font.width(MonoFont.text(line));
                ctx.text(this.font, MonoFont.text(line), (this.width - lwid) / 2 + (int) ((1f - a) * 10), y + 16 + i * 13, fade(0xFFFFFF, 0.85f * a), false);
            }
        }

        // Knopf unten rechts, erscheint nach drei Sekunden
        float ba = smooth(3.0f, 3.6f, t);
        if (ba > 0f) {
            int x = btnX(), y = btnY(), w = btnW();
            boolean hov = buttonReady() && mx >= x && mx < x + w && my >= y && my < y + 26;
            float pulse = 0.5f + 0.5f * (float) Math.sin(t * 3f);
            Fx.glow(ctx, x, y, w, 26, 10, 0xFF000000 | acc, (0.35f + 0.25f * pulse + (hov ? 0.25f : 0f)) * ba);
            Fx.panel(ctx, x, y, w, 26, fade(hov ? Theme.mix(0xFF000000 | acc, 0xFFFFFFFF, 0.2f) : 0xFF000000 | acc, ba), fade(0xFFFFFF, 0.5f * ba), 13);
            String label = "Continue to the mod  >";
            ctx.text(this.font, MonoFont.text(label), x + (w - this.font.width(MonoFont.text(label))) / 2, y + 9, fade(Theme.onAccent(), ba), false);
        }
    }
}
