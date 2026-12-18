package de.texturemixer.killfx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import de.texturemixer.MixerConfig;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Pop Chams: Poppt ein Spieler sein Totem, bleibt dort ein Geist in seiner Haltung zurück (selbst gezeichnet aus Quadern,
 * halbtransparent mit Umriss). Optional "Soul Ride": Der Geist steht still, breitet die Arme zur T-Pose aus,
 * fliegt dann nach oben und verblasst nach etwa 5 Blöcken Höhe.
 */
public final class PopChams {
    private PopChams() {}

    private record Ghost(Vec3 pos, float yaw, float pitch, float swing, long start) {}

    private static final List<Ghost> GHOSTS = new ArrayList<>();

    /** Skalierung des Spielermodells: 1 Pixel = 0.9375/16 Block. */
    private static final double S = 0.9375 / 16.0;
    private static final float RISE_BLOCKS = 8f;
    private static final float FADE_FROM = 5f;

    /** {x0,y0,z0, x1,y1,z1, pivotX,pivotY, art}; art: 0 Körper, 1 Kopf, 2/3 Arme, 4/5 Beine (Pixel wie im Spielermodell). */
    private static final double[][] BOXES = {
            {-4, 12, -2, 4, 24, 2, 0, 0, 0},
            {-4, 24, -4, 4, 32, 4, 0, 24, 1},
            {4, 12, -2, 8, 24, 2, 6, 22, 2},
            {-8, 12, -2, -4, 24, 2, -6, 22, 3},
            {0, 0, -2, 4, 12, 2, 2, 12, 4},
            {-4, 0, -2, 0, 12, 2, -2, 12, 5}};

    /** Wird beim Totem-Pop eines Spielers aufgerufen. */
    public static void capture(Player p) {
        MixerConfig c = MixerConfig.get();
        if (!c.popChamsOn) return;
        Vec3 v = p.getDeltaMovement();
        float swing = (float) Math.min(1.0, Math.sqrt(v.x * v.x + v.z * v.z) * 4.0);
        GHOSTS.add(new Ghost(p.position(), p.getYRot(), p.getXRot(), swing, System.currentTimeMillis()));
        while (GHOSTS.size() > 24) GHOSTS.remove(0);
    }

    /** Test-Geist an der Position des eigenen Spielers (Knopf im Menü). */
    public static void spawnTest() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Player p = mc.player;
        GHOSTS.add(new Ghost(p.position(), p.getYRot(), p.getXRot(), 0.5f, System.currentTimeMillis()));
    }

    public static void clear() {
        GHOSTS.clear();
    }

    public static void render(LevelRenderContext ctx) {
        if (GHOSTS.isEmpty()) return;
        MixerConfig c = MixerConfig.get();
        long now = System.currentTimeMillis();
        long durMs = (long) (Math.max(1f, c.popDuration) * 1000);
        GHOSTS.removeIf(g -> now - g.start() >= durMs);
        Vec3 cam = ctx.levelState().cameraRenderState.pos;
        for (Ghost g : GHOSTS) {
            float t = (now - g.start()) / (float) durMs;
            final float opacity = Math.max(0.05f, Math.min(1f, c.popOpacity));
            float alpha = opacity;
            float spread = 0f;     // Arme nach außen (0..1)
            float rise = 0f;       // Höhe in Blöcken
            float swing = g.swing();
            if (c.popSoulRide) {
                float a = 0.25f;
                float e = Math.min(1f, t / a);
                e = e * e * (3 - 2 * e);
                spread = e;
                swing = g.swing() * (1f - e);
                if (t > a) {
                    float k = (t - a) / (1f - a);
                    rise = k * k * RISE_BLOCKS * 0.4f + k * RISE_BLOCKS * 0.6f;
                }
                if (rise > FADE_FROM) alpha *= Math.max(0f, 1f - (rise - FADE_FROM) / (RISE_BLOCKS - FADE_FROM));
            } else if (c.popFade) {
                alpha *= Math.min(1f, (1f - t) / 0.3f);
            }
            if (alpha <= 0.01f) continue;
            final Vec3 base = g.pos().subtract(cam).add(0, rise, 0);
            final float fa = alpha, fs = spread, fw = swing;
            final int fill = c.popFill, outline = c.popOutline;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.lightning(),
                    (pose, buf) -> draw(buf, pose.pose(), g, base, fa, fs, fw, fill, outline));
        }
    }

    // ---------- Zeichnen ----------

    private static void draw(VertexConsumer buf, Matrix4f m, Ghost g, Vec3 base, float alpha,
                             float spread, float swing, int fill, int outline) {
        double yaw = Math.toRadians(g.yaw());
        double cy = Math.cos(yaw), sy = Math.sin(yaw);
        for (double[] b : BOXES) {
            Vec3[] v = new Vec3[8];
            for (int i = 0; i < 8; i++) {
                double x = (i & 1) == 0 ? b[0] : b[3];
                double y = (i & 2) == 0 ? b[1] : b[4];
                double z = (i & 4) == 0 ? b[2] : b[5];
                v[i] = transform(b, x, y, z, g.pitch(), swing, spread, cy, sy, base);
            }
            if (fill >= 0) {
                int[][] faces = {{0, 2, 6, 4}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 1, 3, 2}, {4, 5, 7, 6}};
                for (int[] f : faces) {
                    for (int k = 0; k < 4; k++) point(buf, m, v[f[k]], fill, alpha * 0.55f);
                    for (int k = 3; k >= 0; k--) point(buf, m, v[f[k]], fill, alpha * 0.55f);
                }
            }
            if (outline >= 0) {
                for (int i = 0; i < 8; i++) {
                    for (int bit = 1; bit <= 4; bit <<= 1) {
                        if ((i & bit) == 0) beam(buf, m, v[i], v[i | bit], 0.012f, outline, alpha);
                    }
                }
            }
        }
    }

    private static Vec3 transform(double[] b, double x, double y, double z, float pitch, float swing,
                                  float spread, double cy, double sy, Vec3 base) {
        int kind = (int) b[8];
        double px = b[6], py = b[7];
        double dx = x - px, dy = y - py, dz = z;
        double ox = x, oy = y, oz = z;
        if (kind == 1) { // Kopf nickt
            double a = Math.toRadians(pitch);
            double y1 = dy * Math.cos(a) - dz * Math.sin(a);
            double z1 = dy * Math.sin(a) + dz * Math.cos(a);
            ox = px + dx;
            oy = py + y1;
            oz = z1;
        } else if (kind >= 2) {
            boolean arm = kind <= 3;
            double side = (kind == 2 || kind == 4) ? 1 : -1;
            double a = (arm ? -side : side) * swing * (arm ? 0.8 : 0.9);
            double y1 = dy * Math.cos(a) - dz * Math.sin(a);
            double z1 = dy * Math.sin(a) + dz * Math.cos(a);
            double x1 = dx;
            if (arm && spread > 0f) { // T-Pose: Arme nach außen bis waagerecht
                double phi = side * spread * Math.PI / 2;
                double x2 = x1 * Math.cos(phi) - y1 * Math.sin(phi);
                double y2 = x1 * Math.sin(phi) + y1 * Math.cos(phi);
                x1 = x2;
                y1 = y2;
            }
            ox = px + x1;
            oy = py + y1;
            oz = z1;
        }
        double wx = ox * S, wy = oy * S, wz = oz * S;
        double rx = wx * cy - wz * sy;
        double rz = wx * sy + wz * cy;
        return base.add(rx, wy, rz);
    }

    private static void point(VertexConsumer buf, Matrix4f m, Vec3 p, int rgb, float alpha) {
        buf.addVertex(m, (float) p.x, (float) p.y, (float) p.z)
                .setColor((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, (int) (Math.max(0, Math.min(1, alpha)) * 255));
    }

    private static void quad(VertexConsumer buf, Matrix4f m, int rgb, float alpha, Vec3... q) {
        for (int k = 0; k < 4; k++) point(buf, m, q[k], rgb, alpha);
        for (int k = 3; k >= 0; k--) point(buf, m, q[k], rgb, alpha);
    }

    private static void beam(VertexConsumer buf, Matrix4f m, Vec3 a, Vec3 b, float w, int rgb, float alpha) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1e-8) return;
        dir = dir.normalize();
        Vec3 ref = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 s1 = dir.cross(ref).normalize().scale(w);
        Vec3 s2 = dir.cross(s1).normalize().scale(w);
        for (Vec3 s : new Vec3[] {s1, s2}) {
            quad(buf, m, rgb, alpha, a.subtract(s), a.add(s), b.add(s), b.subtract(s));
        }
    }
}
