package net.dndats.hackersandslashers.mixin.combat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.dndats.api.animations.FirstPersonCameraModifier;
import net.dndats.hackersandslashers.client.animations.ClientMobAnimationManager;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.enums.UsedHand;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.*;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.*;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.WeaponMotionMathHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.resources.ResourceLocation;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import net.dndats.hackersandslashers.client.rendering.EnvelopmentRenderHelper;
import net.dndats.hackersandslashers.client.rendering.WeaponRenderTransformHelper;
import net.dndats.hackersandslashers.client.utils.InventoryRenderFlag;
import net.dndats.hackersandslashers.client.utils.ShaderHelper;
import java.util.List;
import net.minecraft.world.entity.Mob;


@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {

    @ModifyVariable(method = "renderItem", at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource HnS$wrapEnvelopmentBuffer(MultiBufferSource buffer, LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, boolean isLeftHand) {
        return EnvelopmentRenderHelper.wrapBufferIfNeeded(entity, stack, isLeftHand, buffer);
    }

    @Inject(method = "renderItem", at = @At("RETURN"))
    private void HnS$finishEnvelopmentBuffer(LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, boolean isLeftHand, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        EnvelopmentRenderHelper.finishRender();
    }

    @Inject(method = "renderItem", at = @At("HEAD"))
    private void HnS$captureWeaponPosition(LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, boolean isLeftHand, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        
        // Ensure we only capture the actual entity rendering (first or third person), not GUI or ground items
        if (displayContext != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND &&
            displayContext != ItemDisplayContext.FIRST_PERSON_LEFT_HAND &&
            displayContext != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND &&
            displayContext != ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
            return;
        }

        if (entity == Minecraft.getInstance().player) {

            if (stack.isEmpty()) return;

            boolean isRenderMainHand = (stack == entity.getMainHandItem());
            boolean isRenderOffHand = (stack == entity.getOffhandItem());

            // Check if this render call corresponds to the currently rendering hand context
            if (!isRenderMainHand && !isRenderOffHand) return;
            // Also ensure we are tracking the correct hand for the boolean parameter
            if ((isLeftHand && !isRenderOffHand) || (!isLeftHand && !isRenderMainHand)) return;

            try {
                Matrix4f matrix = poseStack.last().pose();
                Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

                var analysis = WeaponAnalyzerCache.getAnalysis(stack);
                float weaponLength = analysis.modelLength * analysis.modelScale;

                // Center-point offset: use hitbox data (full weapon) for positioning
                float offsetUp;

                var override = ItemHelper.resolveScriptStats(stack);
                WeaponHitboxData hitboxData = (override != null) ? override.hitboxData : null;

                Vector3f hitboxStart = resolveHitboxStart(hitboxData);
                Vector3f hitboxEnd = resolveHitboxEnd(hitboxData, weaponLength);

                offsetUp = (hitboxStart.y + hitboxEnd.y) / 2.0f;

                Vector4f centerPos = new Vector4f(0.0f, offsetUp, 0.0f, 1.0f).mul(matrix);
                Vector4f startPos = new Vector4f(hitboxStart.x, hitboxStart.y, hitboxStart.z, 1.0f).mul(matrix);
                Vector4f endPos = new Vector4f(hitboxEnd.x, hitboxEnd.y, hitboxEnd.z, 1.0f).mul(matrix);

                Vector3f worldCenter = new Vector3f(centerPos.x + (float)cameraPos.x, centerPos.y + (float)cameraPos.y, centerPos.z + (float)cameraPos.z);
                Vector3f worldBase = new Vector3f(startPos.x + (float)cameraPos.x, startPos.y + (float)cameraPos.y, startPos.z + (float)cameraPos.z);
                Vector3f worldTip = new Vector3f(endPos.x + (float)cameraPos.x, endPos.y + (float)cameraPos.y, endPos.z + (float)cameraPos.z);

                float maxDist = BladeTracker.isDetached ? 64.0f : 10.0f;
                if (worldCenter.distance(new Vector3f((float)entity.getX(), (float)entity.getY(), (float)entity.getZ())) > maxDist) {
                    return; // Ignore GUI rendering
                }

                if (isRenderMainHand) {
                    BladeTracker.currentMainHandWeaponTipPosition.set(worldCenter);
                    BladeTracker.currentMainHandWeaponBasePosition.set(worldBase);
                    BladeTracker.currentMainHandWeaponActualTipPosition.set(worldTip);
                } else if (isRenderOffHand) {
                    BladeTracker.currentOffhandWeaponTipPosition.set(worldCenter);
                    BladeTracker.currentOffhandWeaponBasePosition.set(worldBase);
                    BladeTracker.currentOffhandWeaponActualTipPosition.set(worldTip);
                }
            } catch (Exception e) {
                FancyLogger.log(e);
            }
        }
    }

    @Inject(method = "renderItem", at = @At("HEAD"))
    private void HnS$captureTrail(LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, boolean isLeftHand, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        
        // Ensure we only capture the actual entity rendering (first or third person), not GUI or ground items
        if (displayContext != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND &&
            displayContext != ItemDisplayContext.FIRST_PERSON_LEFT_HAND &&
            displayContext != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND &&
            displayContext != ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
            return;
        }

        boolean isAttacking = false;
        boolean isAttackOffhand = false;
        BladeTracker.SwingDirection swingDirection = BladeTracker.SwingDirection.ANY;
        HitType attackShape = HitType.NONE;

        if (entity instanceof Player player) {
            if (player == Minecraft.getInstance().player) {
                isAttacking = BladeTracker.isEffectivelyAttacking();
                isAttackOffhand = PlayerHelper.wasLastAttackLeftHanded(player);
                swingDirection = BladeTracker.getCurrentSwingDirection();
                attackShape = BladeTracker.getCurrentAttackShape();
            } else {
                RemoteAttackManager.RemoteTrail info = RemoteAttackManager.getTrail(player.getId());

                if (info != null) {
                    isAttacking = true;
                    isAttackOffhand = info.isOffhand;
                    swingDirection = info.direction;
                    attackShape = info.shape;
                }
            }
        } else if (entity instanceof Mob mob) {
            ClientMobAnimationManager.MobAnimationInfo attackInfo = ClientMobAnimationManager.getAttackInfo(mob);
            if (attackInfo.animationId != null && attackInfo.state.isStarted()) {
                MoveDefinition currentMove = MoveDefinitionLoader.INSTANCE.getMove(attackInfo.animationId);
                
                if (currentMove != null && currentMove.trailParticle != null && currentMove.trailBones.isEmpty()) {
                    // Get windup and winddown timings just like ModelPartTrailMixin does
                    Float windup = currentMove.attackWindowStart;
                    Float winddown = currentMove.attackWindowEnd;

                    if (windup == null || winddown == null) {
                        String animFileName = currentMove.animation.replace("hackersandslashers:", "").replace("mob_animations/", "");
                        var timeline = AnimationTimelineCache.getTimeline(animFileName);
                        if (timeline != null) {
                            for (var entry : timeline.entrySet()) {
                                if (entry.getValue().contains("attack_window_start") && windup == null) windup = entry.getKey();
                                if (entry.getValue().contains("attack_window_end") && winddown == null) winddown = entry.getKey();
                            }
                        }
                    }

                    boolean timingValid = true;
                    if (windup != null || winddown != null) {
                        float currentSec = attackInfo.state.getAccumulatedTime() / 1000.0f;
                        if (windup != null && currentSec < windup) timingValid = false;
                        if (winddown != null && currentSec > winddown) timingValid = false;
                    }

                    if (timingValid) {
                        isAttacking = true;
                        isAttackOffhand = false; // By default assume main hand for mobs
                        swingDirection = BladeTracker.SwingDirection.ANY;
                        attackShape = HitType.SLASH; // Generic slash to trigger trail code
                    }
                }
            }
        }

        if (!isAttacking) {
            WeaponMotionMathHelper.captureMotionTrail(entity, stack, isLeftHand, displayContext, poseStack, true);
            return;
        }

        DynamicMotionTrailManager.reset(entity.getId(), isLeftHand);

        boolean isBothHands = false;

        if (entity instanceof Player playerLocal) {
            if (playerLocal == Minecraft.getInstance().player) {
                isBothHands = BladeTracker.isCachedBothHands();
            } else {
                var currentStep = PlayerHelper.lastComboStep(playerLocal);
                if (currentStep != null && currentStep.usedHand != null) {
                    isBothHands = currentStep.usedHand.equals(UsedHand.BOTH);
                }
            }
        }

            if (!isBothHands && (isLeftHand != isAttackOffhand)) {
                return;
            }

            // Resolve override data — always proceed even without JSON override
            var override = ItemHelper.resolveScriptStats(stack);
            if (override == null) return;

            WeaponHitboxData hitboxData = override.hitboxData;
            var analysis = WeaponAnalyzerCache.getAnalysis(stack);
            float weaponLength = analysis.modelLength * analysis.modelScale;

            if (attackShape == HitType.SLASH
                    || attackShape == HitType.SMASH
                    || attackShape == HitType.SLAM
                    || attackShape == HitType.BLUNT
                    || attackShape == HitType.ON_HIT) {

                boolean isTrailMirrored = false;
                if (attackShape != HitType.SLAM) {
                    isTrailMirrored = !swingDirection.equals(BladeTracker.SwingDirection.RIGHT);
                    if (isBothHands && isLeftHand) {
                        isTrailMirrored = !isTrailMirrored;
                    }
                }

                HitType currentShape = BladeTracker.getCurrentAttackShape();
                if (currentShape == HitType.NONE) return;

                // Hitbox: full weapon (or JSON override)
                Vector3f hitboxStart = resolveHitboxStart(hitboxData);
                Vector3f hitboxEnd = resolveHitboxEnd(hitboxData, weaponLength);

                // Trail: blade only (or JSON override)
                Vector3f trailStart = resolveTrailStart(hitboxData, analysis, weaponLength);
                Vector3f trailEnd = resolveTrailEnd(hitboxData, analysis, weaponLength);

                Matrix4f matrix = poseStack.last().pose();
                Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

                // Transform trail positions to world space
                Vector4f startRel = new Vector4f(trailStart, 1.0f).mul(matrix);
                Vector4f endRel = new Vector4f(trailEnd, 1.0f).mul(matrix);

                Vector3f worldTrailStart = new Vector3f(startRel.x, startRel.y, startRel.z)
                        .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);
                Vector3f worldTrailEnd = new Vector3f(endRel.x, endRel.y, endRel.z)
                        .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);

                // Transform hitbox positions to world space
                Vector4f hitStartRel = new Vector4f(hitboxStart, 1.0f).mul(matrix);
                Vector4f hitEndRel = new Vector4f(hitboxEnd, 1.0f).mul(matrix);

                Vector3f worldHitboxStart = new Vector3f(hitStartRel.x, hitStartRel.y, hitStartRel.z)
                        .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);
                Vector3f worldHitboxEnd = new Vector3f(hitEndRel.x, hitEndRel.y, hitEndRel.z)
                        .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);

                if (entity == Minecraft.getInstance().player) {
                    // DO NOT CHANGE THIS DISTANCE CHECK (3.5f) for normal attacks!
                    // It filters out garbage matrices from shaders.
                    // However, if detached, we must allow the weapon to fly away.
                    float maxDistance = BladeTracker.isDetached ? 64.0f : 3.5f;
                    if (worldHitboxStart.distance(new Vector3f((float)entity.getX(), (float)entity.getY(), (float)entity.getZ())) > maxDistance) {
                        return; // Ignore GUI rendering and shader shadow/scaled passes
                    }
                }

                int weaponColor = analysis.color;

                double attackSpeedAttribute = 4.0;
                if (entity.getAttributes().hasAttribute(Attributes.ATTACK_SPEED)) {
                    attackSpeedAttribute = entity.getAttributeValue(Attributes.ATTACK_SPEED);
                }
                float speedFactor = (float) (attackSpeedAttribute / 4.0);
                
                // Generous base lifetime for retinal persistence (AAA style)
                long baseLifetime = 250L; 
                long dynamicLifetime = (long) (baseLifetime / Math.max(1.0f, speedFactor));
                // Floor minimum to prevent trails from dying too fast
                dynamicLifetime = Math.max(200L, dynamicLifetime);

                ResourceLocation trailTexture = null;
                WeaponTrailOverride trailOverride = null;
                
                if (entity instanceof Player playerLocal) {
                    if (playerLocal == Minecraft.getInstance().player) {
                        trailOverride = BladeTracker.getCachedTrailParticle();
                    } else if (override != null) {
                        WeaponComboStep powerStep = null;
                        if (override.moveset != null) {
                            var attackAction = override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
                            if (attackAction != null) {
                                int comboIndex = PlayerHelper.getComboIndex(playerLocal);
                                boolean sameStyle = ItemHelper.isSameStyle(playerLocal.getMainHandItem(), playerLocal.getOffhandItem());
                                List<WeaponComboStep> attackList = sameStyle && !attackAction.dualHanded.isEmpty() ? attackAction.dualHanded : attackAction.oneHanded;
                                if (!attackList.isEmpty()) {
                                    WeaponComboStep currentStep = attackList.get(comboIndex % attackList.size());
                                    if (currentStep != null && currentStep.onPowerAttack != null) {
                                        powerStep = currentStep.onPowerAttack;
                                    }
                                }
                            }
                        }
                        
                        var currentStep = PlayerHelper.lastComboStep(playerLocal);
                        if (attackShape == HitType.SMASH && powerStep != null) {
                            trailOverride = powerStep.trailParticle;
                        } else if (currentStep != null) {
                            trailOverride = currentStep.trailParticle;
                        }
                    }
                } else if (entity instanceof Mob mob) {
                    ClientMobAnimationManager.MobAnimationInfo attackInfo = ClientMobAnimationManager.getAttackInfo(mob);
                    if (attackInfo.animationId != null) {
                        MoveDefinition currentMove = MoveDefinitionLoader.INSTANCE.getMove(attackInfo.animationId);
                        if (currentMove != null && currentMove.trailParticle != null) {
                            trailOverride = currentMove.trailParticle;
                        }
                    }
                }
                
                if (trailOverride != null && trailOverride.base_trail != null) {
                    trailTexture = trailOverride.base_trail;
                }

                if (BladeTracker.isDetached) {
                    Vector3f center = new Vector3f(worldHitboxStart).add(worldHitboxEnd).mul(0.5f);
                    Vector3f lastCenter = isLeftHand ? BladeTracker.lastOffhandDetachedCenter : BladeTracker.lastMainHandDetachedCenter;
                    if (lastCenter == null) {
                        lastCenter = new Vector3f(center);
                    }
                    
                    Vector3f velocity = new Vector3f(center).sub(lastCenter);
                    if (velocity.lengthSquared() > 0.0001f) {
                        velocity.normalize();
                        Vector3f up = new Vector3f(0, 1, 0);
                        if (Math.abs(velocity.dot(up)) > 0.99f) {
                            up.set(1, 0, 0);
                        }
                        Vector3f right = new Vector3f(velocity).cross(up).normalize();
                        
                        float radius = (hitboxData != null && hitboxData.hitboxRadius != null) ? hitboxData.hitboxRadius : 0.8f;
                        
                        worldTrailStart = new Vector3f(center).add(new Vector3f(right).mul(radius));
                        worldTrailEnd = new Vector3f(center).sub(new Vector3f(right).mul(radius));
                        
                        if (ClientConfig.DEBUG_MOB_DETECTION.get()) {
                            DebugManager.addDebugLine(worldTrailStart, worldTrailEnd, 2);
                        }
                    } else {
                        // fallback to current center if no velocity
                        worldTrailStart = new Vector3f(center);
                        worldTrailEnd = new Vector3f(center);
                    }
                    if (isLeftHand) {
                        BladeTracker.lastOffhandDetachedCenter = center;
                    } else {
                        BladeTracker.lastMainHandDetachedCenter = center;
                    }
                }

                boolean isCameraSpace = (entity == Minecraft.getInstance().player
                        && !InventoryRenderFlag.isRenderingInventory
                        && !ShaderHelper.isShadowPass()
                        && (Minecraft.getInstance().options.getCameraType().isFirstPerson() || FirstPersonMode.isFirstPersonPass())
                        && !BladeTracker.isDetached);
                boolean isViewSpace = isCameraSpace && !FirstPersonMode.isFirstPersonPass() && displayContext.firstPerson();

                Vector3f effectiveTrailStart = isCameraSpace ? new Vector3f(startRel.x, startRel.y, startRel.z) : worldTrailStart;
                Vector3f effectiveTrailEnd = isCameraSpace ? new Vector3f(endRel.x, endRel.y, endRel.z) : worldTrailEnd;

                // Trail uses blade-only positions (or generated dynamic line if detached)
                Float thickness = hitboxData != null ? hitboxData.getTrailThickness() : null;
                TrailSystem.recordPoint(entity.getId(), effectiveTrailStart, effectiveTrailEnd, weaponColor, isTrailMirrored, isLeftHand, dynamicLifetime, trailOverride, thickness, attackShape, isCameraSpace, isViewSpace, analysis.colorProfile);
                
                // Hitbox uses full weapon positions
                if (entity == Minecraft.getInstance().player) {
                    BladeTracker.updateBladePositions(worldHitboxStart, worldHitboxEnd, isLeftHand);
                }
            } else if (attackShape == HitType.THRUST) {
                // Thrust: feed blade positions for OBB hitbox and spawn thrust trail

                // Hitbox: full weapon (or JSON override)
                Vector3f hitboxStart = resolveHitboxStart(hitboxData);
                Vector3f hitboxEnd = resolveHitboxEnd(hitboxData, weaponLength);

                Matrix4f matrix = poseStack.last().pose();
                Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

                Vector4f startRel = new Vector4f(hitboxStart, 1.0f).mul(matrix);
                Vector4f endRel = new Vector4f(hitboxEnd, 1.0f).mul(matrix);

                Vector3f worldStart = new Vector3f(startRel.x, startRel.y, startRel.z)
                        .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);

                Vector3f worldEnd = new Vector3f(endRel.x, endRel.y, endRel.z)
                        .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);

                if (entity == Minecraft.getInstance().player) {
                    // DO NOT CHANGE THIS DISTANCE CHECK (3.5f) for normal attacks!
                    float maxDistance = BladeTracker.isDetached ? 64.0f : 3.5f;
                    if (worldStart.distance(new Vector3f((float)entity.getX(), (float)entity.getY(), (float)entity.getZ())) > maxDistance) {
                        return; // Ignore GUI rendering and shader shadow/scaled passes
                    }
                    BladeTracker.updateBladePositions(worldStart, worldEnd, isLeftHand);
                } else if (entity instanceof Player remotePlayer) {
                    WeaponTrailOverride trailOverride = null;
                    var currentStep = PlayerHelper.lastComboStep(remotePlayer);
                    if (currentStep != null) {
                        trailOverride = currentStep.trailParticle;
                    }
                    float capsuleRadius = (hitboxData != null && hitboxData.hitboxRadius != null) ? hitboxData.hitboxRadius : 0.3f;
                    TrailSystem.spawnThrustTrail(remotePlayer, stack, worldStart, worldEnd, capsuleRadius, isLeftHand, trailOverride);
                    TrailSystem.updateThrustTrail(remotePlayer.getId(), worldStart, worldEnd, capsuleRadius, isLeftHand);
                }
            }
        }

    @Inject(method = "renderItem", at = @At("HEAD"))
    private void HnS$applyWeaponTransforms(LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, boolean isLeftHand, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        if (displayContext != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND &&
            displayContext != ItemDisplayContext.FIRST_PERSON_LEFT_HAND &&
            displayContext != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND &&
            displayContext != ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
            return;
        }

        if (stack.isEmpty()) return;

        boolean isFirstPerson = !InventoryRenderFlag.isRenderingInventory
                && !ShaderHelper.isShadowPass()
                && entity == Minecraft.getInstance().player
                && (displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                    || displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                    || FirstPersonMode.isFirstPersonPass()
                    || Minecraft.getInstance().options.getCameraType().isFirstPerson());

        WeaponRenderTransformHelper.applyTransforms(
                entity, stack, isLeftHand, poseStack, isFirstPerson
        );
    }

    // --- Resolution helpers: JSON override → heuristic fallback ---

    /**
     * Resolves the hitbox start position. JSON override takes priority, else defaults to weapon bottom.
     */
    private static Vector3f resolveHitboxStart(WeaponHitboxData hitboxData) {
        float multiplier = (hitboxData != null && hitboxData.rangeMultiplier != null) ? hitboxData.rangeMultiplier : 1.0f;
        if (hitboxData != null) {
            Vector3f override = hitboxData.getHitboxStart();
            if (override != null) return new Vector3f(override.x, override.y * multiplier, override.z);
        }
        return new Vector3f(0.0f, 0.0f, 0.0f);
    }

    /**
     * Resolves the hitbox end position. JSON override takes priority, else defaults to full weapon tip.
     */
    private static Vector3f resolveHitboxEnd(WeaponHitboxData hitboxData, float weaponLength) {
        float multiplier = (hitboxData != null && hitboxData.rangeMultiplier != null) ? hitboxData.rangeMultiplier : 1.0f;
        if (hitboxData != null) {
            Vector3f override = hitboxData.getHitboxEnd();
            if (override != null) return new Vector3f(override.x, override.y * multiplier, override.z);
        }
        return new Vector3f(0.0f, weaponLength * multiplier, 0.0f);
    }

    /**
     * Resolves the trail start position. JSON override takes priority, else uses heuristic blade ratio.
     */
    private static Vector3f resolveTrailStart(WeaponHitboxData hitboxData, WeaponAnalyzerCache.WeaponAnalysis analysis, float weaponLength) {
        float multiplier = (hitboxData != null && hitboxData.rangeMultiplier != null) ? hitboxData.rangeMultiplier : 1.0f;
        if (hitboxData != null) {
            Vector3f override = hitboxData.getTrailStart();
            if (override != null) return new Vector3f(override.x, override.y * multiplier, override.z);
        }
        return new Vector3f(0.0f, weaponLength * analysis.bladeStartRatio * multiplier, 0.0f);
    }

    /**
     * Resolves the trail end position. JSON override takes priority, else uses heuristic blade ratio.
     */
    private static Vector3f resolveTrailEnd(WeaponHitboxData hitboxData, WeaponAnalyzerCache.WeaponAnalysis analysis, float weaponLength) {
        float multiplier = (hitboxData != null && hitboxData.rangeMultiplier != null) ? hitboxData.rangeMultiplier : 1.0f;
        if (hitboxData != null) {
            Vector3f override = hitboxData.getTrailEnd();
            if (override != null) return new Vector3f(override.x, override.y * multiplier, override.z);
        }
        return new Vector3f(0.0f, weaponLength * analysis.bladeEndRatio * multiplier, 0.0f);
    }
}
