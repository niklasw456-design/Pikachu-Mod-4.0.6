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
 * Vier weitere Kill-Effekte, alle weich und leuchtend gezeichnet: Black Hole (Sog mit Akkretionsscheibe), Soul Rise
 * (die Seele steigt als Geist auf), Glitch (Farbversatz, Schnipsel, Zusammenfall) und Freeze (Eis, dann Zersplittern).
 */
public final class Extra {
    private Extra() {}

    public static final int HOLE = 0, SOUL = 1, GLITCH = 2, FREEZE = 3;

    private static final List<Inst> LIST = new ArrayList<>();

    private static final class Inst {
        final int kind;
        final Vec3 ground;
        final float yaw, secs, size;
        final long start, seed;
        final int color, volume;
        boolean s1, s2, s3;

        Inst(int kind, Vec3 ground, float yaw) {
            this.kind = kind;
            this.ground = ground;
            this.yaw = yaw;
            this.start = System.currentTimeMillis();
            this.seed = System.nanoTime();
            switch (kind) {
                case HOLE -> { secs = Math.max(1.5f, KillFx.holeSeconds); size = Math.max(0.4f, KillFx.holeSize); color = KillFx.holeColor; volume = KillFx.holeVolume; }
                case SOUL -> { secs = Math.max(1.5f, KillFx.soulSeconds); size = Math.max(0.4f, KillFx.soulSize); color = KillFx.soulColor; volume = KillFx.soulVolume; }
                case GLITCH -> { secs = Math.max(1f, KillFx.glitchSeconds); size = Math.max(0.4f, KillFx.glitchSize); color = KillFx.glitchColor; volume = KillFx.glitchVolume; }
                default -> { secs = Math.max(1.5f, KillFx.freezeSeconds); size = Math.max(0.4f, KillFx.freezeSize); color = KillFx.freezeColor; volume = KillFx.freezeVolume; }
            }
        }
    }

    public static void add(int kind, Vec3 ground, float yaw) {
        LIST.add(new Inst(kind, ground, yaw));
        while (LIST.size() > 8) LIST.remove(0);
    }

    public static void clear() {
        LIST.clear();
    }

    public static void render(LevelRenderContext ctx) {
        if (LIST.isEmpty()) return;
        long now = System.currentTimeMillis();
        LIST.removeIf(p -> now - p.start >= (long) (p.secs * 1000));
        if (LIST.isEmpty()) return;
        Vec3 cam = ctx.levelState().cameraRenderState.pos;
        for (Inst p : LIST) {
            sounds(p, (now - p.start) / (p.secs * 1000f));
            final Vec3 base = p.ground.subtract(cam);
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.lightning(),
                    (pose, buf) -> draw(buf, pose.pose(), p, base, now));
        }
    }

    private static void sounds(Inst p, float u) {
        Vec3 at = p.ground.add(0, 1, 0);
        switch (p.kind) {
            case HOLE -> {
                if (!p.s1) { p.s1 = true; FxGeom.sound(SoundEvents.PORTAL_AMBIENT, at, p.volume, 0.5f); }
                if (!p.s2 && u > 0.45f) { p.s2 = true; FxGeom.sound(SoundEvents.BEACON_DEACTIVATE, at, p.volume, 0.5f); }
                if (!p.s3 && u > 0.9f) { p.s3 = true; FxGeom.sound(SoundEvents.ENDERMAN_TELEPORT, at, p.volume, 0.5f); }
            }
            case SOUL -> {
                if (!p.s1) { p.s1 = true; FxGeom.sound(SoundEvents.AMETHYST_BLOCK_CHIME, at, p.volume, 1.3f); FxGeom.sound(SoundEvents.BEACON_ACTIVATE, at, p.volume * 6 / 10, 1.6f); }
                if (!p.s2 && u > 0.7f) { p.s2 = true; FxGeom.sound(SoundEvents.AMETHYST_BLOCK_CHIME, at, p.volume, 2.0f); }
            }
            case GLITCH -> {
                if (!p.s1) { p.s1 = true; FxGeom.sound(SoundEvents.ENDERMAN_TELEPORT, at, p.volume, 2.0f); }
                if (!p.s2 && u > 0.35f) { p.s2 = true; FxGeom.sound(SoundEvents.ENDERMAN_TELEPORT, at, p.volume, 1.7f); }
                if (!p.s3 && u > 0.7f) { p.s3 = true; FxGeom.sound(SoundEvents.GLASS_BREAK, at, p.volume, 2.0f); }
            }
            default -> {
                if (!p.s1) { p.s1 = true; FxGeom.sound(SoundEvents.AMETHYST_BLOCK_CHIME, at, p.volume, 0.6f); }
                if (!p.s2 && u > 0.55f) { p.s2 = true; FxGeom.sound(SoundEvents.GLASS_BREAK, at, p.volume, 0.9f); }
            }
        }
    }

    private static void draw(VertexConsumer b, Matrix4f m, Inst p, Vec3 base, long now) {
        float secs = (now - p.start) / 1000f;
        float u = secs / p.secs;
        switch (p.kind) {
            case HOLE -> hole(b, m, p, base, secs, u);
            case SOUL -> soul(b, m, p, base, secs, u);
            case GLITCH -> glitch(b, m, p, base, secs, u);
            default -> freeze(b, m, p, base, secs, u);
        }
    }

    // ------------------------------------------------------------------ Black Hole

    private static void hole(VertexConsumer b, Matrix4f m, Inst p, Vec3 base, float secs, float u) {
        float grow = FxGeom.smooth(0f, 0.2f, u), collapse = FxGeom.smooth(0.82f, 0.94f, u);
        float R = p.size * 0.9f * grow * (1f - collapse);
        double cx = base.x, cy = base.y + 1.2, cz = base.z;
        int hot = 0xFFE9B0, c = p.color, edge = FxGeom.mix(c, 0x1A0036, 0.5f);
        if (R > 0.03f) {
            // geneigte, drehende Akkretionsscheibe: innen heiß und weiß, außen in der Farbe, mit Spiralarmen
            double a = secs * 0.35, tilt = 0.62;
            double[] e1 = {Math.cos(a), 0, Math.sin(a)};
            double[] w = {-Math.sin(a), 0, Math.cos(a)};
            double[] e2 = {w[0] * Math.cos(tilt), Math.sin(tilt), w[2] * Math.cos(tilt)};
            int bins = 12, segs = 72;
            for (int i = 0; i < bins; i++) {
                double r0 = R * (0.62 + 1.9 * i / bins), r1 = R * (0.62 + 1.9 * (i + 1) / bins);
                float t = (float) i / bins;
                int col = FxGeom.mix(hot, FxGeom.mix(c, edge, t), Math.min(1f, t * 1.6f));
                float base0 = (1f - t * 0.75f) * 0.8f;
                for (int j = 0; j < segs; j++) {
                    double a1 = Math.PI * 2 * j / segs, a2 = Math.PI * 2 * (j + 1) / segs;
                    float arm = 0.55f + 0.45f * (float) Math.sin(3 * a1 - secs * (5.0 - 3.0 * t) + t * 9);
                    float al = base0 * arm * grow * (1f - collapse);
                    FxGeom.quad(b, m, col,
                            FxGeom.pt(cx, cy, cz, e1, e2, Math.cos(a1) * r0, Math.sin(a1) * r0),
                            FxGeom.pt(cx, cy, cz, e1, e2, Math.cos(a1) * r1, Math.sin(a1) * r1),
                            FxGeom.pt(cx, cy, cz, e1, e2, Math.cos(a2) * r1, Math.sin(a2) * r1),
                            FxGeom.pt(cx, cy, cz, e1, e2, Math.cos(a2) * r0, Math.sin(a2) * r0), al, al * 0.8f, al * 0.8f, al);
                }
            }
            // Photonenring: immer zur Kamera gedreht, wie das gebogene Licht hinter dem Loch
            Vec3 dir = new Vec3(cx, cy, cz).normalize();
            Vec3 right = dir.cross(new Vec3(0, 1, 0));
            right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
            Vec3 up = right.cross(dir).normalize();
            double[] r = {right.x, right.y, right.z}, uu = {up.x, up.y, up.z};
            FxGeom.ring(b, m, cx, cy, cz, r, uu, R * 0.56, R * 0.66, 0.95f * grow, 0.9f * grow, 0xFFFFFF, 56);
            FxGeom.ring(b, m, cx, cy, cz, r, uu, R * 0.66, R * 1.15, 0.5f * grow, 0f, hot, 56);
            FxGeom.ring(b, m, cx, cy, cz, r, uu, R * 0.3, R * 0.56, 0f, 0.35f * grow, c, 56);
        }
        // Teilchen werden spiralförmig eingesogen
        Quaternionf q = new Quaternionf();
        for (int i = 0; i < 110; i++) {
            float ph = (secs * (0.28f + 0.2f * FxGeom.hash01(p.seed, i)) + FxGeom.hash01(p.seed, i + 50)) % 1f;
            double ang = FxGeom.hash(p.seed, i + 60) * Math.PI + ph * 8.0 + secs * 1.2;
            double rad = p.size * (3.4 * Math.pow(1f - ph, 1.4) + 0.12);
            double y = cy + FxGeom.hash(p.seed, i + 70) * 0.9 * (1f - ph);
            float al = Math.min(1f, ph * 6f) * (1f - collapse) * Math.min(1f, u * 5f);
            q.identity().rotateY(secs * 3f + i).rotateX(secs * 2f);
            FxGeom.cube(b, m, (float) (cx + Math.cos(ang) * rad), (float) y, (float) (cz + Math.sin(ang) * rad),
                    0.025f + 0.02f * FxGeom.hash01(p.seed, i + 80), q, i % 3 == 0 ? hot : FxGeom.mix(c, 0xFFFFFF, 0.35f), al * 0.9f);
        }
        // Der Spieler wird langgezogen und hineingezogen
        float pull = FxGeom.smooth(0.08f, 0.7f, u);
        if (pull < 0.999f) {
            FxFigure.Pose pose = new FxFigure.Pose();
            pose.scale = 1f - 0.96f * pull;
            pose.squash = 1f + 0.9f * pull;
            pose.swing = (float) Math.sin(secs * 8) * 0.5f * pull;
            Vec3 target = new Vec3(cx, cy - 0.5 * pose.scale, cz);
            Vec3 at = base.add(target.subtract(base).scale(pull));
            FxFigure.draw(b, m, at, p.yaw + secs * 420f * pull, pose, FxGeom.mix(c, 0xFFFFFF, 0.3f), FxGeom.mix(hot, 0xFFFFFF, 0.3f),
                    0.55f * (1f - pull * 0.6f), 0.9f * (1f - pull * 0.4f));
        }
        // Zum Schluss: Druckwelle
        if (u > 0.9f) {
            float k = (u - 0.9f) / 0.1f;
            double[] ex = {1, 0, 0}, ez = {0, 0, 1};
            double rr = p.size * (0.5 + 3.2 * k);
            FxGeom.ring(b, m, cx, cy, cz, ex, ez, rr * 0.9, rr, 0f, 0.9f * (1f - k), 0xFFFFFF, 56);
            FxGeom.ring(b, m, cx, cy, cz, ex, ez, rr * 0.6, rr * 0.9, 0f, 0.5f * (1f - k), c, 56);
        }
    }

    // ------------------------------------------------------------------ Soul Rise

    private static void soul(VertexConsumer b, Matrix4f m, Inst p, Vec3 base, float secs, float u) {
        int c = p.color, light = FxGeom.mix(c, 0xFFFFFF, 0.55f);
        float rise = FxGeom.smooth(0.08f, 1f, u);
        double h = rise * 4.5 * p.size;
        float fade = 1f - FxGeom.smooth(0.62f, 0.98f, u);
        float appear = FxGeom.smooth(0f, 0.08f, u);
        // Lichtsäule und Bodenring
        FxGeom.wall(b, m, base.x, base.y, base.z, 0.5 * p.size, 6.0 * p.size, 0.22f * fade * appear, 0f, c, 28, 0, Math.PI * 2);
        FxGeom.band(b, m, base.x, base.y + 0.02, base.z, 0.2 * p.size, (0.5 + 1.2 * rise) * p.size, 0.55f * fade, 0f, c, 48, 0, Math.PI * 2);
        // Wirbelnde Bänder um die aufsteigende Seele
        for (int k = 0; k < 6; k++) {
            int n = 40;
            double[][] pts = new double[n][];
            for (int i = 0; i < n; i++) {
                double t = (double) i / (n - 1);
                double ang = t * 7.0 + secs * 2.2 + k * Math.PI * 2 / 6;
                double rad = (0.55 - 0.3 * t) * p.size * (0.4 + 0.6 * appear);
                pts[i] = new double[] {base.x + Math.cos(ang) * rad, base.y + 0.1 + t * (h + 1.2 * p.size), base.z + Math.sin(ang) * rad};
            }
            for (int i = 0; i < n - 1; i++) {
                float a1 = (1f - (float) i / n) * 0.8f * fade, a2 = (1f - (float) (i + 1) / n) * 0.8f * fade;
                double wd = 0.04;
                FxGeom.quad(b, m, k % 2 == 0 ? light : c,
                        new double[] {pts[i][0] - wd, pts[i][1], pts[i][2]}, new double[] {pts[i][0] + wd, pts[i][1], pts[i][2]},
                        new double[] {pts[i + 1][0] + wd, pts[i + 1][1], pts[i + 1][2]}, new double[] {pts[i + 1][0] - wd, pts[i + 1][1], pts[i + 1][2]},
                        a1, a1, a2, a2);
            }
        }
        // Lichtkugeln, die mit nach oben treiben
        Quaternionf q = new Quaternionf();
        for (int i = 0; i < 36; i++) {
            float ph = (secs * (0.16f + 0.12f * FxGeom.hash01(p.seed, i)) + FxGeom.hash01(p.seed, i + 40)) % 1f;
            double ang = FxGeom.hash(p.seed, i + 20) * Math.PI + secs * 0.8;
            double rad = (0.3 + 0.7 * FxGeom.hash01(p.seed, i + 30)) * p.size;
            q.identity().rotateY(secs * 2 + i).rotateZ(secs + i);
            FxGeom.cube(b, m, (float) (base.x + Math.cos(ang) * rad), (float) (base.y + ph * (h + 2.0)), (float) (base.z + Math.sin(ang) * rad),
                    0.025f + 0.02f * FxGeom.hash01(p.seed, i + 5), q, light, (1f - ph) * fade * appear);
        }
        // Der Geist: durchscheinend, in die Länge gezogen, schwebt nach oben
        FxFigure.Pose pose = new FxFigure.Pose();
        pose.scale = p.size * (1f - 0.1f * rise);
        pose.squash = 1f + 0.55f * rise;
        pose.swing = (float) Math.sin(secs * 2.2) * 0.15f;
        pose.armRaise = 0.0f;
        FxFigure.draw(b, m, base.add(0, h, 0), p.yaw + secs * 50f, pose, light, FxGeom.mix(c, 0xFFFFFF, 0.8f), 0.45f * fade, 0.9f * fade);
        // Zum Schluss ein Funkenregen an der Spitze
        if (u > 0.7f) {
            float k = (u - 0.7f) / 0.3f;
            for (int i = 0; i < 40; i++) {
                double ang = FxGeom.hash(p.seed, i + 200) * Math.PI;
                double up = 0.3 + FxGeom.hash01(p.seed, i + 210);
                double spd = 1.2 + FxGeom.hash01(p.seed, i + 220) * 1.5;
                q.identity().rotateY(i + secs * 3).rotateX(i);
                FxGeom.cube(b, m, (float) (base.x + Math.cos(ang) * spd * k), (float) (base.y + h + 1.0 + up * k - k * k * 0.8),
                        (float) (base.z + Math.sin(ang) * spd * k), 0.02f, q, i % 2 == 0 ? 0xFFFFFF : light, (1f - k) * 0.9f);
            }
        }
    }

    // ------------------------------------------------------------------ Glitch

    private static void glitch(VertexConsumer b, Matrix4f m, Inst p, Vec3 base, float secs, float u) {
        long tb = (long) (secs * 14);
        float intensity = 0.35f + 0.65f * FxGeom.smooth(0f, 0.6f, u);
        float collapse = FxGeom.smooth(0.62f, 0.88f, u);
        float out = 1f - FxGeom.smooth(0.88f, 1f, u);
        int c1 = 0xFF2A6E, c2 = 0x22F2FF, c3 = p.color;
        int[] cols = {c1, c2, c3};
        for (int k = 0; k < 3; k++) {
            FxFigure.Pose pose = new FxFigure.Pose();
            pose.scale = p.size;
            pose.seed = p.seed + k;
            pose.timeBucket = tb;
            pose.jitter = (2f + 8f * intensity) * (FxGeom.hash01(p.seed + tb, 7 + k) > 0.55f ? 1f : 0.3f);
            pose.squash = Math.max(0.03f, 1f - 0.97f * collapse);
            double dx = FxGeom.hash(p.seed + tb, 20 + k) * 0.28 * intensity * (1f + 2f * collapse);
            double dz = FxGeom.hash(p.seed + tb, 30 + k) * 0.1 * intensity;
            Vec3 at = base.add(dx, 0, dz);
            FxFigure.draw(b, m, at, p.yaw, pose, cols[k], FxGeom.mix(cols[k], 0xFFFFFF, 0.5f), 0.34f * out, 0.8f * out);
        }
        // Datenschnipsel: schmale helle Platten, die seitlich versetzt schweben
        Quaternionf q = new Quaternionf();
        int slabs = 14;
        for (int i = 0; i < slabs; i++) {
            if (FxGeom.hash01(p.seed + tb, 40 + i) < 0.35f) continue;
            double y = base.y + FxGeom.hash01(p.seed + tb, 50 + i) * 1.9 * p.size;
            double x = base.x + FxGeom.hash(p.seed + tb, 60 + i) * 0.75 * p.size;
            double z = base.z + FxGeom.hash(p.seed + tb, 70 + i) * 0.3;
            float wdt = 0.1f + 0.28f * FxGeom.hash01(p.seed + tb, 80 + i);
            q.identity();
            FxGeom.box(b, m, (float) x, (float) y, (float) z, wdt, 0.012f, 0.06f, q, i % 3 == 0 ? 0xFFFFFF : cols[i % 3], 0.85f * out * intensity);
        }
        // Abtastlinie läuft über den Körper
        double sweep = (secs * 1.8) % 1.0;
        FxGeom.band(b, m, base.x, base.y + sweep * 2.0 * p.size, base.z, 0.45 * p.size, 0.48 * p.size, 0.9f * out, 0.9f * out, 0xFFFFFF, 40, 0, Math.PI * 2);
        FxGeom.band(b, m, base.x, base.y + sweep * 2.0 * p.size, base.z, 0.30 * p.size, 0.45 * p.size, 0f, 0.35f * out, c2, 40, 0, Math.PI * 2);
        // Ende: dünne Splitter schießen weg
        if (u > 0.7f) {
            float k = (u - 0.7f) / 0.3f;
            for (int i = 0; i < 46; i++) {
                double ang = FxGeom.hash(p.seed, i + 300) * Math.PI;
                double spd = 0.8 + FxGeom.hash01(p.seed, i + 310) * 2.2;
                double hh = base.y + 0.9 * p.size + FxGeom.hash(p.seed, i + 320) * 0.7 * p.size;
                q.identity().rotateY((float) ang);
                FxGeom.box(b, m, (float) (base.x + Math.cos(ang) * spd * k), (float) hh, (float) (base.z + Math.sin(ang) * spd * k),
                        0.16f, 0.01f, 0.012f, q, i % 2 == 0 ? c2 : c1, (1f - k) * 0.9f);
            }
        }
    }

    // ------------------------------------------------------------------ Freeze

    private static void freeze(VertexConsumer b, Matrix4f m, Inst p, Vec3 base, float secs, float u) {
        int ice = p.color, white = FxGeom.mix(ice, 0xFFFFFF, 0.7f);
        float form = FxGeom.smooth(0.02f, 0.22f, u);
        boolean broken = u >= 0.55f;
        float fadeAll = 1f - FxGeom.smooth(0.8f, 1f, u);
        // Frost am Boden wächst nach außen
        double fr = (0.4 + 1.3 * form) * p.size;
        FxGeom.band(b, m, base.x, base.y + 0.02, base.z, 0, fr, 0.5f * fadeAll, 0.12f * fadeAll, ice, 56, 0, Math.PI * 2);
        FxGeom.band(b, m, base.x, base.y + 0.025, base.z, fr * 0.97, fr * 1.04, 0.95f * fadeAll, 0.95f * fadeAll, white, 56, 0, Math.PI * 2);
        // Eiszacken: vierseitige Spitzen am Boden
        for (int i = 0; i < 18; i++) {
            double ang = Math.PI * 2 * i / 18 + FxGeom.hash(p.seed, i) * 0.2;
            double rad = (0.45 + 0.9 * FxGeom.hash01(p.seed, i + 40)) * p.size;
            double hgt = (0.45 + 1.15 * FxGeom.hash01(p.seed, i + 80)) * p.size * form;
            double bw = 0.11 * p.size;
            double x = base.x + Math.cos(ang) * rad, z = base.z + Math.sin(ang) * rad;
            double[] tip = {x + Math.cos(ang) * 0.05, base.y + hgt, z + Math.sin(ang) * 0.05};
            double[][] bs = {{x - bw, base.y, z - bw}, {x + bw, base.y, z - bw}, {x + bw, base.y, z + bw}, {x - bw, base.y, z + bw}};
            for (int f = 0; f < 4; f++) {
                int col = f % 2 == 0 ? white : ice;
                FxGeom.quad(b, m, col, bs[f], bs[(f + 1) % 4], tip, tip, 0.75f * fadeAll, 0.75f * fadeAll, 0.25f * fadeAll, 0.25f * fadeAll);
            }
        }
        if (!broken) {
            // Die eingefrorene Figur steht still, mit weißem Rand
            FxFigure.Pose pose = new FxFigure.Pose();
            pose.scale = p.size;
            pose.jitter = u > 0.4f ? 0.4f * (u - 0.4f) / 0.15f : 0f;
            pose.seed = p.seed;
            pose.timeBucket = (long) (secs * 30);
            FxFigure.draw(b, m, base, p.yaw, pose, FxGeom.mix(ice, white, FxGeom.smooth(0.05f, 0.3f, u)), white, 0.5f, 0.95f);
            // Glitzer um den Körper
            Quaternionf q = new Quaternionf();
            for (int i = 0; i < 20; i++) {
                double ang = FxGeom.hash(p.seed, i + 400) * Math.PI + secs * 0.5;
                float tw = 0.5f + 0.5f * (float) Math.sin(secs * 4 + i * 3);
                q.identity().rotateY(i + secs).rotateX(secs * 1.3f);
                FxGeom.cube(b, m, (float) (base.x + Math.cos(ang) * 0.6 * p.size), (float) (base.y + FxGeom.hash01(p.seed, i + 410) * 2.0 * p.size),
                        (float) (base.z + Math.sin(ang) * 0.6 * p.size), 0.02f, q, 0xFFFFFF, tw * 0.9f * form);
            }
        } else {
            // Zersplittern: Eisscherben fliegen auseinander, fallen und drehen sich
            float k = (u - 0.55f) / 0.45f;
            float t = k * 1.6f;
            Quaternionf q = new Quaternionf();
            for (int i = 0; i < 90; i++) {
                double ang = FxGeom.hash(p.seed, i + 500) * Math.PI;
                double spd = 0.8 + FxGeom.hash01(p.seed, i + 510) * 2.4;
                double up = 1.0 + FxGeom.hash01(p.seed, i + 520) * 2.4;
                double y0 = base.y + 0.2 + FxGeom.hash01(p.seed, i + 530) * 1.7 * p.size;
                double y = Math.max(base.y + 0.03, y0 + up * t - 4.2 * t * t);
                q.identity().rotateY((float) ang + secs * 2f * FxGeom.hash(p.seed, i + 540)).rotateX(secs * 3f * FxGeom.hash(p.seed, i + 550)).rotateZ(i);
                float sz = 0.035f + 0.07f * FxGeom.hash01(p.seed, i + 560);
                FxGeom.box(b, m, (float) (base.x + Math.cos(ang) * spd * t * 0.6), (float) y, (float) (base.z + Math.sin(ang) * spd * t * 0.6),
                        sz, sz * 0.4f, sz * 0.7f, q, i % 3 == 0 ? 0xFFFFFF : ice, (1f - k * 0.9f) * 0.9f);
            }
            if (k < 0.25f) {
                double[] ex = {1, 0, 0}, ez = {0, 0, 1};
                double rr = p.size * (0.5 + 3.0 * k / 0.25);
                FxGeom.ring(b, m, base.x, base.y + 1.0, base.z, ex, ez, rr * 0.92, rr, 0f, 0.9f * (1f - k / 0.25f), 0xFFFFFF, 48);
            }
        }
    }
}
