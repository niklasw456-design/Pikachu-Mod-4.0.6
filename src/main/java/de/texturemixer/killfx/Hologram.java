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
import java.util.Random;

/**
 * Death Hologram: Ein Hologramm des Spielers steht kurz still, zittert, und zerfällt dann in tausende kleine
 * 3D-Würfel, die nach allen Seiten fliegen, sich drehen und nach einigen Sekunden verschwinden.
 */
public final class Hologram {
    private Hologram() {}

    private static final int STRIDE = 13;
    private static final List<Holo> HOLOS = new ArrayList<>();

    private static final class Holo {
        final Vec3 pos;
        final float yaw, pitch;
        final long start, seed;
        final float still, shake, life, range, size;
        final int color, volume;
        /** je Würfel: ox,oy,oz, dx,dy,dz, Reichweite, Achse x,y,z, Drehtempo, Größe, Farbmischung */
        final float[] cubes;
        boolean burstSound;

        Holo(Vec3 pos, float yaw, float pitch) {
            this.pos = pos;
            this.yaw = yaw;
            this.pitch = pitch;
            this.start = System.currentTimeMillis();
            this.seed = System.nanoTime();
            this.still = Math.max(0.1f, KillFx.holoStill);
            this.shake = Math.max(0.1f, KillFx.holoShake);
            this.life = Math.max(1f, KillFx.holoLife);
            this.range = Math.max(0.5f, KillFx.holoRange);
            this.size = Math.max(0.01f, KillFx.holoCubeSize);
            this.color = KillFx.holoColor;
            this.volume = KillFx.holoVolume;
            int n = Math.max(50, Math.min(6000, KillFx.holoCubes));
            this.cubes = new float[n * STRIDE];
            Random r = new Random(seed);
            double yawR = Math.toRadians(yaw), cy = Math.cos(yawR), sy = Math.sin(yawR);
            double S = FxFigure.S;
            // Körpergrößen (Pixel-Volumen), damit die Würfel dort entstehen, wo das Hologramm war
            double[][] boxes = {{-4, 12, -2, 4, 24, 2}, {-4, 24, -4, 4, 32, 4}, {4, 12, -2, 8, 24, 2},
                    {-8, 12, -2, -4, 24, 2}, {0, 0, -2, 4, 12, 2}, {-4, 0, -2, 0, 12, 2}};
            double[] vol = new double[boxes.length];
            double total = 0;
            for (int i = 0; i < boxes.length; i++) {
                double[] b = boxes[i];
                vol[i] = (b[3] - b[0]) * (b[4] - b[1]) * (b[5] - b[2]);
                total += vol[i];
            }
            for (int i = 0; i < n; i++) {
                double pick = r.nextDouble() * total;
                int bi = 0;
                while (bi < boxes.length - 1 && pick > vol[bi]) {
                    pick -= vol[bi];
                    bi++;
                }
                double[] b = boxes[bi];
                double px = b[0] + r.nextDouble() * (b[3] - b[0]);
                double py = b[1] + r.nextDouble() * (b[4] - b[1]);
                double pz = b[2] + r.nextDouble() * (b[5] - b[2]);
                double wx = px * S, wy = py * S, wz = pz * S;
                double ox = wx * cy - wz * sy, oz = wx * sy + wz * cy;
                // Richtung: von der Körpermitte weg, mit Streuung
                double dx = ox + r.nextGaussian() * 0.25, dy = wy - 0.9 + r.nextGaussian() * 0.25, dz = oz + r.nextGaussian() * 0.25;
                double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (len < 1e-4) {
                    dx = 0;
                    dy = 1;
                    dz = 0;
                    len = 1;
                }
                int o = i * STRIDE;
                cubes[o] = (float) ox;
                cubes[o + 1] = (float) wy;
                cubes[o + 2] = (float) oz;
                cubes[o + 3] = (float) (dx / len);
                cubes[o + 4] = (float) (dy / len);
                cubes[o + 5] = (float) (dz / len);
                cubes[o + 6] = range * (0.3f + 0.7f * r.nextFloat());
                double ax = r.nextGaussian(), ay = r.nextGaussian(), az = r.nextGaussian();
                double al = Math.max(1e-4, Math.sqrt(ax * ax + ay * ay + az * az));
                cubes[o + 7] = (float) (ax / al);
                cubes[o + 8] = (float) (ay / al);
                cubes[o + 9] = (float) (az / al);
                cubes[o + 10] = 2f + r.nextFloat() * 8f;
                cubes[o + 11] = size * (0.55f + 0.9f * r.nextFloat());
                cubes[o + 12] = r.nextFloat();
            }
        }

        long burstAt() {
            return start + (long) ((still + shake) * 1000);
        }

        long endAt() {
            return burstAt() + (long) (life * 1000);
        }
    }

    public static void add(Vec3 pos, float yaw, float pitch) {
        HOLOS.add(new Holo(pos, yaw, pitch));
        while (HOLOS.size() > 8) HOLOS.remove(0);
    }

    public static void clear() {
        HOLOS.clear();
    }

    public static void render(LevelRenderContext ctx) {
        if (HOLOS.isEmpty()) return;
        long now = System.currentTimeMillis();
        HOLOS.removeIf(h -> now >= h.endAt());
        if (HOLOS.isEmpty()) return;
        Vec3 cam = ctx.levelState().cameraRenderState.pos;
        for (Holo h : HOLOS) {
            final Vec3 base = h.pos.subtract(cam);
            final long t = now;
            if (now >= h.burstAt() && !h.burstSound) {
                h.burstSound = true;
                FxGeom.sound(SoundEvents.GLASS_BREAK, h.pos, h.volume, 1.3f);
            }
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.lightning(),
                    (pose, buf) -> draw(buf, pose.pose(), h, base, t));
        }
    }

    private static void draw(VertexConsumer buf, Matrix4f m, Holo h, Vec3 base, long now) {
        float age = (now - h.start) / 1000f;
        if (now < h.burstAt()) {
            FxFigure.Pose p = new FxFigure.Pose();
            p.pitch = h.pitch;
            float k = 0f;
            if (age > h.still) {
                k = Math.min(1f, (age - h.still) / h.shake);
                p.jitter = 0.25f + 2.6f * k * k;
                p.seed = h.seed;
                p.timeBucket = now / 22; // etwa 45 Mal pro Sekunde neu gewürfelt
            }
            // leichtes Schweben und vor dem Zerfall immer heller
            float bob = (float) Math.sin(age * 3.0) * 0.03f;
            int fill = FxGeom.mix(h.color, 0xFFFFFF, 0.25f * k);
            float flicker = age > h.still ? 0.8f + 0.2f * FxGeom.hash(h.seed + now / 40, 77) : 1f;
            FxFigure.draw(buf, m, base.add(0, bob, 0), h.yaw, p, fill, FxGeom.mix(h.color, 0xFFFFFF, 0.5f),
                    (0.45f + 0.25f * k) * flicker, 0.9f * flicker);
            return;
        }
        float k = (now - h.burstAt()) / 1000f; // Sekunden seit dem Zerfall
        float fadeStart = Math.max(0.5f, h.life - 1.0f);
        float alpha = k < fadeStart ? 1f : Math.max(0f, 1f - (k - fadeStart) / (h.life - fadeStart));
        float shrink = k < fadeStart ? 1f : Math.max(0.05f, alpha);
        float u = Math.min(1f, k / 0.9f);
        float e = 1f - (1f - u) * (1f - u) * (1f - u);
        Quaternionf q = new Quaternionf();
        int n = h.cubes.length / STRIDE;
        for (int i = 0; i < n; i++) {
            int o = i * STRIDE;
            float d = h.cubes[o + 6] * e;
            float sag = 0.12f * k * k; // sinken ganz leicht nach unten
            float x = (float) base.x + h.cubes[o] + h.cubes[o + 3] * d;
            float y = (float) base.y + h.cubes[o + 1] + h.cubes[o + 4] * d - sag;
            float z = (float) base.z + h.cubes[o + 2] + h.cubes[o + 5] * d;
            q.identity().rotateAxis(h.cubes[o + 10] * k, h.cubes[o + 7], h.cubes[o + 8], h.cubes[o + 9]);
            int col = FxGeom.mix(h.color, 0xFFFFFF, h.cubes[o + 12] * 0.55f);
            FxGeom.cube(buf, m, x, y, z, h.cubes[o + 11] * 0.5f * shrink, q, col, 0.95f * alpha);
        }
    }
}
