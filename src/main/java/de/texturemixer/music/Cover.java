package de.texturemixer.music;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

/** Album-Cover des laufenden Titels. Das Skript legt das Bild ab, hier wird es verkleinert und als Textur bereitgestellt. */
public final class Cover {
    private Cover() {
    }

    public static final int SIZE = 64;
    private static final Identifier ID = Identifier.fromNamespaceAndPath("texturemixer", "music_cover");
    private static volatile NativeImage pending;
    private static volatile boolean clearRequested;
    private static boolean registered;

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("texturemixer-cover.img");
    }

    /** Wird vom Lese-Thread aufgerufen, nachdem das Skript ein neues Bild geschrieben hat. */
    static void reload() {
        try {
            Path f = file();
            if (!Files.isRegularFile(f)) return;
            BufferedImage src = javax.imageio.ImageIO.read(f.toFile());
            if (src == null) {
                clear();
                return;
            }
            int side = Math.min(src.getWidth(), src.getHeight());
            int ox = (src.getWidth() - side) / 2, oy = (src.getHeight() - side) / 2;
            NativeImage img = new NativeImage(SIZE, SIZE, false);
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    int rgb = src.getRGB(ox + x * side / SIZE, oy + y * side / SIZE);
                    img.setPixel(x, y, 0xFF000000 | (rgb & 0xFFFFFF));
                }
            }
            NativeImage old = pending;
            pending = img;
            clearRequested = false;
            if (old != null) old.close();
        } catch (Throwable ignored) {
            clear();
        }
    }

    static void clear() {
        clearRequested = true;
    }

    /** Nur im Render-Thread aufrufen. Gibt die Textur zurück oder null, wenn es kein Cover gibt. */
    public static Identifier texture() {
        Minecraft mc = Minecraft.getInstance();
        NativeImage p = pending;
        if (p != null) {
            pending = null;
            if (registered) mc.getTextureManager().release(ID);
            mc.getTextureManager().register(ID, new DynamicTexture(() -> "Music cover", p));
            registered = true;
        } else if (clearRequested) {
            clearRequested = false;
            if (registered) mc.getTextureManager().release(ID);
            registered = false;
        }
        return registered ? ID : null;
    }
}
