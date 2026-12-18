package de.texturemixer.killfx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Grabstein: Ein Grabstein fällt aus großer Höhe auf den gestorbenen Spieler und zerquetscht ihn wie im Cartoon.
 * Danach hebt sich der Stein, und der Spieler liegt platt auf dem Bauch, Arme nach vorne, Beine nach hinten.
 */
public final class Tombstone {
    private Tombstone() {}

    private static final List<T> TOMBS = new ArrayList<>();
    private static final float HOLD = 0.5f;   // Stein liegt so lange auf dem Spieler
    private static final float LIFT = 0.4f;   // und hebt dann ab
    private static final float FADE = 0.8f;

    private static final class T {
        final Vec3 ground;
        final float yaw, height, fall, size, stay;
        final long start, seed;
        final int color, volume;
        boolean hitSound;

        T(Vec3 ground, float yaw) {
            this.ground = ground;
            this.yaw = yaw;
            this.start = System.currentTimeMillis();
            this.seed = System.nanoTime();
            this.height = Math.max(3f, KillFx.tombHeight);
            this.fall = Math.max(0.2f, KillFx.tombFall);
            this.size = Math.max(0.3f, KillFx.tombSize);
            this.stay = Math.max(0.5f, KillFx.tombStay);
            this.color = KillFx.tombColor;
            this.volume = KillFx.tombVolume;
        }

        float total() {
            return fall + HOLD + LIFT + stay + FADE;
        }
    }

    public static void add(Vec3 ground, float yaw) {
        TOMBS.add(new T(ground, yaw));
        while (TOMBS.size() > 6) TOMBS.remove(0);
    }

    public static void clear() {
        TOMBS.clear();
    }

    public static void render(LevelRenderContext ctx) {
        if (TOMBS.isEmpty()) return;
        long now = System.currentTimeMillis();
        TOMBS.removeIf(t -> (now - t.start) / 1000f >= t.total());
        if (TOMBS.isEmpty()) return;
        Vec3 cam = ctx.levelState().cameraRenderState.pos;
        for (T t : TOMBS) {
            float age = (now - t.start) / 1000f;
            if (!t.hitSound && age >= t.fall) {
                t.hitSound = true;
                FxGeom.sound(SoundEvents.ANVIL_LAND, t.ground, t.volume, 0.6f);
            }
            final Vec3 base = t.ground.subtract(cam);
            final long n = now;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.lightning(),
                    (pose, buf) -> draw(buf, pose.pose(), t, base, n));
        }
    }

    private static void draw(VertexConsumer b, Matrix4f m, T t, Vec3 base, long now) {
        float age = (now - t.start) / 1000f;
        float after = age - t.fall; // Sekunden seit dem Aufprall
        int stone = t.color;

        if (after < 0f) {
            // Warnkreis am Boden, wird kleiner und heller, je näher der Stein kommt
            float k = age / t.fall;
            float r = (1.6f - 0.8f * k) * t.size;
            float pulse = 0.6f + 0.4f * (float) Math.sin(age * 14.0);
            FxGeom.band(b, m, base.x, base.y + 0.03, base.z, r - 0.07, r + 0.07, 0.9f * pulse * k, 0.9f * pulse * k, 0xFF5A5A, 40, 0, Math.PI * 2);
            FxGeom.band(b, m, base.x, base.y + 0.03, base.z, 0, r - 0.07, 0.35f * k, 0.12f * k, 0xFF5A5A, 40, 0, Math.PI * 2);
            float f = k * k;
            float y = (float) base.y + t.height * (1f - f);
            float wob = (float) Math.sin(age * 7.0) * 0.05f * (1f - k);
            drawStone(b, m, (float) base.x, y, (float) base.z, t, stone, 1f, wob);
            return;
        }

        // Spieler: sofort platt, mit federndem Nachwippen der Dicke
        float spring = (float) (Math.exp(-after * 7.0) * Math.cos(after * 22.0));
        FxFigure.Pose pose = new FxFigure.Pose();
        pose.prone = 1f;
        pose.armRaise = 1f;
        pose.squash = Math.max(0.1f, 0.2f + 0.16f * spring);
        float figAlpha = 1f - FxGeom.smooth(t.total() - FADE, t.total(), age);
        FxFigure.draw(b, m, base, t.yaw, pose, 0xE8C9A0, 0xFFE9C8, 0.62f * figAlpha, 0.9f * figAlpha);

        // Staubring beim Aufprall
        if (after < 0.7f) {
            float k = after / 0.7f;
            float r = (0.3f + 2.4f * (1f - (1f - k) * (1f - k))) * t.size;
            float a = (1f - k) * 0.8f;
            FxGeom.band(b, m, base.x, base.y + 0.05, base.z, r - 0.25, r, 0f, a, 0xE6E0D2, 36, 0, Math.PI * 2);
            FxGeom.band(b, m, base.x, base.y + 0.05, base.z, r, r + 0.18, a * 0.6f, 0f, 0xE6E0D2, 36, 0, Math.PI * 2);
            // Brocken
            Quaternionf q = new Quaternionf();
            for (int i = 0; i < 26; i++) {
                double ang = FxGeom.hash(t.seed, i) * Math.PI;
                float sp = (1.2f + 2.2f * FxGeom.hash01(t.seed, i + 40)) * t.size;
                float d = sp * after;
                float h = 0.4f * sp * after - 3.2f * after * after;
                q.identity().rotateAxis(after * 8f * FxGeom.hash(t.seed, i + 80), 0.6f, 0.7f, 0.3f);
                FxGeom.cube(b, m, (float) (base.x + Math.cos(ang) * d), (float) (base.y + 0.1 + Math.max(0, h)), (float) (base.z + Math.sin(ang) * d),
                        0.045f * (0.6f + FxGeom.hash01(t.seed, i + 120)), q, FxGeom.shade(stone, 0.9f), (1f - k) * 0.9f);
            }
        }

        // Stein: liegt kurz auf dem Spieler, hebt dann schnell ab und blendet aus
        if (after < HOLD + LIFT) {
            float lift = after < HOLD ? 0f : (after - HOLD) / LIFT;
            float lf = lift * lift;
            float y = (float) base.y + 0.12f * t.size * (1f - Math.min(1f, after * 6f)) + lf * 6f;
            float alpha = 1f - lift;
            float tilt = after < HOLD ? 0.08f * (float) Math.exp(-after * 8.0) * (float) Math.sin(after * 30.0) : 0f;
            drawStone(b, m, (float) base.x, y, (float) base.z, t, stone, alpha, tilt);
        }
    }

    /** Grabstein aus Quadern: Sockel, Stele, abgerundete Spitze und ein Kreuz auf der Vorderseite. */
    private static void drawStone(VertexConsumer b, Matrix4f m, float x, float y, float z, T t, int rgb, float alpha, float tilt) {
        if (alpha <= 0.01f) return;
        float s = t.size;
        Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(-t.yaw)).rotateZ(tilt);
        // {Mitte x, Mitte y, Halb x, Halb y, Halb z, Helligkeit}, lokale Maße in Blöcken (vor Skalierung)
        float[][] parts = {
                {0f, 0.09f, 0.56f, 0.09f, 0.32f, 0.85f},
                {0f, 0.77f, 0.42f, 0.59f, 0.2f, 1.0f},
                {0f, 1.43f, 0.36f, 0.075f, 0.2f, 1.0f},
                {0f, 1.55f, 0.26f, 0.05f, 0.2f, 1.0f},
                {0f, 1.63f, 0.14f, 0.035f, 0.2f, 1.0f}};
        for (float[] p : parts) {
            org.joml.Vector3f off = q.transform(new org.joml.Vector3f(p[0] * s, p[1] * s, 0f));
            FxGeom.box(b, m, x + off.x, y + off.y, z + off.z, p[2] * s, p[3] * s, p[4] * s, q, FxGeom.shade(rgb, p[5]), alpha);
        }
        // Kreuz (heller, leicht vor der Fläche)
        int cross = FxGeom.mix(rgb, 0xFFFFFF, 0.6f);
        float[][] bars = {{0f, 0.82f, 0.045f, 0.3f, 0.025f}, {0f, 1.0f, 0.17f, 0.045f, 0.025f}};
        for (float[] p : bars) {
            org.joml.Vector3f off = q.transform(new org.joml.Vector3f(p[0] * s, p[1] * s, 0.2f * s));
            FxGeom.box(b, m, x + off.x, y + off.y, z + off.z, p[2] * s, p[3] * s, p[4] * s, q, cross, alpha);
        }
    }
}
