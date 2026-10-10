package net.dndats.hackersandslashers.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.animations.ActiveRenderEntity;
import net.dndats.hackersandslashers.client.animations.ClientMobAnimationManager;
import net.dndats.hackersandslashers.datapacks.models.MoveDefinition;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelPart.class)
public class ModelPartTrailMixin {

    private static final java.util.Set<Integer> DEBUG_LOGGED = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", at = @At("HEAD"))
    private void hns$captureMobTrail(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, int color, CallbackInfo ci) {
        LivingEntity entity = ActiveRenderEntity.get();
        if (entity == null) return;

        boolean isPlayer = entity == Minecraft.getInstance().player;
        boolean isDebug = false; 

        MoveDefinition currentMove = null;
        float currentSec = 0.0f;
        
        if (isPlayer) {
            net.minecraft.world.entity.player.Player player = (net.minecraft.world.entity.player.Player) entity;
            net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState state = net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager.getState(player);
            if (state.currentMoveId == null || state.currentAnimationTimeSeconds <= 0) return;
            currentMove = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.INSTANCE.getMove(state.currentMoveId);
            currentSec = state.currentAnimationTimeSeconds;
        } else {
            ClientMobAnimationManager.MobAnimationInfo attackInfo = ClientMobAnimationManager.getAttackInfo(entity);
            if (attackInfo.animationId == null || !attackInfo.state.isStarted()) return;
            currentMove = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.INSTANCE.getMove(attackInfo.animationId);
            currentSec = attackInfo.state.getAccumulatedTime() / 1000.0f;
        }
        
        if (currentMove != null && currentMove.trailParticle != null && !currentMove.trailBones.isEmpty() && currentMove.visuals != null) {
            
            String matchedBoneName = null;
            for (String boneName : currentMove.trailBones) {
                String resolvedBoneName = boneName;
                if (isPlayer) {
                    if (boneName.equalsIgnoreCase("left_arm")) resolvedBoneName = "right_arm";
                    else if (boneName.equalsIgnoreCase("right_arm")) resolvedBoneName = "left_arm";
                }
                ModelPart targetBone = net.dndats.hackersandslashers.client.animations.ModelPartCache.getCachedModelPart(entity, resolvedBoneName);
                if (targetBone == (Object) this) {
                    matchedBoneName = boneName; // Keep the original name for isLeftHand logic
                    break;
                }
            }
            
            if (matchedBoneName != null) {
                
                if (isDebug) {
                    net.dndats.hackersandslashers.HackersAndSlashers.LOGGER.info("Trail Debug: Target bone matched! Anim: " + currentMove.animation);
                }

                // This is the correct bone! Compute world position.
                poseStack.pushPose();
                
                Float windup = currentMove.attackWindowStart;
                Float winddown = currentMove.attackWindowEnd;

                if (windup == null || winddown == null) {
                    // Extract from GeckoLib timeline if not overridden in JSON
                    String animFileName = currentMove.animation.replace("hackersandslashers:", "").replace("mob_animations/", "");
                    var timeline = net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache.getTimeline(animFileName);
                    if (timeline != null) {
                        for (var entry : timeline.entrySet()) {
                            if (entry.getValue().contains("attack_window_start") && windup == null) windup = entry.getKey();
                            if (entry.getValue().contains("attack_window_end") && winddown == null) winddown = entry.getKey();
                        }
                    }
                }

                if (windup != null || winddown != null) {
                    if (windup != null && currentSec < windup) {
                        poseStack.popPose();
                        return;
                    }
                    if (winddown != null && currentSec > winddown) {
                        poseStack.popPose();
                        return;
                    }
                }

                // Apply the bone's translation and rotation to the PoseStack first!
                ((ModelPart) (Object) this).translateAndRotate(poseStack);
                
                Vector3f rot = currentMove.visuals.getTrailRotation();
                if (rot.x != 0.0f) poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(rot.x));
                if (rot.y != 0.0f) poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(rot.y));
                if (rot.z != 0.0f) poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(rot.z));

                Matrix4f matrix = poseStack.last().pose();
                net.minecraft.world.phys.Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

                Vector3f localStart = currentMove.visuals.getTrailStart();
                Vector3f localEnd = currentMove.visuals.getTrailEnd();
                if (localStart == null) localStart = new Vector3f(0, 0, 0);
                if (localEnd == null) localEnd = new Vector3f(0, 1.0f, 0);

                Vector4f startRel = new Vector4f(localStart, 1.0f).mul(matrix);
                Vector4f endRel = new Vector4f(localEnd, 1.0f).mul(matrix);

                Vector3f worldStart = new Vector3f(startRel.x + (float)cameraPos.x, startRel.y + (float)cameraPos.y, startRel.z + (float)cameraPos.z);
                Vector3f worldEnd = new Vector3f(endRel.x + (float)cameraPos.x, endRel.y + (float)cameraPos.y, endRel.z + (float)cameraPos.z);

                if (isDebug) {
                    net.dndats.hackersandslashers.HackersAndSlashers.LOGGER.info("Trail Debug: Start: " + worldStart + " | End: " + worldEnd);
                }

                // For mobs, we don't have a weapon color naturally, use white or custom trail color
                int trailColor = 0xFFFFFF; 
                
                long lifetime = 250L;
                
                boolean isLeftHand = matchedBoneName != null && matchedBoneName.toLowerCase().contains("left");
                
                TrailSystem.recordPoint(entity.getId(), worldStart, worldEnd, trailColor, false, isLeftHand, lifetime, currentMove.trailParticle, currentMove.visuals.getTrailThickness());

                boolean shouldSpawnImpact = false;
                if (!isPlayer) {
                    ClientMobAnimationManager.MobAnimationInfo mobInfo = ClientMobAnimationManager.getAttackInfo(entity);
                    if (!mobInfo.hasSpawnedImpact && currentMove.trailParticle != null) {
                        shouldSpawnImpact = true;
                    }
                }
                
                if (shouldSpawnImpact) {
                    net.minecraft.world.entity.player.Player localPlayer = Minecraft.getInstance().player;
                    if (localPlayer != null) {
                        net.minecraft.world.phys.AABB playerBox = localPlayer.getBoundingBox().inflate(0.5);
                        net.minecraft.world.phys.Vec3 segStart = new net.minecraft.world.phys.Vec3(worldStart.x, worldStart.y, worldStart.z);
                        net.minecraft.world.phys.Vec3 segEnd = new net.minecraft.world.phys.Vec3(worldEnd.x, worldEnd.y, worldEnd.z);
                        
                        net.minecraft.world.phys.Vec3 hitPos = null;
                        if (playerBox.contains(segEnd)) {
                            hitPos = segEnd;
                        } else if (playerBox.contains(segStart)) {
                            hitPos = segStart;
                        } else {
                            java.util.Optional<net.minecraft.world.phys.Vec3> clip = playerBox.clip(segStart, segEnd);
                            if (clip.isPresent()) hitPos = clip.get();
                        }

                        // Fallback: If it didn't strictly intersect, but the player is close (within 4 blocks of the trail)
                        // calculate the closest point on the player's bounding box to the trail segment.
                        if (hitPos == null) {
                            net.minecraft.world.phys.Vec3 center = playerBox.getCenter();
                            net.minecraft.world.phys.Vec3 line = segEnd.subtract(segStart);
                            double lenSqr = line.lengthSqr();
                            double t = 0;
                            if (lenSqr > 0) {
                                t = center.subtract(segStart).dot(line) / lenSqr;
                                t = net.minecraft.util.Mth.clamp(t, 0.0, 1.0);
                            }
                            net.minecraft.world.phys.Vec3 closestOnLine = segStart.add(line.scale(t));
                            
                            // Only apply fallback if the trail is reasonably close to the player
                            if (closestOnLine.distanceTo(center) <= 4.0) {
                                double px = net.minecraft.util.Mth.clamp(closestOnLine.x, playerBox.minX, playerBox.maxX);
                                double py = net.minecraft.util.Mth.clamp(closestOnLine.y, playerBox.minY, playerBox.maxY);
                                double pz = net.minecraft.util.Mth.clamp(closestOnLine.z, playerBox.minZ, playerBox.maxZ);
                                hitPos = new net.minecraft.world.phys.Vec3(px, py, pz);
                            }
                        }

                        if (hitPos != null) {
                            ClientMobAnimationManager.getAttackInfo(entity).hasSpawnedImpact = true;
                            Vector3f moveDir = new Vector3f(worldEnd).sub(worldStart);
                            float trailLength = worldStart.distance(worldEnd);
                            TrailSystem.spawnImpactParticle(
                                entity,
                                net.minecraft.world.item.ItemStack.EMPTY,
                                new Vector3f((float)hitPos.x, (float)hitPos.y, (float)hitPos.z),
                                moveDir,
                                trailLength,
                                trailColor,
                                false,
                                false,
                                currentMove.trailParticle
                            );
                        }
                    }
                }
                
                poseStack.popPose();
            } else if (isDebug) {
                if (DEBUG_LOGGED.add(entity.getId())) {
                    net.dndats.hackersandslashers.HackersAndSlashers.LOGGER.info("Trail Debug: Target bone mismatch! this=" + this.hashCode() + " | currentMove=" + currentMove.animation);
                }
            }
        } else {
            if (isDebug) {
                if (DEBUG_LOGGED.add(entity.getId())) {
                    net.dndats.hackersandslashers.HackersAndSlashers.LOGGER.info("Trail Debug: Missing move info! " + 
                        "Move: " + (currentMove != null) + 
                        " Particle: " + (currentMove != null && currentMove.trailParticle != null) + 
                        " Bones: " + (currentMove != null && !currentMove.trailBones.isEmpty()) + 
                        " Visuals: " + (currentMove != null && currentMove.visuals != null));
                }
            }
        }
    }
}
