package de.texturemixer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MixerConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static MixerConfig instance = new MixerConfig();

    /** Kategorie-ID -> Dateiname des gewählten Packs. Fehlt ein Eintrag, wird nichts überschrieben. */
    public Map<String, String> selections = new LinkedHashMap<>();

    /**
     * Profile: Name -> gespeicherte Auswahl. "selections" ist immer die Auswahl des aktiven Profils
     * (beim Speichern und Wechseln wird sie in "profiles" abgelegt).
     */
    public Map<String, Map<String, String>> profiles = new LinkedHashMap<>();
    public String activeProfile = "Profile 1";
    /** Profilname -> alle übrigen Einstellungen des Profils (JSON-Text: Mod-Einstellungen und Kill-Effekte). */
    public Map<String, String> profileSettings = new LinkedHashMap<>();
    /** Server-Adressen je Profil (mehrere mit Komma getrennt). Beim Beitritt lädt sich das passende Profil. */
    public Map<String, String> profileServers = new LinkedHashMap<>();
    /** Version, bei der der Willkommensbildschirm zuletzt gezeigt wurde. */
    public String welcomeSeenVersion = "";

    /** Sound-ID -> Lautstärkefaktor (0 = stumm, 1 = normal, 2 = doppelt). Nur Abweichungen werden gespeichert. */
    public Map<String, Float> soundVolumes = new LinkedHashMap<>();

    /** Farbe der Totem-Pop-Partikel als RGB, -1 = normal (grün/gelb). */
    public int totemParticleColor = -1;

    // Cosmetics: Pikachu auf der Schulter
    public de.texturemixer.cosmetic.PikachuCosmetic.Settings pika = new de.texturemixer.cosmetic.PikachuCosmetic.Settings();

    // Music (Lyrics-Modul)
    public boolean musicOn = false;
    /** "hotbar" = über der Hotbar, "top" = oben in der Mitte. */
    public String musicPos = "hotbar";
    /** Index in Media.SOURCES. */
    public int musicSource = 0;
    /** "default", "uniform" oder "mono". */
    public String musicFont = "default";
    /** Schriftgröße in Prozent. */
    public int musicSize = 100;
    public boolean musicBold = false;
    public boolean musicItalic = false;
    public boolean musicUnderline = false;
    public boolean musicStrike = false;
    public boolean musicShadow = true;
    public boolean musicGlow = true;
    public boolean musicCover = true;
    /** Lieblings-Packs (Namen): stehen in den Listen weiter vorn. */
    public List<String> favoritePacks = new ArrayList<>();
    public boolean musicProgress = true;
    public int musicCurrentColor = 0xFFD000;
    public int musicSungColor = 0xFFFFFF;
    /** Zeitverschiebung der Lyrics in Millisekunden (positiv = früher). */
    public int musicOffsetMs = 0;

    // Pop Chams (Geist beim Totem-Pop)
    public boolean popChamsOn = true;
    /** Deckkraft des Geists, 0.05 (fast unsichtbar) bis 1 (undurchsichtig). */
    public float popOpacity = 0.6f;
    /** Füllfarbe als RGB, -1 = keine. */
    public int popFill = 0x8FD3FF;
    /** Umrissfarbe als RGB, -1 = kein Umriss. */
    public int popOutline = 0xFFFFFF;
    /** Wie lange der Geist bleibt (Sekunden). */
    public float popDuration = 4f;
    /** Am Ende verblassen (Standard). */
    public boolean popFade = true;
    /** Soul Ride: T-Pose, dann nach oben fliegen und ab 5 Blöcken verblassen. */
    public boolean popSoulRide = false;

    /** Akzentfarbe der Menüs als RGB, -1 = Standard (Gelb). */
    public int accentColor = -1;
    /** Look der Menüs: 0 = Classic, 1 = iOS. */
    public int uiStyle = 0;
    /** Menü-Modus: 0 aus, 1 Fire, 2 Ice, 3 Christmas, 4 Galaxy. */
    public int uiMode = 0;

    /** Tastencode zum Öffnen des Menüs, -1 = nicht belegt (Standard). */
    public int openKey = -1;

    /** Dunkles Menü-Design (false = hell). Wird über den Schalter in der Kopfzeile umgestellt. */
    public boolean darkMode = false;

    /** Pikachu-Icon am Nametag von Spielern mit der Mod: "before" (vor dem Namen), "after" (hinter dem Namen) oder "off". */
    public String nameIcon = "after";

    /** Farbe des eigenen Nametags als RGB (0 bis 0xFFFFFF), -1 = Standard (nichts ändern). Andere Mod-Spieler sehen sie auch. */
    public int nameColor = -1;

    /** Zweite Farbe für "abwechselnd" und "verlauf" (RGB), -1 = noch keine gewählt (dann gilt Farbe 1). */
    public int nameColor2 = -1;

    /** Wie der Name gefärbt wird: "none" (eine Farbe), "alternate" (Buchstaben abwechselnd in 2 Farben) oder "gradient" (Verlauf von Farbe 1 zu Farbe 2). */
    public String nameMode = "none";

    /** Dein Ingame-Name (IGN). Nur genau dieser Teil des Nametags wird umgefärbt, Ränge/Prefixe des Servers bleiben unverändert. Leer = Name des Accounts. */
    public String nameIgn = "";

    /** Farbe des Enchantment-Glints als RGB, -1 = Farbe aus dem Pack (nichts ändern). */
    public int glintColor = -1;

    /** Fertiger Glint (Index in GlintGen.NAMES), -1 = Standard von Minecraft. */
    public int glintPreset = -1;
    /** Sichtbarkeit des Glints, 0.2 (dezent) bis 2.0 (sehr stark). */
    public float glintStrength = 1.0f;

    /** Das selbst gezeichnete Fadenkreuz (gilt für alle Profile, ausgewählt wird es pro Profil im Reiter Fadenkreuz). */
    public CustomCrosshair crosshair = new CustomCrosshair();

    public static MixerConfig get() {
        return instance;
    }

    /** Setzt die ganze Mod auf Werkseinstellungen zurück (Einstellungen, Auswahl, Profile, Kill-Effekte). */
    public static void resetAll() {
        String seen = instance.welcomeSeenVersion;
        instance = new MixerConfig();
        instance.welcomeSeenVersion = seen == null ? "" : seen;
        instance.normalize();
        instance.save();
        de.texturemixer.killfx.KillFx.resetDefaults();
        PackApplier.pending = true;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("texturemixer.json");
    }

    public static void load() {
        Path f = file();
        if (!Files.isRegularFile(f)) return;
        try {
            MixerConfig loaded = GSON.fromJson(Files.readString(f), MixerConfig.class);
            if (loaded != null) {
                if (loaded.selections == null) loaded.selections = new LinkedHashMap<>();
                loaded.migrate();
                loaded.normalize();
                instance = loaded;
            }
        } catch (Exception e) {
            TextureMixerClient.LOGGER.warn("Konnte Config nicht lesen, nutze Standardwerte", e);
        }
    }

    /**
     * Alte Configs: Die Rüstung hatte früher nur einen Eintrag (z. B. "diamond_armor"). Jetzt gibt es
     * "diamond_armor#item" und "diamond_armor#body" - der alte Eintrag gilt dann für beide.
     */
    private void migrate() {
        migrateLegacyIds();
        migrateTotem();
        migratePotions();
        for (Category c : Category.ALL) {
            if (!c.dual() || !selections.containsKey(c.id())) continue;
            String pack = selections.remove(c.id());
            for (Category.Variant v : c.variants()) {
                selections.putIfAbsent(c.fullId(v), pack);
            }
        }
    }

    /**
     * Netherite- und Diamant-Werkzeuge/-Rüstung hatten früher eigene Reiter ("diamond_sword", "netherite_armor#body").
     * Jetzt gibt es einen Reiter pro Werkzeug mit Materialleiste ("sword#diamond", "armor#netherite_body").
     */
    private void migrateLegacyIds() {
        for (String mat : new String[]{"netherite", "diamond"}) {
            for (String t : new String[]{"sword", "axe", "pickaxe", "shovel"}) {
                move(mat + "_" + t, t + "#" + mat);
            }
            move(mat + "_armor#item", "armor#" + mat + "_item");
            move(mat + "_armor#body", "armor#" + mat + "_body");
            String both = selections.remove(mat + "_armor");
            if (both != null) {
                selections.putIfAbsent("armor#" + mat + "_item", both);
                selections.putIfAbsent("armor#" + mat + "_body", both);
            }
        }
    }

    private void move(String from, String to) {
        move(selections, from, to);
    }

    private static void move(Map<String, String> map, String from, String to) {
        String v = map.remove(from);
        if (v != null) map.putIfAbsent(to, v);
    }

    /**
     * Totem und Totem-Sound sind jetzt ein Reiter mit Umschalter: "totem" wird zu "totem#texture",
     * "totem_sound" zu "totem#sound" (auch in den gespeicherten Profilen).
     */
    private void migrateTotem() {
        move("totem", "totem#texture");
        move("totem_sound", "totem#sound");
        if (profiles == null) return;
        for (Map<String, String> m : profiles.values()) {
            if (m == null) continue;
            move(m, "totem", "totem#texture");
            move(m, "totem_sound", "totem#sound");
        }
    }

    /**
     * Die vier Tränke sind jetzt ein Reiter "potions" (Trank oben wählen, Normal / Splash darunter):
     * "potion_strength#normal" wird zu "potions#strength_normal", "potion_strength" (noch älter) zu beiden.
     */
    private void migratePotions() {
        migratePotions(selections);
        if (profiles == null) return;
        for (Map<String, String> m : profiles.values()) {
            if (m != null) migratePotions(m);
        }
    }

    private static void migratePotions(Map<String, String> m) {
        for (String p : new String[]{"fire_resistance", "strength", "swiftness"}) {
            String old = "potion_" + p;
            move(m, old + "#normal", "potions#" + p + "_normal");
            move(m, old + "#splash", "potions#" + p + "_splash");
            String both = m.remove(old);
            if (both != null) {
                m.putIfAbsent("potions#" + p + "_normal", both);
                m.putIfAbsent("potions#" + p + "_splash", both);
            }
        }
    }

    // ---------- Profile ----------

    public static final int MAX_PROFILES = 10;
    public static final int MAX_NAME = 20;
    /** Minecraft-Namen sind höchstens 16 Zeichen lang. */
    public static final int MAX_IGN = 16;

    private void normalize() {
        if (profiles == null) profiles = new LinkedHashMap<>();
        if (profileSettings == null) profileSettings = new LinkedHashMap<>();
        if (profileServers == null) profileServers = new LinkedHashMap<>();
        if (welcomeSeenVersion == null) welcomeSeenVersion = "";
        if (selections == null) selections = new LinkedHashMap<>();
        if (crosshair == null) crosshair = new CustomCrosshair();
        crosshair.normalize();
        // Das Icon sitzt immer hinter dem Nametag und ist nicht umstellbar; eigene Nametag-Farben gibt es nicht mehr
        nameIcon = "after";
        nameColor = -1;
        nameColor2 = -1;
        nameMode = "none";
        nameIgn = "";
        if (activeProfile == null || activeProfile.isBlank()) activeProfile = "Profile 1";
        if (!profiles.containsKey(activeProfile)) profiles.put(activeProfile, new LinkedHashMap<>());
    }

    public List<String> profileNames() {
        normalize();
        return new ArrayList<>(profiles.keySet());
    }

    /** Anzahl geänderter Einträge eines Profils. */
    public int profileSize(String name) {
        normalize();
        if (name.equals(activeProfile)) return selections.size();
        Map<String, String> m = profiles.get(name);
        return m == null ? 0 : m.size();
    }

    private void snapshot() {
        profiles.put(activeProfile, new LinkedHashMap<>(selections));
    }

    /** Diese Felder gehören nicht zu den Profil-Einstellungen (Profile selbst, Auswahl, Dark Mode, Fadenkreuz, Favoriten). */
    private static final java.util.Set<String> PROFILE_SKIP = java.util.Set.of(
            "selections", "profiles", "activeProfile", "profileSettings", "profileServers", "welcomeSeenVersion", "crosshair", "darkMode",
            "favoritePacks", "openKey");

    /** Merkt sich alle Einstellungen (Mod-Einstellungen und Kill-Effekte) im aktiven Profil. */
    private void snapshotSettings() {
        try {
            com.google.gson.JsonObject o = GSON.toJsonTree(this).getAsJsonObject();
            for (String k : PROFILE_SKIP) o.remove(k);
            com.google.gson.JsonObject all = new com.google.gson.JsonObject();
            all.add("cfg", o);
            all.addProperty("killfx", de.texturemixer.killfx.KillFx.configText());
            profileSettings.put(activeProfile, all.toString());
        } catch (RuntimeException e) {
            TextureMixerClient.LOGGER.warn("Profil-Einstellungen konnten nicht gemerkt werden", e);
        }
    }

    /** Lädt die gemerkten Einstellungen eines Profils (gibt es keine, bleibt alles wie es ist). */
    private void applySettings(String name) {
        String json = profileSettings.get(name);
        if (json == null) return;
        try {
            com.google.gson.JsonObject all = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
            MixerConfig fresh = GSON.fromJson(all.getAsJsonObject("cfg"), MixerConfig.class);
            if (fresh != null) {
                for (java.lang.reflect.Field f : MixerConfig.class.getDeclaredFields()) {
                    int mod = f.getModifiers();
                    if (java.lang.reflect.Modifier.isStatic(mod) || java.lang.reflect.Modifier.isFinal(mod) || java.lang.reflect.Modifier.isTransient(mod)
                            || PROFILE_SKIP.contains(f.getName())) continue;
                    f.setAccessible(true);
                    f.set(this, f.get(fresh));
                }
            }
            if (all.has("killfx")) de.texturemixer.killfx.KillFx.applyConfigText(all.get("killfx").getAsString());
        } catch (Exception e) {
            TextureMixerClient.LOGGER.warn("Profil-Einstellungen konnten nicht geladen werden", e);
        }
    }

    /** Speichert den aktuellen Stand (Auswahl und alle Einstellungen) im aktiven Profil. */
    public void saveActiveProfile() {
        normalize();
        snapshot();
        snapshotSettings();
        save();
    }

    /** Gibt einen gültigen, noch freien Namen zurück (leer = "Profil N"). */
    public String uniqueName(String wanted) {
        normalize();
        String base = wanted == null ? "" : wanted.trim();
        if (base.length() > MAX_NAME) base = base.substring(0, MAX_NAME).trim();
        if (base.isEmpty()) base = "Profile";
        String name = base;
        int n = 2;
        while (profiles.containsKey(name)) {
            String suffix = " " + n++;
            String head = base.length() + suffix.length() > MAX_NAME
                    ? base.substring(0, MAX_NAME - suffix.length()) : base;
            name = head + suffix;
        }
        return name;
    }

    /** Server-Adressen eines Profils als Text (leer = keine). */
    public String serversOf(String profile) {
        normalize();
        String v = profileServers.get(profile);
        return v == null ? "" : v;
    }

    public void setServers(String profile, String text) {
        normalize();
        if (text == null || text.isBlank()) profileServers.remove(profile);
        else profileServers.put(profile, text.trim());
        save();
    }

    private static String hostOf(String address) {
        String a = address == null ? "" : address.trim().toLowerCase(java.util.Locale.ROOT);
        if (a.startsWith("[") ) return a; // IPv6 unverändert
        int i = a.lastIndexOf(':');
        if (i > 0 && a.indexOf(':') == i) {
            String port = a.substring(i + 1);
            if (port.equals("25565")) a = a.substring(0, i);
        }
        return a;
    }

    /** Name des Profils, das zu dieser Server-Adresse gehört, sonst null. */
    public String profileForServer(String address) {
        normalize();
        if (address == null || address.isBlank()) return null;
        String want = hostOf(address);
        for (Map.Entry<String, String> e : profileServers.entrySet()) {
            if (!profiles.containsKey(e.getKey())) continue;
            for (String part : e.getValue().split("[,;\\s]+")) {
                if (!part.isBlank() && hostOf(part).equals(want)) return e.getKey();
            }
        }
        return null;
    }

    public boolean canAddProfile() {
        normalize();
        return profiles.size() < MAX_PROFILES;
    }

    public void switchProfile(String name) {
        normalize();
        if (!profiles.containsKey(name) || name.equals(activeProfile)) return;
        snapshot();
        snapshotSettings();
        Map<String, String> next = new LinkedHashMap<>(profiles.get(name));
        selections.clear();
        selections.putAll(next);
        activeProfile = name;
        applySettings(name);
        save();
    }

    /** Legt ein Profil an und wechselt dorthin. copy = aktuelle Auswahl übernehmen, sonst leer. */
    public String createProfile(String wanted, boolean copy) {
        normalize();
        if (!canAddProfile()) return null;
        String name = uniqueName(wanted);
        snapshot();
        profiles.put(name, copy ? new LinkedHashMap<>(selections) : new LinkedHashMap<>());
        switchProfile(name);
        return name;
    }

    public void renameActive(String wanted) {
        normalize();
        String trimmed = wanted == null ? "" : wanted.trim();
        if (trimmed.isEmpty() || trimmed.equals(activeProfile)) return;
        snapshot();
        snapshotSettings();
        Map<String, String> settingsOut = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : profileSettings.entrySet()) {
            settingsOut.put(e.getKey().equals(activeProfile) ? uniqueName(trimmed) : e.getKey(), e.getValue());
        }
        Map<String, Map<String, String>> out = new LinkedHashMap<>();
        String name = uniqueName(trimmed);
        for (Map.Entry<String, Map<String, String>> e : profiles.entrySet()) {
            out.put(e.getKey().equals(activeProfile) ? name : e.getKey(), e.getValue());
        }
        Map<String, String> serversOut = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : profileServers.entrySet()) {
            serversOut.put(e.getKey().equals(activeProfile) ? name : e.getKey(), e.getValue());
        }
        profileServers = serversOut;
        profiles = out;
        profileSettings = settingsOut;
        activeProfile = name;
        save();
    }

    /** Löscht ein Profil (das letzte bleibt immer). Ist es das aktive, wird zum ersten anderen gewechselt. */
    public void deleteProfile(String name) {
        normalize();
        if (profiles.size() <= 1 || !profiles.containsKey(name)) return;
        if (name.equals(activeProfile)) {
            String other = null;
            for (String n : profiles.keySet()) {
                if (!n.equals(name)) {
                    other = n;
                    break;
                }
            }
            switchProfile(other);
        }
        profiles.remove(name);
        profileSettings.remove(name);
        profileServers.remove(name);
        save();
    }

    /** Setzt die Auswahl des aktiven Profils zurück (alles wieder Standard). */
    public void resetActive() {
        normalize();
        selections.clear();
        save();
    }

    // ---- Speichern: gesammelt und im Hintergrund, damit Regler und Klicks nie auf die Festplatte warten ----
    private static final java.util.concurrent.ScheduledExecutorService IO =
            java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "texturemixer-config");
                t.setDaemon(true);
                return t;
            });
    private static final java.util.concurrent.atomic.AtomicBoolean QUEUED = new java.util.concurrent.atomic.AtomicBoolean();
    private static final Object IO_LOCK = new Object();
    private static boolean hookAdded;

    public void save() {
        normalize();
        snapshot();
        synchronized (IO_LOCK) {
            if (!hookAdded) {
                hookAdded = true;
                Runtime.getRuntime().addShutdownHook(new Thread(MixerConfig::flush, "texturemixer-config-flush"));
            }
        }
        if (QUEUED.compareAndSet(false, true)) IO.schedule(MixerConfig::writeNow, 300, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    /** Schreibt sofort, falls noch etwas aussteht (beim Beenden des Spiels). */
    public static void flush() {
        if (QUEUED.get()) writeNow();
    }

    private static void writeNow() {
        QUEUED.set(false); // Änderungen während des Schreibens lösen ein neues Speichern aus
        synchronized (IO_LOCK) {
            for (int tries = 0; tries < 3; tries++) {
                try {
                    Files.createDirectories(file().getParent());
                    Files.writeString(file(), GSON.toJson(instance));
                    return;
                } catch (java.util.ConcurrentModificationException e) {
                    // das Spiel hat gleichzeitig etwas geändert: noch einmal versuchen
                } catch (IOException e) {
                    TextureMixerClient.LOGGER.warn("Konnte Config nicht speichern", e);
                    return;
                }
            }
        }
    }
}
