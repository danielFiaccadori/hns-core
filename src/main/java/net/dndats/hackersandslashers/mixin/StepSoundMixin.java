package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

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
            float newVolume = player.isSprinting() ? 0.5f : 0.25f;

            newVolume *= StealthHelper.getArmorSoundWeightMultiplier(player);

            if (StealthHelper.hasMuffledMovement(player)) {
                newVolume *= 0.5f;
            }
            finalVolume = Mth.clamp(newVolume, 0.0f, 1.0f);
        }

        entityInstance.playSound(sound, finalVolume, pitch);
    }

    @Inject(method = "playStepSound(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
            at = @At("TAIL"))
    private void HnS$addArmorOverlaySound(BlockPos pos, BlockState state, CallbackInfo ci) {
        Entity entityInstance = (Entity) (Object) this;

        if (entityInstance instanceof Player player) {

            Optional<Holder<SoundEvent>> armorSoundHolder = StealthHelper.getProminentArmorSound(player);

            if (armorSoundHolder.isPresent()) {
                float volume = StealthHelper.getArmorSoundWeightProduced(player);
                float pitch = 1.0f + (player.getRandom().nextFloat() - 0.5f) * 0.2f;

                player.playSound(armorSoundHolder.get().value(), volume, pitch);
            }
        }
    }

}
