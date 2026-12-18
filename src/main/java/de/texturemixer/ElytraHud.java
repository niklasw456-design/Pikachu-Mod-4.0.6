package de.texturemixer;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Elytra-Symbol am Fadenkreuz, solange man eine Elytra trägt. */
public class ElytraHud {
    public static boolean enabled = false;
    public static boolean above = false;
    public static int size = 2; // 1 bis 6

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pikachu_elytra.txt");
    // exakt das vorgegebene Symbol, 13 x 10 Pixel
    private static final String[] SYMBOL = {
            "...XXXXXXX...",
            ".XX..XXX..XX.",
            "X....X.X....X",
            "X....X.X....X",
            "X....X.X....X",
            "X....X.X....X",
            ".X...X.X...X.",
            ".X...X.X...X.",
            "..X.X...X.X..",
            "..XX.....XX.."};

    public static void register() {
        try {
            if (Files.exists(FILE)) {
                String[] p = Files.readString(FILE).trim().split(" ");
                enabled = false; // Anzeige am Crosshair wurde entfernt
                above = Boolean.parseBoolean(p[1]);
                size = Math.max(1, Math.min(6, Integer.parseInt(p[2])));
            }
        } catch (IOException | RuntimeException e) {
            e.printStackTrace();
        }
        // Sitzt das Symbol unter dem Crosshair, rückt die Angriffsanzeige darunter:
        // Crosshair normal zeichnen, den Teil darunter (die Anzeige) nach unten verschoben.
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (ctx, delta) -> {
            if (!visible() || above) {
                original.extractRenderState(ctx, delta);
                return;
            }
            int width = ctx.guiWidth();
            int height = ctx.guiHeight();
            int split = height / 2 + 8; // ab hier beginnt die Angriffsanzeige
            int shift = (int) Math.ceil(SYMBOL.length * size * 0.5f);
            ctx.enableScissor(0, 0, width, split);
            original.extractRenderState(ctx, delta);
            ctx.disableScissor();
            ctx.pose().pushMatrix();
            ctx.pose().translate(0, shift);
            ctx.enableScissor(0, split, width, split + 24);
            original.extractRenderState(ctx, delta);
            ctx.disableScissor();
            ctx.pose().popMatrix();
        });
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath("texturemixer", "elytra_symbol"), (ctx, delta) -> {
                    Minecraft client = Minecraft.getInstance();
                    if (!visible()) return;
                    draw(ctx, ctx.guiWidth() / 2, ctx.guiHeight() / 2);
                });
    }

    private static boolean visible() {
        Minecraft client = Minecraft.getInstance();
        if (!enabled || client.player == null || !client.options.getCameraType().isFirstPerson()) return false;
        var chest = client.player.getItemBySlot(EquipmentSlot.CHEST);
        return BuiltInRegistries.ITEM.getKey(chest.getItem()).getPath().equals("elytra");
    }

    /** Zeichnet das Symbol über oder unter den Punkt (cx, cy); auch für die Vorschau. */
    public static void draw(GuiGraphicsExtractor ctx, int cx, int cy) {
        float scale = size * 0.5f; // Größe 2 = Originalgröße
        float width = SYMBOL[0].length() * scale;
        float height = SYMBOL.length * scale;
        ctx.pose().pushMatrix();
        ctx.pose().translate(cx - width / 2, above ? cy - 6 - height : cy + 7);
        ctx.pose().scale(scale, scale);
        for (int row = 0; row < SYMBOL.length; row++) {
            for (int col = 0; col < SYMBOL[row].length(); col++) {
                if (SYMBOL[row].charAt(col) == 'X') ctx.fill(col, row, col + 1, row + 1, 0xFFFFFFFF);
            }
        }
        ctx.pose().popMatrix();
    }

    public static void save() {
        try {
            Files.writeString(FILE, enabled + " " + above + " " + size);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
