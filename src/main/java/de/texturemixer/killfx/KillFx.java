package de.texturemixer.killfx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class KillFx {
    // ---- Totem-Ring ----
    public static boolean ringEnabled = true;
    public static float ringSeconds = 1.2f; // Dauer der Animation
    public static float thickness = 1f;
    public static float size = 2.0f; // Durchmesser in Bloecken
    public static int color = 0xFF33CC;
    public static int ringStyle = 0; // 0 einfach, 1 doppelt, 2 gestrichelt, 3 Saeule
    public static final String[] RING_STYLES = {"Single", "Double", "Dashed", "Pillar"};

    // ---- Blitz ----
    public static boolean boltEnabled = true;
    public static int boltColor = 0x9FC4FF;
    public static float boltSeconds = 1.4f;
    public static int boltCount = 1; // Einschlaege pro Kill
    public static int thunderVolume = 100; // Lautstaerke des Donners in Prozent
    public static int boltStyle = 0; // 0 = eigener Blitz, 1 = Vanilla-Blitz
    public static float boltReach = 5f; // Radius der Bodenverzweigungen in Bloecken
    public static int boltArms = 8; // Hauptaeste am Boden
    public static boolean boltSparks = true;
    public static int boltCoreColor = 0xFFFFFF;
    public static boolean boltCoreAuto = true; // Kern = Randfarbe, stark aufgehellt
    public static boolean vanillaBolt() { return boltStyle == 1; }

    // ---- Death Hologram ----
    public static boolean holoEnabled = false;
    public static int holoColor = 0x7FE8FF;
    public static float holoStill = 1.0f;   // Sekunden still in der Luft
    public static float holoShake = 2.0f;   // Sekunden zittern
    public static int holoCubes = 1500;     // Anzahl Wuerfel
    public static float holoCubeSize = 0.07f; // Kantenlaenge in Bloecken
    public static float holoRange = 4f;     // wie weit die Wuerfel fliegen (Bloecke)
    public static float holoLife = 4f;      // Sekunden, bis die Wuerfel weg sind
    public static int holoVolume = 100;

    // ---- Portal ----
    public static boolean portalEnabled = false;
    public static int portalColor = 0x9B5CFF;
    public static int portalColor2 = 0x35E0FF;
    public static float portalSize = 1.4f;  // Radius in Bloecken
    public static float portalSeconds = 3.5f;
    public static float portalSpeed = 1f;
    public static int portalVolume = 100;

    // ---- Grabstein ----
    public static boolean tombEnabled = false;
    public static int tombColor = 0xC9D2E0;
    public static float tombHeight = 20f;   // Starthoehe ueber dem Spieler
    public static float tombFall = 1.0f;    // Fallzeit in Sekunden
    public static float tombSize = 1f;
    public static float tombStay = 3f;      // so lange liegt der Spieler platt da
    public static int tombVolume = 100;

    // ---- Kill-Nachricht (HUD) ----
    public static boolean msgEnabled = true;
    public static int msgText = 0;
    public static int msgColor = 0xFFC400;
    public static float msgX = 50f;      // Prozent der Bildschirmbreite
    public static float msgY = 26f;      // Prozent der Bildschirmhoehe
    public static float msgSize = 1f;
    public static float msgSeconds = 2.4f;

    // ---- Hit Effect ----
    public static boolean hitEnabled = true;
    public static int hitColor = 0xFFC400;
    public static boolean hitRainbow = false;
    public static int hitAmount = 24;
    public static float hitSize = 1f;
    public static float hitSpeed = 1f;
    public static float hitSeconds = 0.7f;
    public static float hitBright = 1f;
    public static boolean hitOwnOnly = true;
    public static boolean hitRing = true;
    public static boolean hitCrit = true;
    public static int hitCritColor = 0xFFF2A0;

    // ---- Black Hole ----
    public static boolean holeEnabled = false;
    public static int holeColor = 0xB05CFF;
    public static float holeSize = 1.2f;
    public static float holeSeconds = 4f;
    public static int holeVolume = 100;

    // ---- Soul Rise ----
    public static boolean soulEnabled = false;
    public static int soulColor = 0x9FE8FF;
    public static float soulSize = 1f;
    public static float soulSeconds = 4f;
    public static int soulVolume = 100;

    // ---- Glitch ----
    public static boolean glitchEnabled = false;
    public static int glitchColor = 0x7CFF6B;
    public static float glitchSize = 1f;
    public static float glitchSeconds = 2.6f;
    public static int glitchVolume = 100;

    // ---- Freeze ----
    public static boolean freezeEnabled = false;
    public static int freezeColor = 0x8FD8FF;
    public static float freezeSize = 1f;
    public static float freezeSeconds = 4.5f;
    public static int freezeVolume = 100;

    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("pikachu_killfx.txt");
    private static final List<Ring> RINGS = new ArrayList<>();

    private record Ring(Vec3 pos, long start) {}

    /** Totem gepoppt: nur noch der Ring. */
    public static void spawn(Vec3 pos) {
        if (!ringEnabled) return;
        RINGS.add(new Ring(pos, System.currentTimeMillis()));
    }

    /** Spieler gestorben: alle eingeschalteten Todes-Effekte starten. */
    public static void died(Vec3 pos, float yaw, float pitch) {
        strike(pos);
        Vec3 ground = groundBelow(pos);
        if (holoEnabled) Hologram.add(pos, yaw, pitch);
        if (portalEnabled) Portal.add(ground, yaw);
        if (tombEnabled) Tombstone.add(ground, yaw);
        de.texturemixer.gui.KillMessage.trigger();
        if (holeEnabled) Extra.add(Extra.HOLE, ground, yaw);
        if (soulEnabled) Extra.add(Extra.SOUL, ground, yaw);
        if (glitchEnabled) Extra.add(Extra.GLITCH, ground, yaw);
        if (freezeEnabled) Extra.add(Extra.FREEZE, ground, yaw);
    }

    /** Ort fuer Test-Effekte: etwa 4 Bloecke vor dem eigenen Spieler am Boden. */
    private static Vec3 testSpot() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        Vec3 look = mc.player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize();
        return groundBelow(mc.player.position().add(flat.scale(4.0)).add(0, 1.0, 0));
    }

    /** Knopf "Test" in den Effektfenstern. which: ring, bolt, holo, portal, tomb. */
    public static void test(String which) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 spot = testSpot();
        if (spot == null || mc.player == null) return;
        float yaw = mc.player.getYRot() + 180f;
        switch (which) {
            case "ring" -> RINGS.add(new Ring(spot, System.currentTimeMillis()));
            case "bolt" -> {
                boolean was = boltEnabled;
                boltEnabled = true;
                DeathEffects.add(spot);
                boltEnabled = was;
            }
            case "holo" -> Hologram.add(spot, yaw, 0f);
            case "portal" -> Portal.add(spot, yaw);
            case "tomb" -> Tombstone.add(spot, yaw);
            case "msg" -> de.texturemixer.gui.KillMessage.preview();
            case "hole" -> Extra.add(Extra.HOLE, spot, yaw);
            case "soul" -> Extra.add(Extra.SOUL, spot, yaw);
            case "glitch" -> Extra.add(Extra.GLITCH, spot, yaw);
            case "freeze" -> Extra.add(Extra.FREEZE, spot, yaw);
            case "hit" -> HitFx.add(spot.add(0, 1.2, 0));
            case "crit" -> HitFx.add(spot.add(0, 1.2, 0), true);
            default -> { }
        }
    }

    /** Dauer eines Test-Effekts in Sekunden (damit das Fenster so lange ausgeblendet bleibt). */
    public static float testSeconds(String which) {
        return switch (which) {
            case "ring" -> ringSeconds + 0.3f;
            case "bolt" -> Math.max(boltSeconds, 1f) + 0.5f * boltCount;
            case "holo" -> holoStill + holoShake + holoLife + 0.3f;
            case "portal" -> portalSeconds + 0.3f;
            case "tomb" -> tombFall + 0.5f + 0.35f + tombStay + 0.8f;
            case "msg" -> msgSeconds + 0.3f;
            case "hole" -> holeSeconds + 0.3f;
            case "soul" -> soulSeconds + 0.3f;
            case "glitch" -> glitchSeconds + 0.3f;
            case "freeze" -> freezeSeconds + 0.3f;
            case "hit", "crit" -> hitSeconds + 0.3f;
            default -> 2f;
        };
    }

    /** Spieler gestorben: Blitz schlaegt immer auf dem Boden unter dem Gegner ein, auch wenn er in der Luft stirbt. */
    public static void strike(Vec3 pos) {
        if (!boltEnabled) return;
        DeathEffects.add(groundBelow(pos));
    }

    /** Erster fester Block unter der Position (bis 160 Bloecke tief); sonst die Position selbst. */
    public static Vec3 groundBelow(Vec3 pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return pos;
        try {
            BlockPos.MutableBlockPos bp = new BlockPos.MutableBlockPos();
            int x = (int) Math.floor(pos.x), z = (int) Math.floor(pos.z);
            int top = (int) Math.floor(pos.y + 0.2);
            for (int i = 0; i < 160; i++) {
                bp.set(x, top - i, z);
                var shape = mc.level.getBlockState(bp).getCollisionShape(mc.level, bp);
                if (!shape.isEmpty()) {
                    double y = bp.getY() + shape.max(Direction.Axis.Y);
                    if (y <= pos.y + 0.5) return new Vec3(pos.x, y, pos.z);
                }
            }
        } catch (Throwable ignored) {
        }
        return pos;
    }

    /** Donner (normaler Minecraft-Sound) mit eigener Lautstaerke; direkt beim Spieler, damit der Regler gilt. */
    public static void playThunder() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null || thunderVolume <= 0) return;
        Vec3 at = client.player.position();
        float v = thunderVolume / 100f;
        client.level.playLocalSound(at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.MASTER,
                v, 0.8f + (float) Math.random() * 0.2f, false);
        client.level.playLocalSound(at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.MASTER,
                v * 0.6f, 0.9f + (float) Math.random() * 0.2f, false);
    }

    public static void save() {
        try { Files.writeString(CONFIG, configText()); }
        catch (IOException e) { e.printStackTrace(); }
    }

    public static String configText() {
        String t = "color=" + color + "\nsize=" + size + "\nringSeconds=" + ringSeconds + "\nthickness=" + thickness
                + "\nringStyle=" + ringStyle + "\nringEnabled=" + ringEnabled + "\nboltEnabled=" + boltEnabled + "\nboltColor=" + boltColor
                + "\nboltStyle=" + boltStyle + "\nboltReach=" + boltReach + "\nboltArms=" + boltArms
                + "\nboltSparks=" + boltSparks + "\nboltCoreColor=" + boltCoreColor + "\nboltCoreAuto=" + boltCoreAuto
                + "\nboltSeconds=" + boltSeconds + "\nboltCount=" + boltCount + "\nthunderVolume=" + thunderVolume
                + "\nholoEnabled=" + holoEnabled + "\nholoColor=" + holoColor + "\nholoStill=" + holoStill + "\nholoShake=" + holoShake
                + "\nholoCubes=" + holoCubes + "\nholoCubeSize=" + holoCubeSize + "\nholoRange=" + holoRange + "\nholoLife=" + holoLife
                + "\nholoVolume=" + holoVolume
                + "\nportalEnabled=" + portalEnabled + "\nportalColor=" + portalColor + "\nportalColor2=" + portalColor2
                + "\nportalSize=" + portalSize + "\nportalSeconds=" + portalSeconds + "\nportalSpeed=" + portalSpeed
                + "\nportalVolume=" + portalVolume
                + "\ntombEnabled=" + tombEnabled + "\ntombColor=" + tombColor + "\ntombHeight=" + tombHeight + "\ntombFall=" + tombFall
                + "\ntombSize=" + tombSize + "\ntombStay=" + tombStay + "\ntombVolume=" + tombVolume
                + "\nmsgEnabled=" + msgEnabled + "\nmsgText=" + msgText + "\nmsgColor=" + msgColor + "\nmsgX=" + msgX + "\nmsgY=" + msgY
                + "\nmsgSize=" + msgSize + "\nmsgSeconds=" + msgSeconds
                + "\nholeEnabled=" + holeEnabled + "\nholeColor=" + holeColor + "\nholeSize=" + holeSize + "\nholeSeconds=" + holeSeconds
                + "\nholeVolume=" + holeVolume
                + "\nsoulEnabled=" + soulEnabled + "\nsoulColor=" + soulColor + "\nsoulSize=" + soulSize + "\nsoulSeconds=" + soulSeconds
                + "\nsoulVolume=" + soulVolume
                + "\nglitchEnabled=" + glitchEnabled + "\nglitchColor=" + glitchColor + "\nglitchSize=" + glitchSize
                + "\nglitchSeconds=" + glitchSeconds + "\nglitchVolume=" + glitchVolume
                + "\nfreezeEnabled=" + freezeEnabled + "\nfreezeColor=" + freezeColor + "\nfreezeSize=" + freezeSize
                + "\nfreezeSeconds=" + freezeSeconds + "\nfreezeVolume=" + freezeVolume
                + "\nhitEnabled=" + hitEnabled + "\nhitColor=" + hitColor + "\nhitRainbow=" + hitRainbow + "\nhitAmount=" + hitAmount
                + "\nhitSize=" + hitSize + "\nhitSpeed=" + hitSpeed + "\nhitSeconds=" + hitSeconds + "\nhitBright=" + hitBright
                + "\nhitCrit=" + hitCrit + "\nhitCritColor=" + hitCritColor + "\nhitOwnOnly=" + hitOwnOnly + "\nhitRing=" + hitRing + "\n";
        return t;
    }

    /** Schreibt einen Einstellungstext (aus einem Profil) in die Datei und lädt ihn. */
    public static void applyConfigText(String txt) {
        if (txt == null || txt.isBlank()) return;
        try { Files.writeString(CONFIG, txt); }
        catch (IOException e) { e.printStackTrace(); }
        loadConfig();
    }

    /** Werkseinstellungen (Text), wird beim Start vor dem Laden der Datei festgehalten. */
    private static String defaultsText = "";

    /** Setzt alle Kill-Effekt-Einstellungen auf die Werkseinstellungen zurück. */
    public static void resetDefaults() {
        if (!defaultsText.isEmpty()) applyConfigText(defaultsText);
    }

    public static void register() {
        defaultsText = configText();
        loadConfig();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { RINGS.clear(); DeathEffects.clear(); PopChams.clear(); Hologram.clear(); Portal.clear(); Tombstone.clear(); Extra.clear(); HitFx.clear(); });
        LevelRenderEvents.COLLECT_SUBMITS.register(KillFx::render);
    }

    public static void loadConfig() {
        try {
            if (Files.exists(CONFIG)) {
                String txt = Files.readString(CONFIG).trim();
                if (txt.contains("=")) {
                    for (String line : txt.split("\\R")) {
                        int i = line.indexOf('=');
                        if (i < 0) continue;
                        String k = line.substring(0, i).trim(), v = line.substring(i + 1).trim();
                        try {
                            switch (k) {
                                case "color" -> color = Integer.parseInt(v);
                                case "size" -> size = Float.parseFloat(v);
                                case "ringSeconds" -> ringSeconds = Float.parseFloat(v);
                                case "thickness" -> thickness = Float.parseFloat(v);
                                case "ringStyle" -> ringStyle = Math.max(0, Math.min(3, Integer.parseInt(v)));
                                case "ringEnabled" -> ringEnabled = Boolean.parseBoolean(v);
                                case "boltEnabled" -> boltEnabled = Boolean.parseBoolean(v);
                                case "boltColor" -> boltColor = Integer.parseInt(v);
                                case "boltStyle" -> boltStyle = Integer.parseInt(v);
                                case "boltReach" -> boltReach = Float.parseFloat(v);
                                case "boltArms" -> boltArms = Integer.parseInt(v);
                                case "boltSparks" -> boltSparks = Boolean.parseBoolean(v);
                                case "boltCoreColor" -> boltCoreColor = Integer.parseInt(v);
                                case "boltCoreAuto" -> boltCoreAuto = Boolean.parseBoolean(v);
                                case "boltSeconds" -> boltSeconds = Float.parseFloat(v);
                                case "boltCount" -> boltCount = Integer.parseInt(v);
                                case "thunderVolume" -> thunderVolume = Integer.parseInt(v);
                                case "holoEnabled" -> holoEnabled = Boolean.parseBoolean(v);
                                case "holoColor" -> holoColor = Integer.parseInt(v);
                                case "holoStill" -> holoStill = Float.parseFloat(v);
                                case "holoShake" -> holoShake = Float.parseFloat(v);
                                case "holoCubes" -> holoCubes = Integer.parseInt(v);
                                case "holoCubeSize" -> holoCubeSize = Float.parseFloat(v);
                                case "holoRange" -> holoRange = Float.parseFloat(v);
                                case "holoLife" -> holoLife = Float.parseFloat(v);
                                case "holoVolume" -> holoVolume = Integer.parseInt(v);
                                case "portalEnabled" -> portalEnabled = Boolean.parseBoolean(v);
                                case "portalColor" -> portalColor = Integer.parseInt(v);
                                case "portalColor2" -> portalColor2 = Integer.parseInt(v);
                                case "portalSize" -> portalSize = Float.parseFloat(v);
                                case "portalSeconds" -> portalSeconds = Float.parseFloat(v);
                                case "portalSpeed" -> portalSpeed = Float.parseFloat(v);
                                case "portalVolume" -> portalVolume = Integer.parseInt(v);
                                case "tombEnabled" -> tombEnabled = Boolean.parseBoolean(v);
                                case "tombColor" -> tombColor = Integer.parseInt(v);
                                case "tombHeight" -> tombHeight = Float.parseFloat(v);
                                case "tombFall" -> tombFall = Float.parseFloat(v);
                                case "tombSize" -> tombSize = Float.parseFloat(v);
                                case "tombStay" -> tombStay = Float.parseFloat(v);
                                case "tombVolume" -> tombVolume = Integer.parseInt(v);
                                case "msgEnabled" -> msgEnabled = Boolean.parseBoolean(v);
                                case "msgText" -> msgText = Integer.parseInt(v);
                                case "msgColor" -> msgColor = Integer.parseInt(v);
                                case "msgX" -> msgX = Float.parseFloat(v);
                                case "msgY" -> msgY = Float.parseFloat(v);
                                case "msgSize" -> msgSize = Float.parseFloat(v);
                                case "msgSeconds" -> msgSeconds = Float.parseFloat(v);
                                case "holeEnabled" -> holeEnabled = Boolean.parseBoolean(v);
                                case "holeColor" -> holeColor = Integer.parseInt(v);
                                case "holeSize" -> holeSize = Float.parseFloat(v);
                                case "holeSeconds" -> holeSeconds = Float.parseFloat(v);
                                case "holeVolume" -> holeVolume = Integer.parseInt(v);
                                case "soulEnabled" -> soulEnabled = Boolean.parseBoolean(v);
                                case "soulColor" -> soulColor = Integer.parseInt(v);
                                case "soulSize" -> soulSize = Float.parseFloat(v);
                                case "soulSeconds" -> soulSeconds = Float.parseFloat(v);
                                case "soulVolume" -> soulVolume = Integer.parseInt(v);
                                case "glitchEnabled" -> glitchEnabled = Boolean.parseBoolean(v);
                                case "glitchColor" -> glitchColor = Integer.parseInt(v);
                                case "glitchSize" -> glitchSize = Float.parseFloat(v);
                                case "glitchSeconds" -> glitchSeconds = Float.parseFloat(v);
                                case "glitchVolume" -> glitchVolume = Integer.parseInt(v);
                                case "freezeEnabled" -> freezeEnabled = Boolean.parseBoolean(v);
                                case "freezeColor" -> freezeColor = Integer.parseInt(v);
                                case "freezeSize" -> freezeSize = Float.parseFloat(v);
                                case "freezeSeconds" -> freezeSeconds = Float.parseFloat(v);
                                case "freezeVolume" -> freezeVolume = Integer.parseInt(v);
                                case "hitEnabled" -> hitEnabled = Boolean.parseBoolean(v);
                                case "hitColor" -> hitColor = Integer.parseInt(v);
                                case "hitRainbow" -> hitRainbow = Boolean.parseBoolean(v);
                                case "hitAmount" -> hitAmount = Integer.parseInt(v);
                                case "hitSize" -> hitSize = Float.parseFloat(v);
                                case "hitSpeed" -> hitSpeed = Float.parseFloat(v);
                                case "hitSeconds" -> hitSeconds = Float.parseFloat(v);
                                case "hitBright" -> hitBright = Float.parseFloat(v);
                                case "hitOwnOnly" -> hitOwnOnly = Boolean.parseBoolean(v);
                                case "hitRing" -> hitRing = Boolean.parseBoolean(v);
                                case "hitCrit" -> hitCrit = Boolean.parseBoolean(v);
                                case "hitCritColor" -> hitCritColor = Integer.parseInt(v);
                                default -> { }
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    }
                } else {
                    // altes Format: Ringfarbe, Groesse und Blitzfarbe uebernehmen
                    String[] parts = txt.split(" ");
                    color = Integer.parseInt(parts[0]);
                    if (parts.length > 1) size = Float.parseFloat(parts[1]);
                    if (parts.length > 2) {
                        String[] list = parts[2].split(",");
                        if (list.length > 1) boltColor = Integer.parseInt(list[1]);
                    }
                    if (parts.length > 8) {
                        ringSeconds = Float.parseFloat(parts[6]);
                        thickness = Float.parseFloat(parts[7]);
                        ringEnabled = Boolean.parseBoolean(parts[8]);
                    }
                }
            }
        } catch (IOException | RuntimeException e) { e.printStackTrace(); }
    }

    private static void render(LevelRenderContext ctx) {
        long now = System.currentTimeMillis();
        RINGS.removeIf(r -> now - r.start() >= (long) (ringSeconds * 1000));
        DeathEffects.render(ctx);
        PopChams.render(ctx);
        Hologram.render(ctx);
        Portal.render(ctx);
        Tombstone.render(ctx);
        Extra.render(ctx);
        HitFx.render(ctx);
        if (RINGS.isEmpty()) return;

        Vec3 cam = ctx.levelState().cameraRenderState.pos;
        PoseStack poseStack = ctx.poseStack();

        for (Ring ring : RINGS) {
            float t = (now - ring.start()) / (ringSeconds * 1000);
            float radius = size / 2 * (1 - (1 - t) * (1 - t) * (1 - t)); // weiches Auslaufen
            float alpha = t < 0.5f ? 1f : (1 - t) * 2; // ab der Haelfte verblassen
            float x = (float) (ring.pos().x - cam.x);
            float y = (float) (ring.pos().y - cam.y) + 0.03f;
            float z = (float) (ring.pos().z - cam.z);

            final int style = ringStyle;
            final float tt = t;
            // lightning = additiv leuchtend
            ctx.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
                Matrix4f m = pose.pose();
                drawRing(buffer, m, x, y, z, radius, alpha, style == 2 ? (int) (tt * 24) : -1);
                if (style == 1) { // zweiter, kleinerer Ring mit kleiner Verzoegerung
                    float t2 = Math.max(0f, tt - 0.14f) / 0.86f;
                    float r2 = size / 2 * 0.62f * (1 - (1 - t2) * (1 - t2) * (1 - t2));
                    float a2 = t2 < 0.5f ? 1f : (1 - t2) * 2;
                    if (tt > 0.14f) drawRing(buffer, m, x, y, z, r2, a2 * 0.9f, -1);
                }
                if (style == 3) wall(buffer, m, x, y, z, radius, 2.2f * (1 - (1 - Math.min(1f, tt * 1.6f)) * (1 - Math.min(1f, tt * 1.6f))), alpha);
            });
        }
    }

    private static void drawRing(VertexConsumer buffer, Matrix4f m, float x, float y, float z, float radius, float alpha, int dash) {
        band(buffer, m, x, y, z, radius - 0.15f * thickness, radius - 0.03f * thickness, 0, alpha * 0.6f, dash);
        band(buffer, m, x, y, z, radius - 0.03f * thickness, radius + 0.03f * thickness, alpha, alpha, dash);
        band(buffer, m, x, y, z, radius + 0.03f * thickness, radius + 0.15f * thickness, alpha * 0.6f, 0, dash);
    }

    /** Senkrechte Lichtwand, unten hell und nach oben durchsichtig. */
    private static void wall(VertexConsumer b, Matrix4f m, float x, float y, float z, float radius, float height, float alpha) {
        if (height <= 0.01f) return;
        int seg = 48;
        for (int i = 0; i < seg; i++) {
            double a1 = Math.PI * 2 * i / seg, a2 = Math.PI * 2 * (i + 1) / seg;
            float x1 = x + (float) Math.cos(a1) * radius, z1 = z + (float) Math.sin(a1) * radius;
            float x2 = x + (float) Math.cos(a2) * radius, z2 = z + (float) Math.sin(a2) * radius;
            float[][] v = {{x1, y, z1, alpha * 0.55f}, {x2, y, z2, alpha * 0.55f}, {x2, y + height, z2, 0}, {x1, y + height, z1, 0}};
            for (int k = 0; k < 4; k++) wv(b, m, v[k]);
            for (int k = 3; k >= 0; k--) wv(b, m, v[k]);
        }
    }

    private static void wv(VertexConsumer b, Matrix4f m, float[] v) {
        b.addVertex(m, v[0], v[1], v[2])
         .setColor((color >> 16) & 255, (color >> 8) & 255, color & 255, (int) (Math.max(0, Math.min(1, v[3])) * 255));
    }

    private static void band(VertexConsumer b, Matrix4f m, float x, float y, float z,
                             float inner, float outer, float innerA, float outerA, int dash) {
        inner = Math.max(inner, 0);
        outer = Math.max(outer, 0);
        int segments = 64;
        for (int i = 0; i < segments; i++) {
            if (dash >= 0 && ((i + dash) / 2) % 2 == 0) continue; // gestrichelt, die Striche wandern
            double a1 = Math.PI * 2 * i / segments;
            double a2 = Math.PI * 2 * (i + 1) / segments;
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float c2 = (float) Math.cos(a2), s2 = (float) Math.sin(a2);
            float[][] v = {
                    {x + c1 * inner, z + s1 * inner, innerA},
                    {x + c1 * outer, z + s1 * outer, outerA},
                    {x + c2 * outer, z + s2 * outer, outerA},
                    {x + c2 * inner, z + s2 * inner, innerA}};
            // beide Seiten zeichnen, damit man den Ring von oben und unten sieht
            for (int k = 0; k < 4; k++) vertex(b, m, v[k], y);
            for (int k = 3; k >= 0; k--) vertex(b, m, v[k], y);
        }
    }

    private static void vertex(VertexConsumer b, Matrix4f m, float[] v, float y) {
        b.addVertex(m, v[0], y, v[1])
         .setColor((color >> 16) & 255, (color >> 8) & 255, color & 255, (int) (v[2] * 255));
    }
}
