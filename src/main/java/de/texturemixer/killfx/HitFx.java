package de.texturemixer.killfx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Treffer-Effekt: bei jedem Treffer sprühen leuchtende Funken (als weiche Lichtstriche mit Schweif) aus der Trefferstelle,
 * dazu ein Energiering, der zur Kamera zeigt, und ein kurzes Aufblitzen. Alles additiv, ohne sichtbare Pixel.
 */
public final class HitFx {
    private HitFx() {}

    private static final List<Burst> LIST = new ArrayList<>();

    private static final class Burst {
        final Vec3 pos;
        final long start, seed;
        final boolean crit;

        Burst(Vec3 pos, boolean crit) {
            this.pos = pos;
            this.crit = crit;
            this.start = System.currentTimeMillis();
            this.seed = System.nanoTime();
        }
    }

    /** Wird vom Netzwerk-Hook gerufen, wenn ein Lebewesen den Treffer-Event bekommt (Event 2). */
    public static void hit(LivingEntity e) {
        hit(e, false);
    }

    /** Kritischer Treffer (Animations-Paket 4 oder 5): zusätzlicher, stärkerer Funkenausbruch. */
    public static void crit(LivingEntity e) {
        if (KillFx.hitCrit) hit(e, true);
    }

    private static void hit(LivingEntity e, boolean crit) {
        if (!KillFx.hitEnabled) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || e == mc.player) return;
        if (KillFx.hitOwnOnly) {
            boolean mine = mc.hitResult instanceof EntityHitResult r && r.getEntity() == e;
            if (!mine || mc.player.distanceTo(e) > 7f) return;
        } else if (mc.player.distanceTo(e) > 48f) {
            return;
        }
        Vec3 p = e.position().add(0, e.getBbHeight() * 0.62, 0);
        Vec3 toMe = mc.player.getEyePosition().subtract(p);
        if (toMe.lengthSqr() > 1e-4) p = p.add(toMe.normalize().scale(e.getBbWidth() * 0.45));
        add(p, crit);
    }

    public static void add(Vec3 pos) {
        add(pos, false);
    }

    public static void add(Vec3 pos, boolean crit) {
        LIST.add(new Burst(pos, crit));
        while (LIST.size() > 28) LIST.remove(0);
    }

    public static void clear() {
        LIST.clear();
    }

    public static void render(LevelRenderContext ctx) {
        if (LIST.isEmpty()) return;
        long now = System.currentTimeMillis();
        long life = (long) (Math.max(0.2f, KillFx.hitSeconds) * 1000);
        LIST.removeIf(b -> now - b.start >= life);
        if (LIST.isEmpty()) return;
        Vec3 cam = ctx.levelState().cameraRenderState.pos;
        for (Burst b : LIST) {
            final Vec3 base = b.pos.subtract(cam);
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.lightning(),
                    (pose, buf) -> draw(buf, pose.pose(), b, base, now));
        }
    }

    private static int hue(float h) {
        h = h - (float) Math.floor(h);
        float r = Math.max(0f, Math.min(1f, Math.abs(h * 6f - 3f) - 1f));
        float g = Math.max(0f, Math.min(1f, 2f - Math.abs(h * 6f - 2f)));
        float b = Math.max(0f, Math.min(1f, 2f - Math.abs(h * 6f - 4f)));
        return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }

    private static void draw(VertexConsumer buf, Matrix4f m, Burst b, Vec3 base, long now) {
        float life = Math.max(0.2f, KillFx.hitSeconds);
        float t = (now - b.start) / 1000f;
        float u = t / life;
        float size = Math.max(0.2f, KillFx.hitSize) * (b.crit ? 1.35f : 1f);
        float bright = Math.max(0.2f, KillFx.hitBright);
        int n = Math.max(4, Math.min(80, KillFx.hitAmount));
        if (b.crit) n = Math.min(140, n * 2);
        final int baseCol = b.crit ? KillFx.hitCritColor : KillFx.hitColor;
        float tau = life * 0.35f;

        // Funken: Lichtstriche mit Schweif, bremsen ab und sinken leicht
        for (int i = 0; i < n; i++) {
            float x = FxGeom.hash(b.seed, i * 5), y = FxGeom.hash(b.seed, i * 5 + 1), z = FxGeom.hash(b.seed, i * 5 + 2);
            double len = Math.sqrt(x * x + y * y + z * z);
            if (len < 0.05) continue;
            x /= len; y /= len; z /= len;
            float speed = (2.2f + 3.6f * FxGeom.hash01(b.seed, i * 5 + 3)) * KillFx.hitSpeed * size * (b.crit ? 1.25f : 1f);
            float delay = 0.04f * FxGeom.hash01(b.seed, i * 5 + 4);
            float tt = t - delay;
            if (tt <= 0f) continue;
            float k = 1f - (float) Math.exp(-tt / tau);
            float k2 = 1f - (float) Math.exp(-Math.max(0f, tt - 0.05f) / tau);
            double d1 = speed * tau * k, d2 = speed * tau * k2;
            double g1 = 1.4 * tt * tt * 0.5, g2 = 1.4 * Math.max(0f, tt - 0.05f) * Math.max(0f, tt - 0.05f) * 0.5;
            Vec3 head = new Vec3(base.x + x * d1, base.y + y * d1 - g1, base.z + z * d1);
            Vec3 tail = new Vec3(base.x + x * d2, base.y + y * d2 - g2, base.z + z * d2);
            float fade = 1f - FxGeom.smooth(0.35f, 1f, u);
            if (fade <= 0.01f) continue;
            int col = KillFx.hitRainbow ? hue(FxGeom.hash01(b.seed, i * 5 + 4) + t * 0.6f) : baseCol;
            int core = FxGeom.mix(col, 0xFFFFFF, 0.55f);
            float w = 0.018f * size * (0.6f + 0.6f * FxGeom.hash01(b.seed, i * 5 + 3));
            FxGeom.beam(buf, m, tail, head, w * 3.2f, col, 0.22f * fade * bright);
            FxGeom.beam(buf, m, tail, head, w, core, 0.95f * fade * Math.min(1.4f, bright));
        }

        // Energiering, zur Kamera gedreht, plus Aufblitzen
        if (KillFx.hitRing) {
            double dl = base.length();
            if (dl > 1e-3) {
                double[] nrm = {-base.x / dl, -base.y / dl, -base.z / dl};
                double[] up = Math.abs(nrm[1]) > 0.95 ? new double[] {1, 0, 0} : new double[] {0, 1, 0};
                double[] e1 = {nrm[1] * up[2] - nrm[2] * up[1], nrm[2] * up[0] - nrm[0] * up[2], nrm[0] * up[1] - nrm[1] * up[0]};
                double l1 = Math.sqrt(e1[0] * e1[0] + e1[1] * e1[1] + e1[2] * e1[2]);
                e1[0] /= l1; e1[1] /= l1; e1[2] /= l1;
                double[] e2 = {nrm[1] * e1[2] - nrm[2] * e1[1], nrm[2] * e1[0] - nrm[0] * e1[2], nrm[0] * e1[1] - nrm[1] * e1[0]};
                float ru = Math.min(1f, t / (life * 0.55f));
                float ease = 1f - (1f - ru) * (1f - ru) * (1f - ru);
                double r = 0.15 * size + 0.75 * size * ease;
                float a = (1f - ru) * 0.9f * bright;
                int rc = KillFx.hitRainbow ? hue(t * 0.8f) : baseCol;
                if (a > 0.01f) {
                    FxGeom.ring(buf, m, base.x, base.y, base.z, e1, e2, r - 0.09 * size, r, 0f, a, rc, 48);
                    FxGeom.ring(buf, m, base.x, base.y, base.z, e1, e2, r, r + 0.025 * size, a, 0f, FxGeom.mix(rc, 0xFFFFFF, 0.5f), 48);
                }
                float fu = Math.min(1f, t / (life * 0.25f));
                if (fu < 1f) {
                    float fa = (1f - fu) * 0.8f * bright;
                    FxGeom.ring(buf, m, base.x, base.y, base.z, e1, e2, 0, 0.3 * size * (0.4 + fu), fa, 0f, 0xFFFFFF, 24);
                }
            }
        }
    }
}
