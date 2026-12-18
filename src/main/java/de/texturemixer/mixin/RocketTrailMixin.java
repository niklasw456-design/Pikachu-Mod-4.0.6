package de.texturemixer.mixin;

import de.texturemixer.RocketFx;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Blendet die Funkenspur fliegender Raketen aus (nur auf deinem Bildschirm). */
@Mixin(FireworkRocketEntity.class)
public class RocketTrailMixin {
    @Redirect(method = "tick", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private void texturemixer$trail(Level level, ParticleOptions particle,
                                    double x, double y, double z, double dx, double dy, double dz) {
        if (!RocketFx.hideTrail) level.addParticle(particle, x, y, z, dx, dy, dz);
    }
}
