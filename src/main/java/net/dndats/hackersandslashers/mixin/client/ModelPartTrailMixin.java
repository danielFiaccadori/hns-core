package net.dndats.hackersandslashers.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.animations.ActiveRenderEntity;
import net.dndats.hackersandslashers.client.animations.ClientMobAnimationManager;
import net.dndats.hackersandslashers.client.animations.ModelPartCache;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.math.Axis;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.item.ItemStack;

@Mixin(ModelPart.class)
public class ModelPartTrailMixin {

    private static final Set<Integer> DEBUG_LOGGED = Collections.newSetFromMap(new ConcurrentHashMap<>());

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", at = @At("HEAD"))
    private void hns$captureMobTrail(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, int color, CallbackInfo ci) {
        LivingEntity entity = ActiveRenderEntity.get();
        if (entity == null) return;

        boolean isPlayer = entity == Minecraft.getInstance().player;
        boolean isDebug = false; 

        MoveDefinition currentMove = null;
        float currentSec = 0.0f;
        
        if (isPlayer) {
            Player player = (Player) entity;
            ClientCombatState state = ComboManager.getState(player);
            if (state.currentMoveId == null || state.currentAnimationTimeSeconds <= 0) return;
            currentMove = MoveDefinitionLoader.INSTANCE.getMove(state.currentMoveId);
            currentSec = state.currentAnimationTimeSeconds;
        } else {
            ClientMobAnimationManager.MobAnimationInfo attackInfo = ClientMobAnimationManager.getAttackInfo(entity);
            if (attackInfo.animationId == null || !attackInfo.state.isStarted()) return;
            currentMove = MoveDefinitionLoader.INSTANCE.getMove(attackInfo.animationId);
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
                ModelPart targetBone = ModelPartCache.getCachedModelPart(entity, resolvedBoneName);
                if (targetBone == (Object) this) {
                    matchedBoneName = boneName; // Keep the original name for isLeftHand logic
                    break;
                }
            }
            
            if (matchedBoneName != null) {
                
                if (isDebug) {
                    HackersAndSlashers.LOGGER.info("Trail Debug: Target bone matched! Anim: " + currentMove.animation);
                }

                // This is the correct bone! Compute world position.
                poseStack.pushPose();
                
                Float windup = currentMove.attackWindowStart;
                Float winddown = currentMove.attackWindowEnd;

                if (windup == null || winddown == null) {
                    // Extract from GeckoLib timeline if not overridden in JSON
                    String animFileName = currentMove.animation.replace("hackersandslashers:", "").replace("mob_animations/", "");
                    var timeline = AnimationTimelineCache.getTimeline(animFileName);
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
                if (rot.x != 0.0f) poseStack.mulPose(Axis.XP.rotationDegrees(rot.x));
                if (rot.y != 0.0f) poseStack.mulPose(Axis.YP.rotationDegrees(rot.y));
                if (rot.z != 0.0f) poseStack.mulPose(Axis.ZP.rotationDegrees(rot.z));

                Matrix4f matrix = poseStack.last().pose();
                Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

                Vector3f localStart = currentMove.visuals.getTrailStart();
                Vector3f localEnd = currentMove.visuals.getTrailEnd();
                if (localStart == null) localStart = new Vector3f(0, 0, 0);
                if (localEnd == null) localEnd = new Vector3f(0, 1.0f, 0);

                Vector4f startRel = new Vector4f(localStart, 1.0f).mul(matrix);
                Vector4f endRel = new Vector4f(localEnd, 1.0f).mul(matrix);

                Vector3f worldStart = new Vector3f(startRel.x + (float)cameraPos.x, startRel.y + (float)cameraPos.y, startRel.z + (float)cameraPos.z);
                Vector3f worldEnd = new Vector3f(endRel.x + (float)cameraPos.x, endRel.y + (float)cameraPos.y, endRel.z + (float)cameraPos.z);

                if (isDebug) {
                    HackersAndSlashers.LOGGER.info("Trail Debug: Start: " + worldStart + " | End: " + worldEnd);
                }

                // For mobs, we don't have a weapon color naturally, use white or custom trail color
                int trailColor = 0xFFFFFF; 
                
                long lifetime = 250L;
                
                boolean isLeftHand = matchedBoneName != null && matchedBoneName.toLowerCase().contains("left");
                
                HitType hitType = currentMove.hitType != null ? currentMove.hitType : HitType.SLASH;
                boolean isCameraSpace = isPlayer && Minecraft.getInstance().options.getCameraType().isFirstPerson();
                Vector3f recordStart = isCameraSpace ? new Vector3f(startRel.x, startRel.y, startRel.z) : worldStart;
                Vector3f recordEnd = isCameraSpace ? new Vector3f(endRel.x, endRel.y, endRel.z) : worldEnd;
                TrailSystem.recordPoint(entity.getId(), recordStart, recordEnd, trailColor, false, isLeftHand, lifetime, currentMove.trailParticle, currentMove.visuals.getTrailThickness(), hitType, isCameraSpace);

                boolean shouldSpawnImpact = false;
                if (!isPlayer) {
                    ClientMobAnimationManager.MobAnimationInfo mobInfo = ClientMobAnimationManager.getAttackInfo(entity);
                    if (!mobInfo.hasSpawnedImpact && currentMove.trailParticle != null) {
                        shouldSpawnImpact = true;
                    }
                }
                
                if (shouldSpawnImpact) {
                    Player localPlayer = Minecraft.getInstance().player;
                    if (localPlayer != null) {
                        AABB playerBox = localPlayer.getBoundingBox().inflate(0.5);
                        Vec3 segStart = new Vec3(worldStart.x, worldStart.y, worldStart.z);
                        Vec3 segEnd = new Vec3(worldEnd.x, worldEnd.y, worldEnd.z);
                        
                        Vec3 hitPos = null;
                        if (playerBox.contains(segEnd)) {
                            hitPos = segEnd;
                        } else if (playerBox.contains(segStart)) {
                            hitPos = segStart;
                        } else {
                            Optional<Vec3> clip = playerBox.clip(segStart, segEnd);
                            if (clip.isPresent()) hitPos = clip.get();
                        }

                        if (hitPos == null) {
                            Vec3 center = playerBox.getCenter();
                            Vec3 line = segEnd.subtract(segStart);
                            double lenSqr = line.lengthSqr();
                            double t = 0;
                            if (lenSqr > 0) {
                                t = center.subtract(segStart).dot(line) / lenSqr;
                                t = Mth.clamp(t, 0.0, 1.0);
                            }
                            Vec3 closestOnLine = segStart.add(line.scale(t));
                            
                            // Only apply fallback if the trail is reasonably close to the player
                            if (closestOnLine.distanceTo(center) <= 4.0) {
                                double px = Mth.clamp(closestOnLine.x, playerBox.minX, playerBox.maxX);
                                double py = Mth.clamp(closestOnLine.y, playerBox.minY, playerBox.maxY);
                                double pz = Mth.clamp(closestOnLine.z, playerBox.minZ, playerBox.maxZ);
                                hitPos = new Vec3(px, py, pz);
                            }
                        }

                        if (hitPos != null) {
                            ClientMobAnimationManager.getAttackInfo(entity).hasSpawnedImpact = true;
                            Vector3f moveDir = new Vector3f(worldEnd).sub(worldStart);
                            float trailLength = worldStart.distance(worldEnd);
                            TrailSystem.spawnImpactParticle(
                                entity,
                                ItemStack.EMPTY,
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
                    HackersAndSlashers.LOGGER.info("Trail Debug: Target bone mismatch! this=" + this.hashCode() + " | currentMove=" + currentMove.animation);
                }
            }
        } else {
            if (isDebug) {
                if (DEBUG_LOGGED.add(entity.getId())) {
                    HackersAndSlashers.LOGGER.info("Trail Debug: Missing move info! " +
                        "Move: " + (currentMove != null) + 
                        " Particle: " + (currentMove != null && currentMove.trailParticle != null) + 
                        " Bones: " + (currentMove != null && !currentMove.trailBones.isEmpty()) + 
                        " Visuals: " + (currentMove != null && currentMove.visuals != null));
                }
            }
        }
    }
}
