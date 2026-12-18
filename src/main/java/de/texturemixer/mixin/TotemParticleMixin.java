package de.texturemixer.mixin;

import de.texturemixer.MixerConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TotemParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Eigene Farbe für die Partikel beim Totem-Pop (Einstellung im Reiter "Pop Chams"). */
@Mixin(TotemParticle.class)
public abstract class TotemParticleMixin {
    @Inject(method = "<init>(Lnet/minecraft/client/multiplayer/ClientLevel;DDDDDDLnet/minecraft/client/particle/SpriteSet;)V",
            at = @At("TAIL"), require = 0)
    private void texturemixer$color(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                                    SpriteSet sprites, CallbackInfo ci) {
        int rgb = MixerConfig.get().totemParticleColor;
        if (rgb < 0) return;
        float shade = 0.8f + level.getRandom().nextFloat() * 0.2f; // leichte Helligkeitsunterschiede wie im Original
        try {
            if (R == null) {
                R = Particle.class.getDeclaredField("rCol");
                G = Particle.class.getDeclaredField("gCol");
                B = Particle.class.getDeclaredField("bCol");
                R.setAccessible(true);
                G.setAccessible(true);
                B.setAccessible(true);
            }
            Object self = this;
            R.setFloat(self, ((rgb >> 16) & 255) / 255f * shade);
            G.setFloat(self, ((rgb >> 8) & 255) / 255f * shade);
            B.setFloat(self, (rgb & 255) / 255f * shade);
        } catch (Throwable ignored) {
            // Feldnamen anders als erwartet: Partikel behalten ihre normale Farbe
        }
    }

    private static java.lang.reflect.Field R, G, B;
}
