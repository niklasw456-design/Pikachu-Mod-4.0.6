package de.texturemixer.mixin;

import de.texturemixer.NameIcon;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Haengt das Icon an den Nametag. Bewusst an EntityRenderer (nicht den Spieler-Renderer): dessen Signatur
 * ist wegen der Generics (Entity / EntityRenderState) stabil.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V",
            at = @At("TAIL"))
    private void texturemixer$nameIcon(Entity entity, EntityRenderState state, float partialTick, CallbackInfo ci) {
        if (entity instanceof Player player && state.nameTag != null) {
            state.nameTag = NameIcon.decorate(state.nameTag, player.getUUID(), player.getScoreboardName());
        }
    }
}
