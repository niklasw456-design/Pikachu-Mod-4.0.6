package de.texturemixer.killfx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Der Blitz: ein weicher, leuchtender Strahl vom Himmel zum Boden (kein Vanilla-Zickzack), dazu flache
 * Verzweigungen auf dem Boden (bis ca. 5 Bloecke) und winzige Funken, die knapp darueber von Ast zu Ast huepfen.
 */
public class DeathEffects {
    private static final List<Bolt> BOLTS = new ArrayList<>();
    private static final float SKY = 70f;  // Starthoehe ueber dem Boden
    private static final long VANILLA_MS = 450; // so kurz blitzt der Vanilla-Blitz

    private static final class Bolt {
        final Vec3 pos;
        final long start;
        final long seed;
        boolean thunder = true;
        final boolean vanilla = KillFx.vanillaBolt();
        float reach = KillFx.boltReach;
        Vec3[] path;
        Vec3[][] branches;
        Vec3[][] arms; // Bodenverzweigungen (relativ zum Einschlag)

        Bolt(Vec3 pos, long start, long seed) {
            this.pos = pos;
            this.start = start;
            this.seed = seed;
        }
    }

    /** Schlaegt am Boden ein; bei mehreren Blitzen kommen die weiteren kurz hintereinander. */
    public static void add(Vec3 ground) {
        long start = System.currentTimeMillis();
        for (int i = 0; i < Math.max(1, KillFx.boltCount); i++) {
            if (i > 0) start += 120 + (long) (Math.random() * 280);
            BOLTS.add(new Bolt(ground, start, System.nanoTime() + i * 7919L));
        }
    }

    public static void clear() {
        BOLTS.clear();
    }

    public static void render(LevelRenderContext ctx) {
        long now = System.currentTimeMillis();
        long life = (long) (KillFx.boltSeconds * 1000);
        BOLTS.removeIf(b -> now - b.start >= (b.vanilla ? VANILLA_MS : life));
        if (BOLTS.isEmpty()) return;

        Vec3 cam = ctx.levelState().cameraRenderState.pos;
        PoseStack stack = ctx.poseStack();
        for (Bolt b : BOLTS) {
            if (now < b.start) continue; // dieser Blitz kommt erst noch
            if (b.thunder) {
                b.thunder = false;
                KillFx.playThunder();
            }
            if (b.path == null) build(b);
            Vec3 p = b.pos.subtract(cam);
            if (b.vanilla) {
                float vt = (now - b.start) / (float) VANILLA_MS;
                ctx.submitNodeCollector().submitCustomGeometry(stack, RenderTypes.lightning(),
                        (pose, buf) -> drawVanilla(new Pen(buf, pose.pose()), b, p, vt, now));
                continue;
            }
            float t = (now - b.start) / (float) life;
            int glow = KillFx.boltColor & 0xFFFFFF;
            int core = KillFx.boltCoreAuto ? mix(glow, 0xFFFFFF, 0.8f) : (KillFx.boltCoreColor & 0xFFFFFF);
            ctx.submitNodeCollector().submitCustomGeometry(stack, RenderTypes.lightning(),
                    (pose, buf) -> draw(new Pen(buf, pose.pose()), b, p, t, now, glow, core));
        }
    }

    // ---------------------------------------------------------------- Form

    private static void build(Bolt b) {
        Random r = new Random(b.seed);
        if (b.vanilla) {
            buildVanilla(b, r);
            return;
        }
        double sx = (r.nextDouble() - 0.5) * 6, sz = (r.nextDouble() - 0.5) * 6;
        Vec3 top = new Vec3(sx, SKY, sz);
        b.path = channel(top, Vec3.ZERO, r, 0.11, 6);
        // wenige, kurze Seitenarme in der Luft
        int n = 3 + r.nextInt(3);
        b.branches = new Vec3[n][];
        for (int i = 0; i < n; i++) {
            int at = 6 + r.nextInt(Math.max(1, b.path.length - 14));
            Vec3 from = b.path[at];
            double a = r.nextDouble() * Math.PI * 2;
            double len = 5 + r.nextDouble() * 9;
            Vec3 to = from.add(Math.cos(a) * len * 0.7, -len * (0.5 + r.nextDouble() * 0.6), Math.sin(a) * len * 0.7);
            if (to.y < 0.5) to = new Vec3(to.x, 0.5, to.z);
            b.branches[i] = channel(from, to, r, 0.10, 4);
        }
        // Bodenverzweigungen: Hauptarme mit Nebenarmen
        int armCount = Math.max(3, KillFx.boltArms) + r.nextInt(3) - 1;
        List<Vec3[]> arms = new ArrayList<>();
        for (int i = 0; i < armCount; i++) {
            double a = Math.PI * 2 * (i + r.nextDouble() * 0.6) / armCount;
            Vec3[] main = crawl(Vec3.ZERO, a, b.reach * (0.65 + r.nextDouble() * 0.35), r);
            arms.add(main);
            int subs = 1 + r.nextInt(2);
            for (int s = 0; s < subs; s++) {
                int at = 2 + r.nextInt(Math.max(1, main.length - 3));
                double da = (r.nextBoolean() ? 1 : -1) * (0.5 + r.nextDouble() * 0.6);
                double remain = b.reach - Math.hypot(main[at].x, main[at].z);
                arms.add(crawl(main[at], a + da, Math.max(0.8, remain * (0.4 + r.nextDouble() * 0.5)), r));
            }
        }
        b.arms = arms.toArray(new Vec3[0][]);
    }

    /** Vanilla-Look: harte, zackige Zufallsschritte von unten nach oben (der Fuss sitzt genau am Einschlag). */
    private static void buildVanilla(Bolt b, Random r) {
        int steps = 40;
        Vec3[] path = new Vec3[steps + 1];
        double x = 0, z = 0;
        path[steps] = Vec3.ZERO;
        for (int i = 1; i <= steps; i++) {
            x += (r.nextDouble() - 0.5) * 1.7;
            z += (r.nextDouble() - 0.5) * 1.7;
            path[steps - i] = new Vec3(x, i * 2.0, z);
        }
        b.path = path; // Index 0 = oben, letzter = unten
        int n = 2 + r.nextInt(2);
        b.branches = new Vec3[n][];
        for (int k = 0; k < n; k++) {
            int at = 8 + r.nextInt(25);
            Vec3 cur = path[at];
            int len = 4 + r.nextInt(5);
            Vec3[] br = new Vec3[len + 1];
            br[0] = cur;
            double dx = (r.nextDouble() - 0.5) * 2.4, dz = (r.nextDouble() - 0.5) * 2.4;
            for (int i = 1; i <= len; i++) {
                cur = cur.add(dx + (r.nextDouble() - 0.5) * 1.2, -1.6, dz + (r.nextDouble() - 0.5) * 1.2);
                br[i] = cur;
            }
            b.branches[k] = br;
        }
        b.arms = new Vec3[0][];
    }

    private static void drawVanilla(Pen pen, Bolt b, Vec3 p, float t, long now) {
        // kurzes Doppelblitzen wie im Spiel
        float a = t < 0.35f ? 1f : t < 0.5f ? 0.25f : t < 0.7f ? 0.9f : Math.max(0f, (1f - t) / 0.3f);
        int rgb = 0xB8B8D8;
        for (int i = 0; i < b.path.length - 1; i++) {
            Vec3 s1 = p.add(b.path[i]), s2 = p.add(b.path[i + 1]);
            pen.hard(s1, s2, 0.38f, a * 0.16f, rgb);
            pen.hard(s1, s2, 0.26f, a * 0.22f, rgb);
            pen.hard(s1, s2, 0.15f, a * 0.35f, 0xE6E6FF);
            pen.hard(s1, s2, 0.06f, a * 0.9f, 0xFFFFFF);
        }
        for (Vec3[] br : b.branches) {
            for (int i = 0; i < br.length - 1; i++) {
                Vec3 s1 = p.add(br[i]), s2 = p.add(br[i + 1]);
                pen.hard(s1, s2, 0.16f, a * 0.25f, rgb);
                pen.hard(s1, s2, 0.05f, a * 0.8f, 0xFFFFFF);
            }
        }
        pen.disc(p.add(0, 0.04, 0), 1.3f, a * 0.35f, rgb);
    }

    /** Weicher Blitzkanal per Mittelpunkt-Versatz: wenig Versatz, daher glatt statt zackig. */
    private static Vec3[] channel(Vec3 a, Vec3 b, Random r, double rough, int depth) {
        List<Vec3> pts = new ArrayList<>();
        pts.add(a);
        subdivide(pts, a, b, r, (float) (a.distanceTo(b) * rough), depth);
        pts.add(b);
        return pts.toArray(new Vec3[0]);
    }

    private static void subdivide(List<Vec3> out, Vec3 a, Vec3 b, Random r, float off, int depth) {
        if (depth == 0) return;
        Vec3 mid = a.add(b).scale(0.5).add((r.nextGaussian()) * off, 0, (r.nextGaussian()) * off);
        subdivide(out, a, mid, r, off * 0.55f, depth - 1);
        out.add(mid);
        subdivide(out, mid, b, r, off * 0.55f, depth - 1);
    }

    /** Flacher Ast auf dem Boden, der sich in kleinen Schritten mit leichtem Knick nach aussen windet. */
    private static Vec3[] crawl(Vec3 from, double angle, double length, Random r) {
        List<Vec3> pts = new ArrayList<>();
        pts.add(from);
        Vec3 cur = from;
        double step = 0.45, walked = 0, a = angle;
        while (walked < length) {
            a += (r.nextDouble() - 0.5) * 0.9;
            cur = cur.add(Math.cos(a) * step, 0, Math.sin(a) * step);
            pts.add(cur);
            walked += step;
        }
        return pts.toArray(new Vec3[0]);
    }

    // ---------------------------------------------------------------- Zeichnen

    private static void draw(Pen pen, Bolt b, Vec3 p, float t, long now, int glow, int core) {
        // Einschlag: sehr hell, dann kurzes Nachflackern, dann Ausklingen
        float flick = t < 0.12f ? 1f : (((now / 55) % 4 == 0) ? 0.55f : 1f);
        float fade = t < 0.45f ? 1f : Math.max(0f, (1f - t) / 0.55f);
        float a = flick * fade;

        // 1) Himmelsblitz: weiche, leuchtende Baender (aussen Farbe, innen fast weiss)
        float grow = Math.min(1f, t / 0.06f); // faehrt in einem Augenblick nach unten
        int shown = Math.max(2, (int) (b.path.length * grow));
        Vec3[] main = slice(b.path, p, shown, true);
        pen.ribbon(main, 0.55f, a * 0.22f, glow, true);
        pen.ribbon(main, 0.28f, a * 0.45f, glow, true);
        pen.ribbon(main, 0.12f, a * 0.9f, mix(glow, 0xFFFFFF, 0.5f), true);
        pen.ribbon(main, 0.045f, a, core, true);
        for (Vec3[] br : b.branches) {
            Vec3[] s = slice(br, p, br.length, true);
            pen.ribbon(s, 0.22f, a * 0.25f, glow, true);
            pen.ribbon(s, 0.07f, a * 0.8f, mix(glow, 0xFFFFFF, 0.6f), true);
        }

        // 2) Leuchten am Einschlagpunkt
        pen.disc(p.add(0, 0.04, 0), 1.6f, a * 0.55f, glow);
        pen.disc(p.add(0, 0.05, 0), 0.6f, a * 0.9f, core);

        // 3) Bodenverzweigungen wachsen in kurzer Zeit bis zur Reichweite und verblassen danach
        float spread = 1f - (1f - Math.min(1f, t / 0.18f)) * (1f - Math.min(1f, t / 0.18f));
        float ga = (t < 0.5f ? 1f : Math.max(0f, (1f - t) / 0.5f)) * (0.75f + 0.25f * flick);
        for (int i = 0; i < b.arms.length; i++) {
            Vec3[] arm = b.arms[i];
            Vec3 base = arm[0];
            float maxDist = b.reach * spread;
            int count = 1;
            while (count < arm.length && Math.hypot(arm[count].x, arm[count].z) <= maxDist) count++;
            if (count < 2) continue;
            Vec3[] part = new Vec3[count];
            for (int k = 0; k < count; k++) part[k] = p.add(arm[k].x, 0.03, arm[k].z);
            boolean main2 = base.x == 0 && base.z == 0;
            pen.flat(part, main2 ? 0.16f : 0.1f, ga * 0.2f, glow);
            pen.flat(part, main2 ? 0.05f : 0.035f, ga * 0.95f, core);
        }

        // 4) winzige Funken huepfen knapp ueber dem Boden von Ast zu Ast
        if (KillFx.boltSparks && t > 0.08f && b.arms.length > 0) {
            float secs = t * KillFx.boltSeconds;
            for (int s = 0; s < 14; s++) {
                Random r = new Random(b.seed * 31 + s);
                double hopT = 0.09 + r.nextDouble() * 0.05;
                double time = secs - 0.06 - r.nextDouble() * 0.2;
                if (time < 0) continue;
                int hop = (int) (time / hopT);
                float f = (float) ((time / hopT) - hop);
                int arm = r.nextInt(b.arms.length), idx = 1 + r.nextInt(2);
                int prevArm = arm, prevIdx = idx;
                for (int h = 0; h <= hop; h++) {
                    prevArm = arm;
                    prevIdx = idx;
                    idx += 1 + (r.nextInt(3) - 1);
                    if (r.nextFloat() < 0.35f) arm = r.nextInt(b.arms.length);
                    idx = Math.max(1, Math.min(idx, b.arms[arm].length - 1));
                }
                Vec3 from = grounded(b.arms[prevArm], prevIdx);
                Vec3 to = grounded(b.arms[arm], idx);
                if (Math.hypot(to.x, to.z) > b.reach * spread || Math.hypot(from.x, from.z) > b.reach * spread) continue;
                double hgt = 0.28 * 4 * f * (1 - f);
                Vec3 at = p.add(from.x + (to.x - from.x) * f, 0.06 + hgt, from.z + (to.z - from.z) * f);
                pen.orb(at, 0.045f, ga * 0.4f, glow);
                pen.orb(at, 0.022f, ga, core);
            }
        }
    }

    private static Vec3 grounded(Vec3[] arm, int idx) {
        return arm[Math.min(idx, arm.length - 1)];
    }

    /** Die ersten n Punkte, relativ zur Kamera verschoben (oben beginnend). */
    private static Vec3[] slice(Vec3[] src, Vec3 p, int n, boolean fromStart) {
        n = Math.min(n, src.length);
        Vec3[] o = new Vec3[n];
        for (int i = 0; i < n; i++) o[i] = p.add(src[i]);
        return o;
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    // Zeichenhilfe: weiche Flaechen (Mitte hell, Rand durchsichtig), beidseitig
    private record Pen(VertexConsumer buf, Matrix4f m) {
        void v(Vec3 p, float alpha, int rgb) {
            buf.addVertex(m, (float) p.x, (float) p.y, (float) p.z)
               .setColor((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255,
                       (int) (Math.max(0, Math.min(1, alpha)) * 255));
        }

        void quad(int rgb, Vec3[] q, float[] al) {
            for (int k = 0; k < 4; k++) v(q[k], al[k], rgb);
            for (int k = 3; k >= 0; k--) v(q[k], al[k], rgb);
        }

        /** Harter Strahl aus zwei gekreuzten Flaechen (Vanilla-Look). */
        void hard(Vec3 a, Vec3 b, float w, float alpha, int rgb) {
            Vec3 dir = b.subtract(a);
            if (dir.lengthSqr() < 1e-8) return;
            dir = dir.normalize();
            Vec3 ref = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 s1 = dir.cross(ref).normalize().scale(w);
            Vec3 s2 = dir.cross(s1).normalize().scale(w);
            float[] al = {alpha, alpha, alpha, alpha};
            for (Vec3 s : new Vec3[] {s1, s2}) {
                quad(rgb, new Vec3[] {a.subtract(s), a.add(s), b.add(s), b.subtract(s)}, al);
            }
        }

        /** Durchgehendes Band entlang eines Weges aus zwei gekreuzten weichen Streifen (gleichmaessig, ohne Luecken). */
        void ribbon(Vec3[] pts, float w, float alpha, int rgb, boolean taper) {
            int n = pts.length;
            if (n < 2 || alpha <= 0.002f) return;
            Vec3[] s1 = new Vec3[n], s2 = new Vec3[n];
            for (int i = 0; i < n; i++) {
                Vec3 tan = pts[Math.min(n - 1, i + 1)].subtract(pts[Math.max(0, i - 1)]);
                if (tan.lengthSqr() < 1e-8) tan = new Vec3(0, -1, 0);
                tan = tan.normalize();
                Vec3 ref = Math.abs(tan.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
                Vec3 a = tan.cross(ref).normalize();
                Vec3 b = tan.cross(a).normalize();
                float k = taper ? 0.75f + 0.25f * (float) i / (n - 1) : 1f; // am Boden etwas dicker
                s1[i] = a.scale(w * k);
                s2[i] = b.scale(w * k);
            }
            for (int pass = 0; pass < 2; pass++) {
                Vec3[] s = pass == 0 ? s1 : s2;
                for (int i = 0; i < n - 1; i++) {
                    Vec3 a = pts[i], b = pts[i + 1];
                    quad(rgb, new Vec3[] {a.subtract(s[i]), a, b, b.subtract(s[i + 1])}, new float[] {0, alpha, alpha, 0});
                    quad(rgb, new Vec3[] {a, a.add(s[i]), b.add(s[i + 1]), b}, new float[] {alpha, 0, 0, alpha});
                }
            }
        }

        /** Flaches weiches Band auf dem Boden (nur in der Waagerechten), zum Ende hin schwaecher. */
        void flat(Vec3[] pts, float w, float alpha, int rgb) {
            int n = pts.length;
            if (n < 2 || alpha <= 0.002f) return;
            Vec3[] side = new Vec3[n];
            for (int i = 0; i < n; i++) {
                Vec3 tan = pts[Math.min(n - 1, i + 1)].subtract(pts[Math.max(0, i - 1)]);
                double l = Math.hypot(tan.x, tan.z);
                side[i] = l < 1e-6 ? new Vec3(w, 0, 0) : new Vec3(-tan.z / l * w, 0, tan.x / l * w);
            }
            for (int i = 0; i < n - 1; i++) {
                Vec3 a = pts[i], b = pts[i + 1];
                float fa = alpha * (1f - 0.6f * i / n), fb = alpha * (1f - 0.6f * (i + 1) / n);
                quad(rgb, new Vec3[] {a.subtract(side[i]), a, b, b.subtract(side[i + 1])}, new float[] {0, fa, fb, 0});
                quad(rgb, new Vec3[] {a, a.add(side[i]), b.add(side[i + 1]), b}, new float[] {fa, 0, 0, fb});
            }
        }

        /** Weiche flache Scheibe (Mitte hell, Rand durchsichtig). */
        void disc(Vec3 c, float r, float alpha, int rgb) {
            int seg = 20;
            for (int i = 0; i < seg; i++) {
                double a1 = Math.PI * 2 * i / seg, a2 = Math.PI * 2 * (i + 1) / seg;
                Vec3 p1 = c.add(Math.cos(a1) * r, 0, Math.sin(a1) * r);
                Vec3 p2 = c.add(Math.cos(a2) * r, 0, Math.sin(a2) * r);
                quad(rgb, new Vec3[] {c, p1, p2, p2}, new float[] {alpha, 0, 0, 0});
            }
        }

        /** Kleiner leuchtender Punkt. */
        void orb(Vec3 c, float r, float alpha, int rgb) {
            Vec3[] ring = {c.add(r, 0, 0), c.add(0, 0, r), c.add(-r, 0, 0), c.add(0, 0, -r)};
            for (int i = 0; i < 4; i++) {
                Vec3 a = ring[i], b = ring[(i + 1) % 4];
                quad(rgb, new Vec3[] {c.add(0, r, 0), a, b, b}, new float[] {alpha, alpha, alpha, alpha});
                quad(rgb, new Vec3[] {c.add(0, -r, 0), a, b, b}, new float[] {alpha, alpha, alpha, alpha});
            }
        }
    }
}
