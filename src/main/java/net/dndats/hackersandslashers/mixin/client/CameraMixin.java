package net.dndats.hackersandslashers.mixin.client;

import net.dndats.hackersandslashers.client.utils.ClientMovementHelper;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Camera.class, priority = 2000)
public class CameraMixin {

    @Inject(method = "setup", at = @At("TAIL"))
    private void hackersandslashers$applyAnimationHeight(BlockGetter level, Entity entity, boolean thirdPerson, boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        if (!thirdPerson) {
            float yOffset = CameraEffects.getCurrentAnimYOffset();
            float zOffsetLocal = CameraEffects.getCurrentAnimZOffset();
            
            if (yOffset != 0f || zOffsetLocal != 0f) {
                Camera camera = (Camera) (Object) this;
                Vec3 basePos = camera.getPosition();
                
                float yawRad = camera.getYRot() * ((float)Math.PI / 180f);
                
                // In Minecraft, positive Z is south. Looking south (Yaw = 0) moves forward along +Z.
                // dx = -sin(yaw) * zOffsetLocal, dz = cos(yaw) * zOffsetLocal
                float dx = (float) (-Math.sin(yawRad) * zOffsetLocal);
                float dz = (float) (Math.cos(yawRad) * zOffsetLocal);
                
                // 1. Check horizontal forward displacement against solid obstacles
                double hDist = Math.sqrt(dx * dx + dz * dz);
                if (hDist > 1e-4) {
                    Vec3 targetH = new Vec3(basePos.x + dx, basePos.y, basePos.z + dz);
                    ClipContext contextH = new ClipContext(basePos, targetH, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity);
                    BlockHitResult hitH = level.clip(contextH);
                    if (hitH.getType() == HitResult.Type.BLOCK) {
                        double hitDistH = hitH.getLocation().distanceTo(basePos);
                        double safeDistH = Math.max(0.0, hitDistH - 0.15); // 15cm buffer for camera near plane
                        double ratioH = safeDistH / hDist;
                        dx = (float) (dx * ratioH);
                        dz = (float) (dz * ratioH);
                    }
                }
                
                // 2. Check vertical displacement against ceilings / floors
                Vec3 currentH = new Vec3(basePos.x + dx, basePos.y, basePos.z + dz);
                if (Math.abs(yOffset) > 1e-4) {
                    Vec3 targetV = new Vec3(currentH.x, currentH.y + yOffset, currentH.z);
                    ClipContext contextV = new ClipContext(currentH, targetV, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity);
                    BlockHitResult hitV = level.clip(contextV);
                    if (hitV.getType() == HitResult.Type.BLOCK) {
                        double hitDistV = hitV.getLocation().distanceTo(currentH);
                        double safeDistV = Math.max(0.0, hitDistV - 0.12); // 12cm buffer
                        double ratioV = safeDistV / Math.abs(yOffset);
                        yOffset = (float) (yOffset * ratioV);
                    }
                }
                
                // 3. Final 3D path safety check from basePos to final clamped target
                Vec3 finalTarget = new Vec3(basePos.x + dx, basePos.y + yOffset, basePos.z + dz);
                ClipContext finalContext = new ClipContext(basePos, finalTarget, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity);
                BlockHitResult finalHit = level.clip(finalContext);
                if (finalHit.getType() == HitResult.Type.BLOCK) {
                    double finalDist = finalHit.getLocation().distanceTo(basePos);
                    double safeDist = Math.max(0.0, finalDist - 0.15);
                    double totalDist = finalTarget.distanceTo(basePos);
                    if (totalDist > 1e-4) {
                        double ratio = safeDist / totalDist;
                        camera.setPosition(basePos.x + dx * ratio, basePos.y + yOffset * ratio, basePos.z + dz * ratio);
                        return;
                    }
                }
                
                camera.setPosition(finalTarget.x, finalTarget.y, finalTarget.z);
            }
        }
    }

    private static Vec3 smoothedGrappleEyePos = null;
    private static float currentGrappleZoom = 0f;

    @Inject(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setPosition(DDD)V", shift = At.Shift.AFTER))
    private void hackersandslashers$smoothGrappleEyePos(BlockGetter level, Entity entity, boolean thirdPerson, boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        if (thirdPerson) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null && entity == player) {
                ClientCombatState state = ComboManager.getState(player);
                if (state != null && state.grappledEntity != null && state.grappledEntity.isAlive()) {
                    Camera camera = (Camera) (Object) this;
                    Vec3 idealEyePos = ClientMovementHelper.getInterpolatedGrappleEyePos(player, state.grappledEntity, state.grappleLocalOffset, partialTick);

                    if (smoothedGrappleEyePos == null || smoothedGrappleEyePos.distanceToSqr(idealEyePos) > 400) {
                        smoothedGrappleEyePos = idealEyePos;
                    } else {
                        // Elastic lerp to absorb server packet snap and terrain bumps
                        smoothedGrappleEyePos = smoothedGrappleEyePos.lerp(idealEyePos, 0.25);
                    }
                    camera.setPosition(smoothedGrappleEyePos.x, smoothedGrappleEyePos.y, smoothedGrappleEyePos.z);
                } else {
                    smoothedGrappleEyePos = null;
                }
            }
        } else {
            smoothedGrappleEyePos = null;
        }
    }

    @ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"), index = 0)
    private float hackersandslashers$modifyCameraDistance(float distance) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            ClientCombatState state = ComboManager.getState(player);
            if (state != null && state.grappledEntity != null) {
                float targetZoom = 0f;
                float entitySize = state.grappledEntity.getBbWidth() * state.grappledEntity.getBbHeight();
                if (entitySize > 1.5f) { 
                    targetZoom = Math.min((entitySize - 1.5f) * 1.5f, 3.0f); // Max 3.0 blocks extra zoom
                }
                currentGrappleZoom = Mth.lerp(0.05f, currentGrappleZoom, targetZoom);
                return distance + currentGrappleZoom;
            } else {
                currentGrappleZoom = Mth.lerp(0.1f, currentGrappleZoom, 0f);
                if (currentGrappleZoom > 0.05f) {
                    return distance + currentGrappleZoom;
                }
            }
        }
        return distance;
    }
}
