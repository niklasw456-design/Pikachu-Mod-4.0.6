package de.texturemixer;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Zufalls-Mix sowie Export und Import des ganzen Setups (Einstellungen, Profile, Kill-Effekte) als eine Datei. */
public final class SetupTools {
    private SetupTools() {
    }

    /** Diese Dateien aus dem Config-Ordner gehören zum Setup. Zwischenspeicher und Skripte nicht. */
    private static final Set<String> SETUP_FILES = Set.of("texturemixer.json", "pikachu_killfx.txt");

    public static Path exportFile() {
        return FabricLoader.getInstance().getGameDir().resolve("texturemixer_setup.zip");
    }

    /** Schreibt das Setup nach &lt;Spielordner&gt;/texturemixer_setup.zip. */
    public static String export() {
        MixerConfig.get().save();
        MixerConfig.flush();
        Path cfg = FabricLoader.getInstance().getConfigDir();
        try (OutputStream out = Files.newOutputStream(exportFile());
             ZipOutputStream zip = new ZipOutputStream(out)) {
            int n = 0;
            for (String name : SETUP_FILES) {
                Path f = cfg.resolve(name);
                if (!Files.isRegularFile(f)) continue;
                zip.putNextEntry(new ZipEntry(name));
                Files.copy(f, zip);
                zip.closeEntry();
                n++;
            }
            return "Saved " + n + " files to texturemixer_setup.zip (game folder)";
        } catch (IOException e) {
            return "Export failed: " + e.getMessage();
        }
    }

    /** Liest &lt;Spielordner&gt;/texturemixer_setup.zip ein. Es werden nur die bekannten Setup-Dateien übernommen. */
    public static String importSetup() {
        Path zipFile = exportFile();
        if (!Files.isRegularFile(zipFile)) return "Put texturemixer_setup.zip into the game folder first";
        Path cfg = FabricLoader.getInstance().getConfigDir();
        int n = 0;
        try (InputStream in = Files.newInputStream(zipFile); ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                String name = e.getName();
                if (!SETUP_FILES.contains(name)) continue; // nur bekannte Dateien, keine Pfade
                Files.copy(zip, cfg.resolve(name), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                n++;
            }
        } catch (IOException e) {
            return "Import failed: " + e.getMessage();
        }
        if (n == 0) return "That file has no setup inside";
        MixerConfig.load();
        de.texturemixer.killfx.KillFx.loadConfig();
        PackApplier.pending = true;
        return "Imported " + n + " files. Textures reload when you close the menu.";
    }

    /** Wählt pro Reiter und Variante ein zufälliges Pack, das dafür etwas mitbringt. */
    public static String randomMix() {
        List<PackScanner.PackInfo> packs = PackScanner.scan();
        if (packs.isEmpty()) return "No texture packs found";
        MixerConfig cfg = MixerConfig.get();
        Random r = new Random();
        int changed = 0;
        for (Category c : Category.ALL) {
            if (c.id().equals("blocks")) continue;
            for (Category.Variant v : c.variants()) {
                String id = c.fullId(v);
                List<PackScanner.PackInfo> options = new ArrayList<>();
                for (PackScanner.PackInfo p : packs) {
                    if (p.categories().contains(id)) options.add(p);
                }
                if (options.isEmpty()) continue;
                cfg.selections.put(id, options.get(r.nextInt(options.size())).name());
                changed++;
            }
        }
        cfg.save();
        PackApplier.pending = true;
        return "Mixed " + changed + " categories. Textures reload when you close the menu.";
    }

    /** Sucht Dateien (für spätere Erweiterungen). */
    static List<Path> list(Path dir) throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return s.toList();
        }
    }
}
