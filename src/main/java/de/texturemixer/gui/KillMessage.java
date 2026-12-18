package de.texturemixer.gui;

import de.texturemixer.TextureMixerClient;
import de.texturemixer.killfx.KillFx;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Kill-Nachricht im HUD: eine leuchtende Kapsel mit Text, die weich einblendet, kurz bleibt und wieder ausblendet. */
public final class KillMessage {
    private KillMessage() {}

    public static final String[] TEXTS = {"ELIMINATED", "KILL", "DOWN", "GG", "GOODBYE"};

    private static long start = -1;

    public static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath(TextureMixerClient.MOD_ID, "kill_message"), KillMessage::render);
    }

    public static void trigger() {
        if (KillFx.msgEnabled) start = System.currentTimeMillis();
    }

    /** Für den Test-Knopf: zeigt die Nachricht auch dann, wenn sie sonst aus wäre. */
    public static void preview() {
        start = System.currentTimeMillis();
    }

    private static float smooth(float a, float b, float x) {
        float t = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    private static int fade(int rgb, float a) {
        return (Math.max(0, Math.min(255, Math.round(a * 255))) << 24) | (rgb & 0xFFFFFF);
    }

    private static void render(GuiGraphicsExtractor ctx, DeltaTracker tick) {
        if (start < 0) return;
        float life = Math.max(0.8f, KillFx.msgSeconds);
        float t = (System.currentTimeMillis() - start) / 1000f;
        if (t >= life) {
            start = -1;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.font == null) return;
        float in = smooth(0f, 0.22f, t), out = 1f - smooth(life - 0.5f, life, t);
        float a = in * out;
        float pop = 1.25f - 0.25f * smooth(0f, 0.3f, t); // kommt etwas größer an und setzt sich
        String text = TEXTS[Math.max(0, Math.min(TEXTS.length - 1, KillFx.msgText))];
        int col = KillFx.msgColor & 0xFFFFFF;
        int tw = mc.font.width(MonoFont.text(text));
        int w = tw + 44, h = 24;
        float cx = ctx.guiWidth() * KillFx.msgX / 100f, cy = ctx.guiHeight() * KillFx.msgY / 100f;
        float sc = Math.max(0.5f, KillFx.msgSize) * pop;

        ctx.pose().pushMatrix();
        ctx.pose().translate(cx, cy);
        ctx.pose().scale(sc, sc);
        int x = -w / 2, y = -h / 2;
        Fx.glow(ctx, x, y, w, h, 12, 0xFF000000 | col, 0.55f * a);
        Fx.panel(ctx, x, y, w, h, fade(0x0B0E16, 0.82f * a), fade(col, 0.95f * a), 12);
        // Lichtkante oben und eine wandernde Glanzstelle
        Fx.rectF(ctx, x + 12, y + 1.5f, w - 24, 0.8f, fade(0xFFFFFF, 0.35f * a));
        float sweep = ((t * 0.9f) % 1.4f) / 1.4f;
        int sx = x + 10 + (int) ((w - 30) * sweep);
        Fx.rectF(ctx, sx, y + 3, 6, h - 6, fade(col, 0.16f * a));
        // Punkte links und rechts
        Fx.roundRect(ctx, x + 12, -3, 6, 6, 3, fade(col, a));
        Fx.roundRect(ctx, x + w - 18, -3, 6, 6, 3, fade(col, a));
        ctx.text(mc.font, MonoFont.text(text), -tw / 2, -4, fade(0xFFFFFF, a), false);
        // Linie unter dem Text wächst von der Mitte aus
        float grow = smooth(0.05f, 0.45f, t);
        Fx.rectF(ctx, -(tw / 2f) * grow, h / 2f - 5f, tw * grow, 1.4f, fade(col, 0.9f * a));
        ctx.pose().popMatrix();
    }
}
