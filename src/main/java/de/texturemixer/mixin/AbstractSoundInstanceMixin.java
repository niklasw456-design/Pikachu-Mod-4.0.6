package de.texturemixer.mixin;

import de.texturemixer.SoundVolumes;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;

/**
 * Rechnet die eingestellte Lautstärke (Fuchs-Sounds) auf den abgespielten Sound. Der Sound-Name wird per Reflection
 * aus dem Identifier-Feld gelesen, damit die Mod nicht an einem Methodennamen scheitert, der sich zwischen
 * Minecraft-Versionen ändert (ein fehlendes @Shadow hat das Spiel zum Absturz gebracht).
 */
@Mixin(AbstractSoundInstance.class)
public abstract class AbstractSoundInstanceMixin {
    private static Field texturemixer$field;
    private static boolean texturemixer$searched;

    @Inject(method = "getVolume", at = @At("RETURN"), cancellable = true, require = 0)
    private void texturemixer$volume(CallbackInfoReturnable<Float> cir) {
        if (!SoundVolumes.any()) return; // Normalfall: nichts verändert, also kein Aufwand pro Sound
        try {
            if (!texturemixer$searched) {
                texturemixer$searched = true;
                for (Class<?> k = AbstractSoundInstance.class; k != null && texturemixer$field == null; k = k.getSuperclass()) {
                    for (Field f : k.getDeclaredFields()) {
                        if (f.getType() == Identifier.class && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                            f.setAccessible(true);
                            texturemixer$field = f;
                            break;
                        }
                    }
                }
            }
            if (texturemixer$field == null) return;
            Float factor = SoundVolumes.factor((Identifier) texturemixer$field.get(this));
            if (factor != null) cir.setReturnValue(cir.getReturnValue() * factor);
        } catch (Throwable ignored) {
        }
    }
}
