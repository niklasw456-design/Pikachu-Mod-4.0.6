package de.texturemixer.killfx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Spielerfigur aus sechs Quadern (wie bei Pop Chams), mit Haltung: stehend, zitternd, platt am Boden. */
final class FxFigure {
    private FxFigure() {}

    /** 1 Pixel = 0.9375 / 16 Block. */
    static final double S = 0.9375 / 16.0;

    /** {x0,y0,z0, x1,y1,z1, pivotX,pivotY, art}; art: 0 Körper, 1 Kopf, 2/3 Arme, 4/5 Beine. */
    private static final double[][] BOXES = {
            {-4, 12, -2, 4, 24, 2, 0, 0, 0},
            {-4, 24, -4, 4, 32, 4, 0, 24, 1},
            {4, 12, -2, 8, 24, 2, 6, 22, 2},
            {-8, 12, -2, -4, 24, 2, -6, 22, 3},
            {0, 0, -2, 4, 12, 2, 2, 12, 4},
            {-4, 0, -2, 0, 12, 2, -2, 12, 5}};

    static final class Pose {
        float pitch;
        float swing;
        /** 0..1: Arme nach oben (zeigen im Liegen nach vorne). */
        float armRaise;
        /** 0..1: liegt auf dem Bauch, Kopf zeigt nach vorne. */
        float prone;
        /** Höhenfaktor, 1 = normal, klein = plattgedrückt. */
        float squash = 1f;
        /** Zittern in Skin-Pixeln. */
        float jitter;
        long seed;
        float scale = 1f;
        long timeBucket;
    }

    /** base = Füße, relativ zur Kamera. */
    static void draw(VertexConsumer buf, Matrix4f m, Vec3 base, float yawDeg, Pose p, int fill, int outline,
                     float fillAlpha, float lineAlpha) {
        double yaw = Math.toRadians(yawDeg);
        double cy = Math.cos(yaw), sy = Math.sin(yaw);
        double pa = p.prone * Math.PI / 2, cp = Math.cos(pa), sp = Math.sin(pa);
        double widen = 1.0 + (1.0 - p.squash) * 0.3;
        int partIdx = 0;
        for (double[] b : BOXES) {
            Vec3[] v = new Vec3[8];
            double jx = 0, jy = 0, jz = 0;
            if (p.jitter > 0f) {
                jx = FxGeom.hash(p.seed + p.timeBucket, partIdx * 3) * p.jitter;
                jy = FxGeom.hash(p.seed + p.timeBucket, partIdx * 3 + 1) * p.jitter;
                jz = FxGeom.hash(p.seed + p.timeBucket, partIdx * 3 + 2) * p.jitter;
            }
            int kind = (int) b[8];
            for (int i = 0; i < 8; i++) {
                double x = (i & 1) == 0 ? b[0] : b[3];
                double y = (i & 2) == 0 ? b[1] : b[4];
                double z = (i & 4) == 0 ? b[2] : b[5];
                double dx = x - b[6], dy = y - b[7], dz = z;
                double ox = x, oy = y, oz = z;
                if (kind == 1) { // Kopf nickt
                    double a = Math.toRadians(p.pitch);
                    ox = b[6] + dx;
                    oy = b[7] + dy * Math.cos(a) - dz * Math.sin(a);
                    oz = dy * Math.sin(a) + dz * Math.cos(a);
                } else if (kind >= 2) {
                    boolean arm = kind <= 3;
                    double side = (kind == 2 || kind == 4) ? 1 : -1;
                    double a = (arm ? -side : side) * p.swing * (arm ? 0.8 : 0.9);
                    if (arm) a += p.armRaise * Math.PI;
                    double y1 = dy * Math.cos(a) - dz * Math.sin(a);
                    double z1 = dy * Math.sin(a) + dz * Math.cos(a);
                    double x1 = dx;
                    if (arm && p.armRaise > 0f) { // leicht nach außen gespreizt
                        double phi = -side * p.armRaise * 0.22;
                        double x2 = x1 * Math.cos(phi) - y1 * Math.sin(phi);
                        double y2 = x1 * Math.sin(phi) + y1 * Math.cos(phi);
                        x1 = x2;
                        y1 = y2;
                    }
                    ox = b[6] + x1;
                    oy = b[7] + y1;
                    oz = z1;
                }
                ox += jx;
                oy += jy;
                oz += jz;
                if (p.prone > 0f) { // auf den Bauch legen: oben wird vorne
                    double ny = oy * cp - oz * sp + 4.0 * p.prone;
                    double nz = oy * sp + oz * cp;
                    oy = ny;
                    oz = nz;
                    ox *= widen;
                    oz *= widen;
                }
                oy *= p.squash;
                double wx = ox * S * p.scale, wy = oy * S * p.scale, wz = oz * S * p.scale;
                v[i] = base.add(wx * cy - wz * sy, wy, wx * sy + wz * cy);
            }
            if (fill >= 0 && fillAlpha > 0.003f) {
                int[][] faces = {{0, 2, 6, 4}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 1, 3, 2}, {4, 5, 7, 6}};
                Vec3 center = Vec3.ZERO;
                for (Vec3 c : v) center = center.add(c);
                center = center.scale(1.0 / 8);
                for (int[] f : faces) {
                    Vec3 fc = v[f[0]].add(v[f[1]]).add(v[f[2]]).add(v[f[3]]).scale(0.25);
                    Vec3 n = v[f[1]].subtract(v[f[0]]).cross(v[f[3]].subtract(v[f[0]]));
                    if (n.lengthSqr() < 1e-12) continue;
                    n = n.normalize();
                    if (n.dot(fc.subtract(center)) < 0) n = n.scale(-1);
                    float light = (float) Math.max(0.4, Math.min(1.0, 0.65 + 0.35 * n.y + 0.1 * n.x));
                    int col = FxGeom.shade(fill, light);
                    for (int k = 0; k < 4; k++) FxGeom.v(buf, m, v[f[k]].x, v[f[k]].y, v[f[k]].z, col, fillAlpha);
                    for (int k = 3; k >= 0; k--) FxGeom.v(buf, m, v[f[k]].x, v[f[k]].y, v[f[k]].z, col, fillAlpha);
                }
            }
            if (outline >= 0 && lineAlpha > 0.003f) {
                for (int i = 0; i < 8; i++) {
                    for (int bit = 1; bit <= 4; bit <<= 1) {
                        if ((i & bit) == 0) FxGeom.beam(buf, m, v[i], v[i | bit], 0.011f * p.scale, outline, lineAlpha);
                    }
                }
            }
            partIdx++;
        }
    }
}
