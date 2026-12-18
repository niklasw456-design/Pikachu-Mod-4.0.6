package de.texturemixer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Selbst gezeichnete Texturen. Jede Zeichnung ist eine normale PNG-Datei in einem Ordner-Pack
 * ("My Drawings" in pikachu_packs). Der Scanner behandelt dieses Pack wie jedes andere, die Auswahl im
 * Reiter und das Ausgabe-Pack funktionieren also ohne Sonderfall.
 *
 * Ein "Slot" ist eine Textur, die man zeichnen kann (z. B. item/diamond_sword.png).
 */
public final class DrawSlots {
    private DrawSlots() {
    }

    /** Name des Packs in der Auswahl. */
    public static final String PACK_NAME = "My Drawings";
    /** Größte Leinwand (Pixel). Größere Texturen (z. B. das Inventar) lassen sich nicht sinnvoll zeichnen. */
    private static final int MAX_PIXELS = 8192;

    /** path = relativ zu assets/minecraft/textures/ (mit .png), w/h = Größe der Leinwand. */
    public record Slot(String label, String path, int w, int h) {}

    public static Path packDir() {
        return BundledPacks.dir().resolve(PACK_NAME);
    }

    private static Path file(String path) {
        return packDir().resolve("assets").resolve("minecraft").resolve("textures").resolve(path);
    }

    /** Welche Texturen kann man in dieser Variante zeichnen? Leer = kein Zeichnen-Button (z. B. Kill Effect, Custom Sky). */
    public static List<Slot> slots(Category c, Category.Variant v) {
        String id = c.id();
        if (id.equals("blocks") || id.equals("crosshair") || id.equals("kill_fx") || id.equals("custom_sky")
                || id.equals("hud_menu") || id.equals("inventory")) {
            return List.of();
        }
        if (v.isSound() || v.potion() != null || v.isNametag() || v.isSky() || v.isFire() || v.isShield()) return List.of();
        String r = v.render();
        if (r != null && (r.equals("hudmenu") || r.equals("killfx"))) return List.of();

        Set<String> paths = new LinkedHashSet<>();
        if (v.isArmorItems()) {
            for (String part : new String[]{"helmet", "chestplate", "leggings", "boots"}) {
                paths.add("item/" + v.material() + "_" + part + ".png");
            }
        } else if (v.isBody()) {
            paths.add("entity/equipment/humanoid/" + v.material() + ".png");
            paths.add("entity/equipment/humanoid_leggings/" + v.material() + ".png");
        } else if (v.isLayers()) {
            String[] parts = r.split(":", 4);
            if (parts.length == 4) {
                for (String p : parts[3].split(";")) {
                    if (p.endsWith(".png")) paths.add(p);
                }
            }
        } else if (v.hand() != null) {
            if (!v.hand().sources().isEmpty()) paths.add(v.hand().sources().get(0));
        } else {
            for (String p : v.previews()) {
                if (p.endsWith(".png")) paths.add(p);
            }
            // mehrere Vorschau-Kandidaten sind Alternativen für dieselbe Textur: nur die erste zeichnen
            if (paths.size() > 1) {
                String first = paths.iterator().next();
                paths.clear();
                paths.add(first);
            }
        }

        List<Slot> out = new ArrayList<>();
        for (String p : paths) {
            int w = 32, h = 32;
            if (!(p.startsWith("item/") || p.startsWith("block/"))) {
                BufferedImage t = vanilla(p);
                if (t != null) {
                    w = t.getWidth();
                    h = t.getHeight();
                }
            }
            if (w * h > MAX_PIXELS) continue;
            out.add(new Slot(label(p), p, w, h));
        }
        return out;
    }

    private static String label(String path) {
        if (path.contains("humanoid_leggings/")) return "Pants";
        if (path.contains("equipment/humanoid/")) return "Body";
        String n = path.substring(path.lastIndexOf('/') + 1).replace(".png", "");
        String last = n.substring(n.lastIndexOf('_') + 1);
        return switch (last) {
            case "helmet" -> "Helmet";
            case "chestplate" -> "Chestplate";
            case "leggings" -> "Pants";
            case "boots" -> "Boots";
            default -> last;
        };
    }

    /** Die Vanilla-Textur als Vorlage, null wenn sie nicht gelesen werden kann. */
    public static BufferedImage vanilla(String path) {
        try {
            byte[] b = PackScanner.vanillaBytes("assets/minecraft/textures/" + path);
            if (b == null) return null;
            return ImageIO.read(new ByteArrayInputStream(b));
        } catch (Exception e) {
            return null;
        }
    }

    /** Vorlage in der Größe der Leinwand (ARGB), null = keine Vorlage. */
    public static int[] vanillaPixels(Slot s) {
        BufferedImage t = vanilla(s.path());
        return t == null ? null : resample(t, s.w(), s.h());
    }

    /** Die bisherige Zeichnung (ARGB in Leinwandgröße), null = noch keine. */
    public static int[] load(Slot s) {
        try {
            Path f = file(s.path());
            if (!Files.isRegularFile(f)) return null;
            BufferedImage img = ImageIO.read(f.toFile());
            return img == null ? null : resample(img, s.w(), s.h());
        } catch (Exception e) {
            return null;
        }
    }

    private static int[] resample(BufferedImage img, int w, int h) {
        int[] out = new int[w * h];
        int iw = img.getWidth(), ih = img.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                out[y * w + x] = img.getRGB(Math.min(iw - 1, x * iw / w), Math.min(ih - 1, y * ih / h));
            }
        }
        return out;
    }

    public static void save(Slot s, int[] argb) throws IOException {
        BufferedImage img = new BufferedImage(s.w(), s.h(), BufferedImage.TYPE_INT_ARGB);
        img.setRGB(0, 0, s.w(), s.h(), argb, 0, s.w());
        Path f = file(s.path());
        Files.createDirectories(f.getParent());
        ImageIO.write(img, "png", f.toFile());
        touch();
    }

    public static void delete(Slot s) throws IOException {
        if (Files.deleteIfExists(file(s.path()))) touch();
    }

    /** Ändert die Zeit des Pack-Ordners, damit Vorschauen (Schlüssel enthält die Zeit) neu geladen werden. */
    private static void touch() {
        try {
            Files.createDirectories(packDir());
            packDir().toFile().setLastModified(System.currentTimeMillis());
        } catch (IOException ignored) {
        }
    }

    /** Gibt es für einen dieser Slots eine gespeicherte Zeichnung? */
    public static boolean hasAny(List<Slot> slots) {
        for (Slot s : slots) {
            if (Files.isRegularFile(file(s.path()))) return true;
        }
        return false;
    }
}
