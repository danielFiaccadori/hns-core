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
            float zOffsetLocal = net.dndats.hackersandslashers.client.viewport.CameraEffects.getCurrentAnimZOffset();
            
            if (yOffset != 0f || zOffsetLocal != 0f) {
                Camera camera = (Camera) (Object) this;
                Vec3 pos = camera.getPosition();
                
                float yawRad = camera.getYRot() * ((float)Math.PI / 180f);
                
                // Em Minecraft, Z positivo é sul. Quando o jogador olha para o sul (Yaw = 0), a câmera se move para frente no eixo Z (positivo)
                // Então, dx = -sin(yaw) * zOffsetLocal, dz = cos(yaw) * zOffsetLocal
                // Porém, a convenção padrão de matemática pode diferir da de Minecraft:
                // No Minecraft, olhar reto = Yaw 0 = Sul (+Z). Direita = Yaw 270 = Oeste (-X).
                // dx = -sin(yawRad) * localZ, dz = cos(yawRad) * localZ
                float dx = (float) (-Math.sin(yawRad) * zOffsetLocal);
                float dz = (float) (Math.cos(yawRad) * zOffsetLocal);
                
                camera.setPosition(pos.x + dx, pos.y + yOffset, pos.z + dz);
            }
        }
    }
}
