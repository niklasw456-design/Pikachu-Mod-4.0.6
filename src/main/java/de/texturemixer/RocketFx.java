package de.texturemixer;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class RocketFx {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pikachu_rocket.txt");
    public static boolean hideTrail = load();

    private static boolean load() {
        try {
            return Files.exists(FILE) && Boolean.parseBoolean(Files.readString(FILE).trim());
        } catch (IOException e) {
            return false;
        }
    }

    public static void toggle() {
        hideTrail = !hideTrail;
        try {
            Files.writeString(FILE, Boolean.toString(hideTrail));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
