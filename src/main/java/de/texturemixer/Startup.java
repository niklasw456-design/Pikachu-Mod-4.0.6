package de.texturemixer;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Sicherer Start und Zeitmessung.
 * <p>
 * Beim Start legt die Mod eine Markierung an und löscht sie erst, wenn das Spiel einige Sekunden normal läuft.
 * Bleibt sie stehen (das Spiel hing oder stürzte beim Laden ab), schaltet sich die Mod bei diesem Stand selbst ab,
 * schreibt eine klare Meldung ins Log und lässt das Spiel starten. Mit einer neuen Mod-Version versucht sie es wieder.
 * Wer es sofort erneut versuchen will, löscht die Datei config/texturemixer-safemode.flag.
 */
public final class Startup {
    private Startup() {
    }

    private static boolean safe;
    private static boolean finished;
    private static int ticks;
    private static final List<String> TIMINGS = new ArrayList<>();
    private static long t0;

    private static Path dir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    private static Path marker() {
        return dir().resolve("texturemixer-starting.marker");
    }

    private static Path flag() {
        return dir().resolve("texturemixer-safemode.flag");
    }

    private static String version() {
        return FabricLoader.getInstance().getModContainer("texturemixer")
                .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }

    public static boolean safeMode() {
        return safe;
    }

    /** Ganz am Anfang aufrufen. */
    public static void begin() {
        t0 = System.nanoTime();
        String ver = version();
        try {
            if (Files.isRegularFile(flag())) {
                if (Files.readString(flag()).trim().equals(ver)) safe = true;
                else Files.deleteIfExists(flag()); // neue Version: noch einmal versuchen
            }
            if (!safe && Files.isRegularFile(marker())) {
                if (Files.readString(marker()).trim().equals(ver)) {
                    Files.writeString(flag(), ver);
                    safe = true;
                    TextureMixerClient.LOGGER.error("Pikachu Mod: the last start did not finish (the game hung or crashed while loading). "
                            + "The mod switches itself off for this version so the game can start. "
                            + "Install a newer version, or delete config/texturemixer-safemode.flag to try again.");
                }
                Files.deleteIfExists(marker());
            }
            if (!safe) Files.writeString(marker(), ver);
        } catch (IOException ignored) {
        }
    }

    /** Misst einen Startschritt (Log und texturemixer-timing.txt). */
    public static void time(String name, Runnable step) {
        long a = System.nanoTime();
        try {
            step.run();
        } finally {
            record(name, (System.nanoTime() - a) / 1_000_000L);
        }
    }

    public static synchronized void record(String name, long ms) {
        TIMINGS.add(String.format("%-28s %6d ms", name, ms));
    }

    /** Pro Spiel-Tick aufrufen: nach 10 Sekunden normalem Lauf gilt der Start als geglückt. */
    public static void tick() {
        if (finished || ++ticks < 200) return;
        done();
    }

    /** Auch beim normalen Beenden. */
    public static void done() {
        if (finished) return;
        finished = true;
        try {
            Files.deleteIfExists(marker());
            List<String> out;
            synchronized (Startup.class) {
                out = new ArrayList<>(TIMINGS);
            }
            out.add(0, "Pikachu Mod " + version() + (safe ? " (SAFE MODE, mod switched off)" : ""));
            out.add(String.format("%-28s %6d ms", "init (main thread)", (System.nanoTime() - t0) / 1_000_000L));
            Files.write(dir().resolve("texturemixer-timing.txt"), out);
        } catch (IOException ignored) {
        }
    }
}
