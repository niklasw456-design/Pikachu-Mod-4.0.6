package de.texturemixer;

import net.fabricmc.loader.api.FabricLoader;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Texturepacks, die fest in der Mod stecken. Sie liegen in der Jar (bundled/) und werden beim ersten Start
 * in den Ordner "pikachu_packs" entpackt (nur wenn sie fehlen oder sich geändert haben). Der Scanner liest
 * diesen Ordner zusätzlich zu resourcepacks, die Packs sind also sofort im Menü.
 */
public final class BundledPacks {
    private BundledPacks() {
    }

    private static boolean done = false;

    public static Path dir() {
        return FabricLoader.getInstance().getGameDir().resolve("pikachu_packs");
    }

    /** Entpackt fehlende Packs. Mehrfach aufrufbar, die Arbeit passiert nur einmal pro Start. */
    public static synchronized void ensure() {
        if (done) return;
        done = true;
        try {
            Files.createDirectories(dir());
            List<String[]> list = readList();
            for (String[] e : list) {
                Path target = dir().resolve(e[1] + ".zip");
                int parts = Integer.parseInt(e[2]);
                long size = Long.parseLong(e[3]);
                try {
                    if (Files.exists(target) && Files.size(target) == size) continue;
                    Path tmp = dir().resolve(e[0] + ".part");
                    // große Packs liegen in mehreren Teilen (.1, .2, ...) und werden hier zusammengesetzt
                    try (java.io.OutputStream out = Files.newOutputStream(tmp)) {
                        for (int i = 1; i <= parts; i++) {
                            try (InputStream in = BundledPacks.class.getResourceAsStream("/bundled/" + e[0] + ".zip." + i)) {
                                if (in == null) throw new IOException("Teil " + i + " fehlt");
                                in.transferTo(out);
                            }
                        }
                    }
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException | RuntimeException ex) {
                    TextureMixerClient.LOGGER.warn("Eingebautes Pack {} konnte nicht entpackt werden", e[1], ex);
                }
            }
        } catch (IOException ex) {
            TextureMixerClient.LOGGER.warn("Ordner pikachu_packs konnte nicht angelegt werden", ex);
        }
    }

    /** Zeilen "id|Anzeigename|Teile|Größe" aus bundled/packs.txt. */
    private static List<String[]> readList() throws IOException {
        List<String[]> out = new ArrayList<>();
        try (InputStream in = BundledPacks.class.getResourceAsStream("/bundled/packs.txt")) {
            if (in == null) return out;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] f = line.split("\\|");
                if (f.length >= 4) out.add(new String[]{f[0].trim(), f[1].trim(), f[2].trim(), f[3].trim()});
            }
        }
        return out;
    }
}
