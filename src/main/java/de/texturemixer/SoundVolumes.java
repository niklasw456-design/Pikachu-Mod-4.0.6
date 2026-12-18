package de.texturemixer;

import net.minecraft.resources.Identifier;

import java.util.Map;

/**
 * Lautstärke pro Minecraft-Sound. Der Faktor liegt in MixerConfig.soundVolumes (Sound-ID -> Faktor, 1.0 = normal,
 * 0.0 = stumm, bis 2.0 = doppelt so laut). Der Mixin AbstractSoundInstanceMixin rechnet ihn auf jeden Sound.
 */
public final class SoundVolumes {
    private SoundVolumes() {
    }

    /** Ist überhaupt eine Lautstärke verändert? (der Mixin steigt sonst sofort aus) */
    public static boolean any() {
        Map<String, Float> m = MixerConfig.get().soundVolumes;
        return m != null && !m.isEmpty();
    }

    /** Faktor eines Sounds oder null, wenn nichts geändert wurde. */
    public static Float factor(Identifier id) {
        Map<String, Float> m = MixerConfig.get().soundVolumes;
        if (m == null || m.isEmpty() || id == null) return null;
        return m.get(id.toString());
    }

    public static float get(String id) {
        Map<String, Float> m = MixerConfig.get().soundVolumes;
        Float f = m == null ? null : m.get(id);
        return f == null ? 1f : f;
    }

    /** Setzt den Faktor; 1.0 löscht den Eintrag. */
    public static void set(String id, float f) {
        MixerConfig c = MixerConfig.get();
        if (c.soundVolumes == null) c.soundVolumes = new java.util.LinkedHashMap<>();
        if (Math.abs(f - 1f) < 0.005f) c.soundVolumes.remove(id);
        else c.soundVolumes.put(id, Math.max(0f, Math.min(2f, f)));
    }
}
