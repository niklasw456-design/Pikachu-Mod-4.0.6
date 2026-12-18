package de.texturemixer.killfx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Gemeinsame Zeichenhilfen für die Kill-Effekte (alles additiv leuchtend, Positionen relativ zur Kamera). */
final class FxGeom {
    private FxGeom() {}

    static float clamp01(float v) {
        return v < 0f ? 0f : Math.min(1f, v);
    }

    static float smooth(float a, float b, float x) {
        float t = clamp01((x - a) / (b - a));
        return t * t * (3 - 2 * t);
    }

    /** Zufallszahl -1..1, nur aus Seed und Index (gleiche Eingabe = gleicher Wert). */
    static float hash(long seed, int i) {
        long x = seed * 0x9E3779B97F4A7C15L + i * 0xBF58476D1CE4E5B9L;
        x ^= x >>> 31;
        x *= 0x94D049BB133111EBL;
        x ^= x >>> 29;
        return ((x >>> 40) & 0xFFFFFF) / (float) 0x1000000 * 2f - 1f;
    }

    static float hash01(long seed, int i) {
        return hash(seed, i) * 0.5f + 0.5f;
    }

    static int mix(int c1, int c2, float t) {
        t = clamp01(t);
        int r = (int) (((c1 >> 16) & 255) * (1 - t) + ((c2 >> 16) & 255) * t);
        int g = (int) (((c1 >> 8) & 255) * (1 - t) + ((c2 >> 8) & 255) * t);
        int b = (int) ((c1 & 255) * (1 - t) + (c2 & 255) * t);
        return (r << 16) | (g << 8) | b;
    }

    static int shade(int rgb, float f) {
        int r = Math.min(255, (int) (((rgb >> 16) & 255) * f));
        int g = Math.min(255, (int) (((rgb >> 8) & 255) * f));
        int b = Math.min(255, (int) ((rgb & 255) * f));
        return (r << 16) | (g << 8) | b;
    }

    static void v(VertexConsumer b, Matrix4f m, double x, double y, double z, int rgb, float a) {
        b.addVertex(m, (float) x, (float) y, (float) z)
                .setColor((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, (int) (clamp01(a) * 255));
    }

    /** Ein Viereck mit eigenen Alphawerten je Ecke, von beiden Seiten sichtbar. */
    static void quad(VertexConsumer b, Matrix4f m, int rgb, double[] p0, double[] p1, double[] p2, double[] p3,
                     float a0, float a1, float a2, float a3) {
        double[][] p = {p0, p1, p2, p3};
        float[] a = {a0, a1, a2, a3};
        for (int k = 0; k < 4; k++) v(b, m, p[k][0], p[k][1], p[k][2], rgb, a[k]);
        for (int k = 3; k >= 0; k--) v(b, m, p[k][0], p[k][1], p[k][2], rgb, a[k]);
    }

    /** Waagerechter Ringausschnitt (Band) um (cx, cy, cz). */
    static void band(VertexConsumer b, Matrix4f m, double cx, double cy, double cz, double rIn, double rOut,
                     float aIn, float aOut, int rgb, int segs, double from, double span) {
        rIn = Math.max(0, rIn);
        rOut = Math.max(rIn, rOut);
        for (int i = 0; i < segs; i++) {
            double a1 = from + span * i / segs, a2 = from + span * (i + 1) / segs;
            double c1 = Math.cos(a1), s1 = Math.sin(a1), c2 = Math.cos(a2), s2 = Math.sin(a2);
            quad(b, m, rgb,
                    new double[] {cx + c1 * rIn, cy, cz + s1 * rIn}, new double[] {cx + c1 * rOut, cy, cz + s1 * rOut},
                    new double[] {cx + c2 * rOut, cy, cz + s2 * rOut}, new double[] {cx + c2 * rIn, cy, cz + s2 * rIn},
                    aIn, aOut, aOut, aIn);
        }
    }

    /** Senkrechte Wand aus Streifen: unten alpha a0, oben a1. */
    static void wall(VertexConsumer b, Matrix4f m, double cx, double cy, double cz, double r, double h,
                     float a0, float a1, int rgb, int segs, double from, double span) {
        for (int i = 0; i < segs; i++) {
            double t1 = from + span * i / segs, t2 = from + span * (i + 1) / segs;
            double x1 = cx + Math.cos(t1) * r, z1 = cz + Math.sin(t1) * r;
            double x2 = cx + Math.cos(t2) * r, z2 = cz + Math.sin(t2) * r;
            quad(b, m, rgb, new double[] {x1, cy, z1}, new double[] {x2, cy, z2}, new double[] {x2, cy + h, z2},
                    new double[] {x1, cy + h, z1}, a0, a0, a1, a1);
        }
    }

    /** Dünner Strahl zwischen zwei Punkten (zwei gekreuzte Flächen). */
    static void beam(VertexConsumer b, Matrix4f m, Vec3 a, Vec3 c, float w, int rgb, float alpha) {
        Vec3 dir = c.subtract(a);
        if (dir.lengthSqr() < 1e-8) return;
        dir = dir.normalize();
        Vec3 ref = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 s1 = dir.cross(ref).normalize().scale(w);
        Vec3 s2 = dir.cross(s1).normalize().scale(w);
        for (Vec3 s : new Vec3[] {s1, s2}) {
            Vec3 p0 = a.subtract(s), p1 = a.add(s), p2 = c.add(s), p3 = c.subtract(s);
            quad(b, m, rgb, new double[] {p0.x, p0.y, p0.z}, new double[] {p1.x, p1.y, p1.z},
                    new double[] {p2.x, p2.y, p2.z}, new double[] {p3.x, p3.y, p3.z}, alpha, alpha, alpha, alpha);
        }
    }

    private static final float[][] N = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
    private static final int[][] F = {{0, 2, 6, 4}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 1, 3, 2}, {4, 5, 7, 6}};

    /**
     * Gedrehter Quader (Halbmaße hx, hy, hz) um den Mittelpunkt (cx, cy, cz) relativ zur Kamera. Es werden nur die Seiten
     * gezeichnet, die zur Kamera zeigen, jede mit eigener Helligkeit (oben hell, unten dunkel) = echter 3D-Look.
     */
    static void box(VertexConsumer b, Matrix4f m, float cx, float cy, float cz, float hx, float hy, float hz,
                    Quaternionf q, int rgb, float alpha) {
        Vector3f[] c = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            c[i] = new Vector3f((i & 1) == 0 ? -hx : hx, (i & 2) == 0 ? -hy : hy, (i & 4) == 0 ? -hz : hz);
            q.transform(c[i]);
            c[i].add(cx, cy, cz);
        }
        for (int f = 0; f < 6; f++) {
            Vector3f n = q.transform(new Vector3f(N[f][0], N[f][1], N[f][2]));
            float ext = Math.abs(N[f][0]) * hx + Math.abs(N[f][1]) * hy + Math.abs(N[f][2]) * hz;
            // Kamera im Ursprung: Fläche zeigt zur Kamera, wenn n * (Flächenmitte) < 0
            if (n.x * cx + n.y * cy + n.z * cz + ext >= 0) continue;
            float light = Math.max(0.3f, Math.min(1f, 0.62f + 0.38f * n.y + 0.12f * n.x - 0.08f * n.z));
            int col = shade(rgb, light);
            int[] ix = F[f];
            for (int k = 0; k < 4; k++) v(b, m, c[ix[k]].x, c[ix[k]].y, c[ix[k]].z, col, alpha);
            for (int k = 3; k >= 0; k--) v(b, m, c[ix[k]].x, c[ix[k]].y, c[ix[k]].z, col, alpha);
        }
    }

    static void cube(VertexConsumer b, Matrix4f m, float cx, float cy, float cz, float h, Quaternionf q, int rgb, float alpha) {
        box(b, m, cx, cy, cz, h, h, h, q, rgb, alpha);
    }

    /** Lokaler Sound mit eigener Lautstärke (0..100 Prozent). */
    static void sound(SoundEvent ev, Vec3 at, int volumePercent, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || volumePercent <= 0) return;
        mc.level.playLocalSound(at.x, at.y, at.z, ev, SoundSource.MASTER, volumePercent / 100f, pitch, false);
    }

    /** Ring (Band) in einer beliebigen Ebene, aufgespannt von e1 und e2 um (cx, cy, cz). */
    static void ring(VertexConsumer b, Matrix4f m, double cx, double cy, double cz, double[] e1, double[] e2,
                     double rIn, double rOut, float aIn, float aOut, int rgb, int segs) {
        for (int i = 0; i < segs; i++) {
            double a1 = Math.PI * 2 * i / segs, a2 = Math.PI * 2 * (i + 1) / segs;
            double c1 = Math.cos(a1), s1 = Math.sin(a1), c2 = Math.cos(a2), s2 = Math.sin(a2);
            quad(b, m, rgb, pt(cx, cy, cz, e1, e2, c1 * rIn, s1 * rIn), pt(cx, cy, cz, e1, e2, c1 * rOut, s1 * rOut),
                    pt(cx, cy, cz, e1, e2, c2 * rOut, s2 * rOut), pt(cx, cy, cz, e1, e2, c2 * rIn, s2 * rIn), aIn, aOut, aOut, aIn);
        }
    }

    static double[] pt(double cx, double cy, double cz, double[] e1, double[] e2, double u, double w) {
        return new double[] {cx + e1[0] * u + e2[0] * w, cy + e1[1] * u + e2[1] * w, cz + e1[2] * u + e2[2] * w};
    }
}
