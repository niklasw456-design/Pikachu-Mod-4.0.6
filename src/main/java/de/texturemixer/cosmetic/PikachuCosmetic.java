package de.texturemixer.cosmetic;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import de.texturemixer.MixerConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * Kosmetik: ein kleiner Pikachu sitzt auf deiner Schulter (nur für dich sichtbar, nur in der Außenansicht).
 * Das Modell stammt vom Funkenhasen von Luca (MIT-Lizenz) und wurde in Pikachu umbenannt; die Farben sind gleich geblieben.
 */
public final class PikachuCosmetic {
    private PikachuCosmetic() {
    }

    private static final Identifier SKIN = Identifier.fromNamespaceAndPath("texturemixer", "pikachu_shoulder");
    private static boolean textureReady;

    /** Einstellungen (liegen in der Mod-Config). */
    public static final class Settings {
        public boolean enabled = true;
        public boolean left = false;
        public boolean animations = true;
        public double height = .24;
        public double forward = 1.92;
        public double side = 5.25;
        public double size = .40;
        /** Platz: 0 = Schulter, 1 = Kopf. */
        public int place = 0;
        /** Bewegung: 0 = Idle, 1 = Winken, 2 = Schlafen, 3 = Tanzen. */
        public int anim = 0;
        /** Freut sich, wenn in der Nähe ein Spieler stirbt. */
        public boolean cheer = true;
        /** Läuft auf der Schulter mit, wenn der Spieler läuft. */
        public boolean walk = true;
        /** Erschrickt, wenn der Spieler getroffen wird. */
        public boolean scare = true;
        /** Wenn der Spieler still steht: 0 nichts, 1 Pikachu schläft ein, 2 tanzt, 3 erst schlafen, später tanzen. */
        public int idleMode = 3;
        /** Nach so vielen Sekunden ohne Bewegung beginnt das Einschlafen oder Tanzen. */
        public double idleSeconds = 10;
        /** 0 keine, 1 Weihnachtsmütze, 2 Sonnenbrille, 3 Krone, 4 Partyhut. */
        public int hat = 0;
        /** Farben der sechs Materialien (null = Originalfarben). */
        public int[] colors = null;

        public void reset() {
            setPlace(0);
            animations = true;
            left = false;
            enabled = true;
            anim = 0;
            cheer = true;
            walk = true;
            scare = true;
            idleMode = 3;
            idleSeconds = 10;
            hat = 0;
        }

        /** Wechselt den Platz und setzt dafür passende Standardwerte. */
        public void setPlace(int p) {
            place = p;
            size = .4;
            switch (p) {
                case 1 -> { height = 8.0; forward = 0; side = 0; }
                default -> { height = .24; forward = 1.92; side = 5.25; }
            }
        }

        public int color(int i) {
            return colors != null && i < colors.length ? colors[i] : DEFAULT_COLORS[i];
        }

        public void setColor(int i, int rgb) {
            if (colors == null || colors.length < 6) {
                colors = new int[6];
                for (int k = 0; k < 6; k++) colors[k] = DEFAULT_COLORS[k];
            }
            colors[i] = 0xFF000000 | rgb;
        }
    }

    public static final int[] DEFAULT_COLORS = {0xffffd52f, 0xffffeb9b, 0xff253047, 0xffe53935, 0xffffffff, 0xff86532d};
    /** Feste Farben für Hüte und Brille: Gold, Rot, Weiß, Dunkel. */
    private static final int[] HAT_COLORS = {0xffffc21a, 0xffd62828, 0xfff6f6f6, 0xff14161f};
    static final int TEX_H = 320;
    public static final String[] COLOR_NAMES = {"Body", "Belly", "Ears tips, eyes, nose", "Cheeks", "Eye glint", "Tail"};

    private static long cheerStart = -100000;
    private static long scareStart = -100000;
    private static long lastActive = System.currentTimeMillis();
    private static float walkLevel, walkPhase;
    private static int lastHurt;

    /** Jeden Tick: merkt sich Bewegung (Laufen, Stillstand) und Treffer des Spielers. */
    private static void tick(Minecraft mc) {
        var p = mc.player;
        if (p == null) return;
        double hs = p.getDeltaMovement().horizontalDistance();
        boolean active = hs > 0.02 || Math.abs(p.getDeltaMovement().y) > 0.1 || p.hurtTime > 0 || p.swinging || p.isShiftKeyDown();
        if (active) lastActive = System.currentTimeMillis();
        float target = hs > 0.02 && p.onGround() ? (float) Math.min(1.2, hs / 0.2) : 0f;
        walkLevel += (target - walkLevel) * 0.25f;
        if (walkLevel > 0.02f) walkPhase += 0.30f + (float) hs * 2.6f;
        if (p.hurtTime > 0 && lastHurt == 0) scareStart = System.currentTimeMillis();
        lastHurt = p.hurtTime;
    }
    private static DynamicTexture tex;

    /** Pikachu freut sich kurz (zum Beispiel wenn in der Nähe ein Spieler stirbt). */
    public static void cheer() {
        cheerStart = System.currentTimeMillis();
    }

    /** Wendet geänderte Farben sofort auf die Textur an. */
    public static void refreshTexture() {
        if (tex != null && tex.getPixels() != null) {
            fill(tex.getPixels());
            tex.upload();
        }
    }

    public static Settings cfg() {
        MixerConfig c = MixerConfig.get();
        if (c.pika == null) c.pika = new Settings();
        if (c.pika.place == 2) c.pika.setPlace(0); // den Platz auf dem Rücken gibt es nicht mehr
        return c.pika;
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(PikachuCosmetic::tick);
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> playerRenderer) helper.register(new Shoulder(playerRenderer));
        });
    }

    private static final class Shoulder extends RenderLayer<AvatarRenderState, PlayerModel> {
        private final PikachuModel model = new PikachuModel();

        Shoulder(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poses, SubmitNodeCollector collector, int light,
                           AvatarRenderState player, float yaw, float pitch) {
            Settings config = cfg();
            var client = Minecraft.getInstance();
            if (!config.enabled || client.player == null || player.id != client.player.getId() ||
                    player.isSpectator || client.player.isInvisible() || client.player.isSleeping() ||
                    client.options.getCameraType().isFirstPerson()) return;
            if (!textureReady) {
                registerTexture(client);
                textureReady = true;
            }
            PikachuState state = new PikachuState();
            state.ageInTicks = config.animations ? player.ageInTicks : 30;
            state.left = config.left && config.place == 0;
            state.anim = config.anim;
            state.hat = config.hat;
            state.walk = config.walk ? walkLevel : 0f;
            state.walkPhase = walkPhase;
            state.scare = config.scare ? Math.max(0f, 1f - (System.currentTimeMillis() - scareStart) / 1300f) : 0f;
            float idleFor = (System.currentTimeMillis() - lastActive) / 1000f;
            double after = Math.max(2.0, config.idleSeconds);
            if (config.idleMode > 0 && idleFor >= after) {
                boolean dance = config.idleMode == 2 || (config.idleMode == 3 && idleFor >= after * 3);
                state.anim = dance ? 3 : 2;
            }
            state.cheer = config.cheer ? Math.max(0f, 1f - (System.currentTimeMillis() - cheerStart) / 1800f) : 0f;
            poses.pushPose();
            // Haltung des Oberkörpers übernehmen (auch Fliegen und Ducken); Maße in Minecraft-Modellpixeln.
            getParentModel().root().translateAndRotate(poses);
            if (config.place == 1) {
                // auf dem Kopf: folgt den Kopfbewegungen
                getParentModel().head.translateAndRotate(poses);
                poses.translate(config.side / 16.0, -config.height / 16.0, -config.forward / 16.0);
            } else {
                getParentModel().body.translateAndRotate(poses);
                var arm = config.left ? getParentModel().leftArm : getParentModel().rightArm;
                float neutralX = config.left ? 5.0f : -5.0f;
                poses.translate((arm.x - neutralX) / 16.0, (arm.y - 2.0f) / 16.0, arm.z / 16.0);
                poses.translate((config.left ? config.side : -config.side) / 16.0, -config.height / 16.0, -config.forward / 16.0);
                poses.mulPose(com.mojang.math.Axis.XP.rotation(arm.xRot * .12f));
                poses.mulPose(com.mojang.math.Axis.ZP.rotation(arm.zRot * .30f));
            }
            poses.scale((float) config.size, (float) config.size, (float) config.size);
            collector.order(0).submitModel(model, state, poses, model.renderType(SKIN),
                    light, OverlayTexture.NO_OVERLAY, -1, null, 0, null);
            poses.popPose();
        }
    }

    private static void registerTexture(Minecraft client) {
        NativeImage skin = new NativeImage(64, TEX_H, false);
        fill(skin);
        tex = new DynamicTexture(() -> "Pikachu shoulder", skin);
        client.getTextureManager().register(SKIN, tex);
    }

    private static void fill(NativeImage skin) {
        Settings st = cfg();
        int[] colors = new int[10];
        for (int i = 0; i < 6; i++) colors[i] = st.color(i);
        for (int i = 0; i < 4; i++) colors[6 + i] = HAT_COLORS[i];
        for (int y = 0; y < TEX_H; y++) {
            for (int x = 0; x < 64; x++) {
                int base = colors[y / 32];
                int shade = ((x / 4 + y / 4) % 3 == 0) ? 5 : 0;
                int r = Math.max(0, ((base >>> 16) & 255) - shade);
                int g = Math.max(0, ((base >>> 8) & 255) - shade);
                int b = Math.max(0, (base & 255) - shade);
                skin.setPixel(x, y, 0xff000000 | r << 16 | g << 8 | b);
            }
        }
    }
}
