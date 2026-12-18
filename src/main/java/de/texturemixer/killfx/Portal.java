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
 * Portal: Unter dem gestorbenen Spieler öffnet sich ein leuchtendes, drehendes Portal mit erhöhtem Rand, Wirbelarmen,
 * kreisenden Ringen, Funken und aufsteigenden Lichtfäden. Der Spieler dreht sich und sinkt hinein.
 */
public final class Portal {
    private Portal() {}

    private static final List<P> PORTALS = new ArrayList<>();

    private static final class P {
        final Vec3 ground;
        final float yaw;
        final long start, seed;
        final float seconds, size, speed;
        final int c1, c2, volume;
        boolean openSound, suckSound;

        P(Vec3 ground, float yaw) {
            this.ground = ground;
            this.yaw = yaw;
            this.start = System.currentTimeMillis();
            this.seed = System.nanoTime();
            this.seconds = Math.max(1f, KillFx.portalSeconds);
            this.size = Math.max(0.4f, KillFx.portalSize);
            this.speed = Math.max(0.1f, KillFx.portalSpeed);
            this.c1 = KillFx.portalColor;
            this.c2 = KillFx.portalColor2;
            this.volume = KillFx.portalVolume;
        }
    }

    public static void add(Vec3 ground, float yaw) {
        PORTALS.add(new P(ground, yaw));
        while (PORTALS.size() > 6) PORTALS.remove(0);
    }

    public static void clear() {
        PORTALS.clear();
    }

    public static void render(LevelRenderContext ctx) {
        if (PORTALS.isEmpty()) return;
        long now = System.currentTimeMillis();
        PORTALS.removeIf(p -> now - p.start >= (long) (p.seconds * 1000));
        if (PORTALS.isEmpty()) return;
        Vec3 cam = ctx.levelState().cameraRenderState.pos;
        for (P p : PORTALS) {
            float u = (now - p.start) / (p.seconds * 1000f);
            if (!p.openSound) {
                p.openSound = true;
                FxGeom.sound(SoundEvents.PORTAL_AMBIENT, p.ground, p.volume, 0.7f);
            }
            if (!p.suckSound && u > 0.2f) {
                p.suckSound = true;
                FxGeom.sound(SoundEvents.ENDERMAN_TELEPORT, p.ground, p.volume, 0.6f);
            }
            final Vec3 base = p.ground.subtract(cam);
            final long t = now;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.lightning(),
                    (pose, buf) -> draw(buf, pose.pose(), p, base, t));
        }
    }

    private static void draw(VertexConsumer b, Matrix4f m, P p, Vec3 base, long now) {
        float secs = (now - p.start) / 1000f;
        float u = secs / p.seconds;
        float open = FxGeom.smooth(0f, 0.18f, u) * (1f - FxGeom.smooth(0.82f, 1f, u));
        float R = p.size * open;
        if (R < 0.03f) return;
        float s = secs * p.speed;
        double cx = base.x, cy = base.y + 0.03, cz = base.z;
        int c1 = p.c1, c2 = p.c2;
        float glowIn = Math.min(1f, open * 1.4f);

        // Tiefe: Farbverlauf von hellem Kern nach außen, in vielen Ringen
        int rings = 16;
        for (int i = 0; i < rings; i++) {
            float a = (float) i / rings, c = (float) (i + 1) / rings;
            float alpha = (float) (0.65 * Math.pow(1.0 - a, 1.3)) * glowIn;
            FxGeom.band(b, m, cx, cy + 0.002 * i, cz, R * a, R * c, alpha, alpha * 0.9f, FxGeom.mix(c2, c1, a), 40, 0, Math.PI * 2);
        }
        // heller Kern, wirkt wie der tiefe Schacht
        FxGeom.band(b, m, cx, cy + 0.05, cz, 0, R * 0.16, 0.95f * glowIn, 0.5f * glowIn, 0xFFFFFF, 24, 0, Math.PI * 2);

        // Wirbelarme (Spirale, dreht sich, innen schneller)
        for (int arm = 0; arm < 5; arm++) {
            int n = 36;
            double[][] pts = new double[n][];
            for (int i = 0; i < n; i++) {
                double t = (double) i / (n - 1);
                double ang = arm * Math.PI * 2 / 5 + s * (1.4 + 1.8 * (1 - t)) + t * 4.6;
                double rad = R * (0.06 + 0.92 * t);
                pts[i] = new double[] {cx + Math.cos(ang) * rad, cy + 0.045, cz + Math.sin(ang) * rad, 0.03 + 0.07 * (1 - t)};
            }
            int col = arm % 2 == 0 ? FxGeom.mix(c1, 0xFFFFFF, 0.35f) : FxGeom.mix(c2, 0xFFFFFF, 0.3f);
            for (int i = 0; i < n - 1; i++) {
                double[] a = pts[i], c = pts[i + 1];
                double dx = c[0] - a[0], dz = c[2] - a[2];
                double l = Math.max(1e-6, Math.sqrt(dx * dx + dz * dz));
                double nx = -dz / l, nz = dx / l;
                float al1 = 0.9f * (1f - (float) i / n * 0.7f) * glowIn, al2 = 0.9f * (1f - (float) (i + 1) / n * 0.7f) * glowIn;
                FxGeom.quad(b, m, col,
                        new double[] {a[0] - nx * a[3], a[1], a[2] - nz * a[3]}, new double[] {a[0] + nx * a[3], a[1], a[2] + nz * a[3]},
                        new double[] {c[0] + nx * c[3], c[1], c[2] + nz * c[3]}, new double[] {c[0] - nx * c[3], c[1], c[2] - nz * c[3]},
                        al1 * 0.15f, al1, al2, al2 * 0.15f);
            }
        }

        // Drei gestrichelte Ringe, gegenläufig
        double[] rr = {0.9, 0.7, 0.5};
        for (int k = 0; k < 3; k++) {
            int dashes = 18 + k * 6;
            double dir = k % 2 == 0 ? 1 : -1;
            double rot = dir * s * (0.9 + 0.5 * k);
            for (int i = 0; i < dashes; i++) {
                double from = rot + Math.PI * 2 * i / dashes;
                FxGeom.band(b, m, cx, cy + 0.06 + 0.01 * k, cz, R * rr[k] - 0.035, R * rr[k] + 0.035, 0.9f * glowIn, 0.9f * glowIn,
                        k % 2 == 0 ? c1 : c2, 2, from, Math.PI * 2 / dashes * 0.55);
            }
        }

        // Erhöhter Rand: zwei Bänder übereinander, eine kleine Wand und ein weicher Schein außen
        FxGeom.band(b, m, cx, cy + 0.02, cz, R, R + 0.22, 0.95f * glowIn, 0.1f * glowIn, c1, 56, 0, Math.PI * 2);
        FxGeom.band(b, m, cx, cy + 0.02, cz, R - 0.1, R, 0.2f * glowIn, 0.95f * glowIn, FxGeom.mix(c1, 0xFFFFFF, 0.4f), 56, 0, Math.PI * 2);
        FxGeom.wall(b, m, cx, cy + 0.02, cz, R, 0.14, 0.95f * glowIn, 0.1f * glowIn, FxGeom.mix(c1, 0xFFFFFF, 0.3f), 56, 0, Math.PI * 2);
        FxGeom.band(b, m, cx, cy + 0.16, cz, R - 0.02, R + 0.05, 0.9f * glowIn, 0.9f * glowIn, 0xFFFFFF, 56, 0, Math.PI * 2);

        // Aufsteigende Lichtfäden am Rand
        for (int i = 0; i < 40; i++) {
            double ang = Math.PI * 2 * i / 40 + FxGeom.hash(p.seed, i) * 0.1;
            float ph = (s * 0.7f + FxGeom.hash01(p.seed, i + 100)) % 1f;
            double rad = R * (0.92 + 0.12 * FxGeom.hash01(p.seed, i + 200));
            double h = (0.3 + 0.9 * FxGeom.hash01(p.seed, i + 300)) * ph;
            double x = cx + Math.cos(ang) * rad, z = cz + Math.sin(ang) * rad;
            float al = (1f - ph) * glowIn;
            FxGeom.quad(b, m, i % 2 == 0 ? c1 : c2,
                    new double[] {x - 0.02, cy + h, z}, new double[] {x + 0.02, cy + h, z},
                    new double[] {x + 0.02, cy + h + 0.35, z}, new double[] {x - 0.02, cy + h + 0.35, z},
                    al, al, 0f, 0f);
            FxGeom.quad(b, m, i % 2 == 0 ? c1 : c2,
                    new double[] {x, cy + h, z - 0.02}, new double[] {x, cy + h, z + 0.02},
                    new double[] {x, cy + h + 0.35, z + 0.02}, new double[] {x, cy + h + 0.35, z - 0.02},
                    al, al, 0f, 0f);
        }

        // Funken, die in Spiralen nach innen gezogen werden (kleine 3D-Würfel)
        Quaternionf q = new Quaternionf();
        for (int i = 0; i < 48; i++) {
            float ph = (s * (0.35f + 0.25f * FxGeom.hash01(p.seed, i)) + FxGeom.hash01(p.seed, i + 50)) % 1f;
            double ang = FxGeom.hash(p.seed, i + 60) * Math.PI + s * (1.5 + FxGeom.hash01(p.seed, i)) + ph * 3.0;
            double rad = R * (1.15 - ph * 1.05);
            float y = (float) (cy + 0.1 + 0.5 * Math.sin(ph * Math.PI) * FxGeom.hash01(p.seed, i + 70));
            q.identity().rotateY(s * 3f + i).rotateX(s * 2f);
            FxGeom.cube(b, m, (float) (cx + Math.cos(ang) * rad), y, (float) (cz + Math.sin(ang) * rad), 0.022f, q,
                    i % 2 == 0 ? FxGeom.mix(c1, 0xFFFFFF, 0.5f) : FxGeom.mix(c2, 0xFFFFFF, 0.5f), (1f - ph * 0.6f) * glowIn);
        }

        // Der Spieler: dreht sich, wird kleiner und sinkt ins Portal
        float sink = FxGeom.smooth(0.12f, 0.8f, u);
        if (sink < 0.999f) {
            FxFigure.Pose pose = new FxFigure.Pose();
            pose.scale = 1f - 0.85f * sink;
            float yaw = p.yaw + s * 280f * (0.3f + sink);
            Vec3 at = new Vec3(base.x, base.y - sink * 1.7, base.z);
            FxFigure.draw(b, m, at, yaw, pose, FxGeom.mix(c1, 0xFFFFFF, 0.35f), FxGeom.mix(c2, 0xFFFFFF, 0.4f),
                    0.6f * (1f - sink * 0.5f), 0.9f);
        }
    }
}
