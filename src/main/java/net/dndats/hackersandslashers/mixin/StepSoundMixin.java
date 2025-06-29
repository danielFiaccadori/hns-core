package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Entity.class)
public abstract class StepSoundMixin {

    @Redirect(method = "playStepSound(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;playSound(Lnet/minecraft/sounds/SoundEvent;FF)V"))
    private void HnS$modifyStepSound(Entity entityInstance, SoundEvent sound, float volume, float pitch) {

        if (!(entityInstance instanceof Player player)) {
            entityInstance.playSound(sound, volume, pitch);
            return;
        }

        float finalVolume;

        if (player.isCrouching()) {
            finalVolume = 0.1f;
        } else {
            float newVolume = player.isSprinting() ? 0.5f : 0.2f;

            newVolume *= StealthHelper.getArmorSound(player);

            if (StealthHelper.hasMuffledMovement(player)) {
                newVolume *= 0.5f;
            }
            finalVolume = Mth.clamp(newVolume, 0.0f, 1.0f);
        }

        entityInstance.playSound(sound, finalVolume, pitch);
    }

}
