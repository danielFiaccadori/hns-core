package net.dndats.hackersandslashers.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.phys.Vec3;


@Mixin(value = Camera.class, priority = 2000)
public class CameraMixin {

    @Inject(method = "setup", at = @At("TAIL"))
    private void hackersandslashers$applyAnimationHeight(BlockGetter level, Entity entity, boolean thirdPerson, boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        if (!thirdPerson) {
            float yOffset = net.dndats.hackersandslashers.client.viewport.CameraEffects.getCurrentAnimYOffset();
            if (yOffset != 0f) {
                Camera camera = (Camera) (Object) this;
                Vec3 pos = camera.getPosition();
                // Move position strictly on global Y axis
                camera.setPosition(pos.x, pos.y + yOffset, pos.z);
            }
        }
    }
}
