package net.dndats.hackersandslashers.mixin.combat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.datapacks.enums.UsedHand;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.models.WeaponHitboxData;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.RemoteAttackManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.resources.ResourceLocation;


@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {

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

                var override = ItemHelper.resolvePresetStats(stack);
                WeaponHitboxData hitboxData = (override != null) ? override.hitboxData : null;

                Vector3f hitboxStart = resolveHitboxStart(hitboxData);
                Vector3f hitboxEnd = resolveHitboxEnd(hitboxData, weaponLength);

                offsetUp = (hitboxStart.y + hitboxEnd.y) / 2.0f;

                Vector4f centerPos = new Vector4f(0.0f, offsetUp, 0.0f, 1.0f).mul(matrix);

                Vector3f worldCenter = new Vector3f(centerPos.x + (float)cameraPos.x, centerPos.y + (float)cameraPos.y, centerPos.z + (float)cameraPos.z);
                if (worldCenter.distance(new Vector3f((float)entity.getX(), (float)entity.getY(), (float)entity.getZ())) > 10.0f) {
                    return; // Ignore GUI rendering
                }

                if (isRenderMainHand) {
                    BladeTracker.currentMainHandWeaponTipPosition.set(worldCenter);
                } else if (isRenderOffHand) {
                    BladeTracker.currentOffhandWeaponTipPosition.set(worldCenter);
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

        if (entity instanceof Player player) {

            boolean isAttacking = false;
            boolean isAttackOffhand = false;
            BladeTracker.SwingDirection swingDirection = BladeTracker.SwingDirection.ANY;
            net.dndats.hackersandslashers.datapacks.enums.HitType attackShape = net.dndats.hackersandslashers.datapacks.enums.HitType.NONE;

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

            if (!isAttacking) return;

            boolean isBothHands = false;

            if (player == Minecraft.getInstance().player) {
                isBothHands = BladeTracker.isCachedBothHands();
            } else {
                var currentStep = PlayerHelper.lastComboStep(player);
                if (currentStep != null && currentStep.usedHand != null) {
                    isBothHands = currentStep.usedHand.equals(UsedHand.BOTH);
                }
            }

            if (!isBothHands && (isLeftHand != isAttackOffhand)) {
                return;
            }

            // Resolve override data — always proceed even without JSON override
            var override = ItemHelper.resolvePresetStats(stack);
            if (override == null) return;

            WeaponHitboxData hitboxData = override.hitboxData;
            var analysis = WeaponAnalyzerCache.getAnalysis(stack);
            float weaponLength = analysis.modelLength * analysis.modelScale;

            if (attackShape == net.dndats.hackersandslashers.datapacks.enums.HitType.SLASH || attackShape == net.dndats.hackersandslashers.datapacks.enums.HitType.SMASH || attackShape == net.dndats.hackersandslashers.datapacks.enums.HitType.SLAM || attackShape == net.dndats.hackersandslashers.datapacks.enums.HitType.BLUNT) {

                boolean isTrailMirrored = false;
                if (attackShape != net.dndats.hackersandslashers.datapacks.enums.HitType.SLAM) {
                    isTrailMirrored = !swingDirection.equals(BladeTracker.SwingDirection.RIGHT);
                    if (isBothHands && isLeftHand) {
                        isTrailMirrored = !isTrailMirrored;
                    }
                }

                net.dndats.hackersandslashers.datapacks.enums.HitType currentShape = BladeTracker.getCurrentAttackShape();
                if (currentShape == net.dndats.hackersandslashers.datapacks.enums.HitType.NONE) return;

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
                    // DO NOT CHANGE THIS DISTANCE CHECK (3.5f)!
                    // It is meticulously calculated to be small enough to filter out garbage and scaled matrix coordinates
                    // generated by Iris/Oculus shader mods during shadow/composite passes, while still allowing the true player camera pass.
                    // If increased, the hitbox and trail will become giant and fly away when using shaders!
                    if (worldHitboxStart.distance(new Vector3f((float)entity.getX(), (float)entity.getY(), (float)entity.getZ())) > 3.5f) {
                        return; // Ignore GUI rendering and shader shadow/scaled passes
                    }
                }

                int weaponColor = analysis.color;

                double attackSpeedAttribute = entity.getAttributeValue(Attributes.ATTACK_SPEED);
                float speedFactor = (float) (attackSpeedAttribute / 4.0);
                
                // Generous base lifetime for retinal persistence (AAA style)
                long baseLifetime = 250L; 
                long dynamicLifetime = (long) (baseLifetime / Math.max(1.0f, speedFactor));
                // Floor minimum to prevent trails from dying too fast
                dynamicLifetime = Math.max(200L, dynamicLifetime);

                ResourceLocation trailTexture = null;
                net.dndats.hackersandslashers.datapacks.models.WeaponTrailOverride trailOverride = null;
                
                if (player == Minecraft.getInstance().player) {
                    trailOverride = BladeTracker.getCachedTrailParticle();
                } else if (override != null) {
                    WeaponComboStep powerStep = null;
                    if (override.moveset != null) {
                        var attackAction = override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
                        if (attackAction != null) {
                            int comboIndex = PlayerHelper.getComboIndex(player);
                            boolean sameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
                            java.util.List<WeaponComboStep> attackList = sameStyle && !attackAction.dualHanded.isEmpty() ? attackAction.dualHanded : attackAction.oneHanded;
                        if (!attackList.isEmpty()) {
                            WeaponComboStep currentStep = attackList.get(comboIndex % attackList.size());
                            if (currentStep != null && currentStep.onPowerAttack != null) {
                                powerStep = currentStep.onPowerAttack;
                            }
                        }
                    }
                    }
                    
                    var currentStep = PlayerHelper.lastComboStep(player);
                    if (attackShape == net.dndats.hackersandslashers.datapacks.enums.HitType.SMASH && powerStep != null) {
                        trailOverride = powerStep.trailParticle;
                    } else if (currentStep != null) {
                        trailOverride = currentStep.trailParticle;
                    }
                }
                
                if (trailOverride != null && trailOverride.base_trail != null) {
                    trailTexture = trailOverride.base_trail;
                }

                // Trail uses blade-only positions
                TrailSystem.recordPoint(entity.getId(), worldTrailStart, worldTrailEnd, weaponColor, isTrailMirrored, isLeftHand, dynamicLifetime, trailOverride);
                
                // Hitbox uses full weapon positions
                if (entity == Minecraft.getInstance().player) {
                    BladeTracker.updateBladePositions(worldHitboxStart, worldHitboxEnd, isLeftHand);
                }
            } else if (attackShape == net.dndats.hackersandslashers.datapacks.enums.HitType.THRUST) {
                // Thrust: feed blade positions for OBB hitbox, skip trail visuals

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
                    // DO NOT CHANGE THIS DISTANCE CHECK (3.5f)!
                    // It is meticulously calculated to be small enough to filter out garbage and scaled matrix coordinates
                    // generated by Iris/Oculus shader mods during shadow/composite passes, while still allowing the true player camera pass.
                    // If increased, the hitbox and trail will become giant and fly away when using shaders!
                    if (worldStart.distance(new Vector3f((float)entity.getX(), (float)entity.getY(), (float)entity.getZ())) > 3.5f) {
                        return; // Ignore GUI rendering and shader shadow/scaled passes
                    }
                    BladeTracker.updateBladePositions(worldStart, worldEnd, isLeftHand);
                }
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

        var override = ItemHelper.resolvePresetStats(stack);
        if (override != null) {
            float offsetX = override.offset_x != null ? override.offset_x : 0.0f;
            float offsetY = override.offset_y != null ? override.offset_y : 0.0f;
            float offsetZ = override.offset_z != null ? override.offset_z : 0.0f;

            if (offsetX != 0.0f || offsetY != 0.0f || offsetZ != 0.0f) {
                poseStack.translate(offsetX, offsetY, offsetZ);
            }

            if (override.scale_override != null) {
                var analysis = WeaponAnalyzerCache.getAnalysis(stack);

                // Maximum allowed scale factor to prevent absurdly oversized items
                // from mods with unreliable BakedModel geometry.
                final float MAX_SCALE = 3.0f;

                if (override.scale_override.size() >= 3) {
                    float dx = analysis.modelBounds[0] * analysis.modelScale;
                    float dy = analysis.modelBounds[1] * analysis.modelScale;
                    float dz = analysis.modelBounds[2] * analysis.modelScale;

                    float scaleX = dx > 0.001f ? override.scale_override.get(0) / dx : 1.0f;
                    float scaleY = dy > 0.001f ? override.scale_override.get(1) / dy : 1.0f;
                    float scaleZ = dz > 0.001f ? override.scale_override.get(2) / dz : 1.0f;

                    scaleX = Math.min(scaleX, MAX_SCALE);
                    scaleY = Math.min(scaleY, MAX_SCALE);
                    scaleZ = Math.min(scaleZ, MAX_SCALE);

                    poseStack.scale(scaleX, scaleY, scaleZ);
                } else if (override.scale_override.size() == 1) {
                    float baseLength = analysis.modelLength * analysis.modelScale;
                    if (baseLength > 0.001f) {
                        float s = override.scale_override.get(0) / baseLength;
                        s = Math.min(s, MAX_SCALE);
                        poseStack.scale(s, s, s);
                    }
                }
            }
        }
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
