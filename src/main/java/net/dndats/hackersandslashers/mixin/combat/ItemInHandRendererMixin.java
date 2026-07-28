package net.dndats.hackersandslashers.mixin.combat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.datapacks.enums.UsedHand;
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

                float offsetUp = 0.5f;

                var override = ItemHelper.resolvePresetStats(stack);
                Vector3f start = null;
                Vector3f end = null;
                if (override != null && override.visuals != null) {
                    start = override.visuals.getTrailStart();
                    end = override.visuals.getTrailEnd();
                }
                
                if (start != null && end != null) {
                    offsetUp = (start.y + end.y) / 2.0f;
                } else {
                    var analysis = WeaponAnalyzerCache.getAnalysis(stack);
                    // Use a base unit length for the center point offset
                    float baseReach = 1.5f; 
                    offsetUp = baseReach * ((analysis.bladeStartRatio + analysis.bladeEndRatio) / 2.0f);
                }

                Vector4f centerPos = new Vector4f(0.0f, offsetUp, 0.0f, 1.0f).mul(matrix);

                if (isRenderMainHand) {
                    BladeTracker.currentMainHandWeaponTipPosition.set(
                            centerPos.x + (float)cameraPos.x,
                            centerPos.y + (float)cameraPos.y,
                            centerPos.z + (float)cameraPos.z
                    );
                } else if (isRenderOffHand) {
                    BladeTracker.currentOffhandWeaponTipPosition.set(
                            centerPos.x + (float)cameraPos.x,
                            centerPos.y + (float)cameraPos.y,
                            centerPos.z + (float)cameraPos.z
                    );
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
            BladeTracker.AttackShape attackShape = BladeTracker.AttackShape.NONE;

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

            var currentStep = PlayerHelper.lastComboStep(player);
            boolean isBothHands = false;

            if (currentStep != null && currentStep.usedHand != null) {
                isBothHands = currentStep.usedHand.equals(UsedHand.BOTH);
            }

            if (!isBothHands && (isLeftHand != isAttackOffhand)) {
                return;
            }

            var override = ItemHelper.resolvePresetStats(stack);
            if (override != null && override.visuals != null) {

                if (attackShape == BladeTracker.AttackShape.SWING || attackShape == BladeTracker.AttackShape.OVERHEAD) {

                    boolean isTrailMirrored = !swingDirection.equals(BladeTracker.SwingDirection.RIGHT);
                    if (isBothHands && isLeftHand) {
                        isTrailMirrored = !isTrailMirrored;
                    }

                    BladeTracker.AttackShape currentShape = BladeTracker.getCurrentAttackShape();
                    if (currentShape == BladeTracker.AttackShape.NONE) return;

                    var analysis = WeaponAnalyzerCache.getAnalysis(stack);

                    Vector3f jsonStart = null;
                    Vector3f jsonEnd = null;

                    if (override != null && override.visuals != null) {
                        jsonStart = override.visuals.getTrailStart();
                        jsonEnd = override.visuals.getTrailEnd();
                    }

                    // Visual model length — independent of hitbox dimensions so the trail
                    // matches the actual weapon model regardless of attack shape
                    float visualWeaponLength = 1.5f;

                    if (jsonStart == null) {
                        jsonStart = new Vector3f(0.0f, visualWeaponLength * analysis.bladeStartRatio, 0.0f);
                    }
                    if (jsonEnd == null) {
                        jsonEnd = new Vector3f(0.0f, visualWeaponLength * analysis.bladeEndRatio, 0.0f);
                    }

                    Matrix4f matrix = poseStack.last().pose();
                    Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

                    Vector4f startRel = new Vector4f(jsonStart, 1.0f).mul(matrix);
                    Vector4f endRel = new Vector4f(jsonEnd, 1.0f).mul(matrix);

                    Vector3f worldStart = new Vector3f(startRel.x, startRel.y, startRel.z)
                            .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);

                    Vector3f worldEnd = new Vector3f(endRel.x, endRel.y, endRel.z)
                            .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);

                    int weaponColor = analysis.color;

                    double attackSpeedAttribute = entity.getAttributeValue(Attributes.ATTACK_SPEED);
                    float speedFactor = (float) (attackSpeedAttribute / 4.0);
                    
                    // Lifetime base generoso para persistência de retina (AAA style)
                    long baseLifetime = 250L; 
                    long dynamicLifetime = (long) (baseLifetime / Math.max(1.0f, speedFactor));
                    // Adiciona um piso mínimo para NUNCA morrer muito rápido
                    dynamicLifetime = Math.max(200L, dynamicLifetime);

                    TrailSystem.recordPoint(entity.getId(), worldStart, worldEnd, weaponColor, isTrailMirrored, dynamicLifetime);
                    
                    if (entity == Minecraft.getInstance().player) {
                        BladeTracker.updateBladePositions(worldStart, worldEnd);
                    }
                } else if (attackShape == BladeTracker.AttackShape.THRUST) {
                    // Thrust: feed blade positions for OBB hitbox, skip trail visuals for now
                    var analysis = WeaponAnalyzerCache.getAnalysis(stack);

                    Vector3f jsonStart = null;
                    Vector3f jsonEnd = null;

                    if (override != null && override.visuals != null) {
                        jsonStart = override.visuals.getTrailStart();
                        jsonEnd = override.visuals.getTrailEnd();
                    }

                    // Visual model length — independent of hitbox dimensions
                    float visualWeaponLength = 1.5f;

                    if (jsonStart == null) {
                        jsonStart = new Vector3f(0.0f, visualWeaponLength * analysis.bladeStartRatio, 0.0f);
                    }
                    if (jsonEnd == null) {
                        jsonEnd = new Vector3f(0.0f, visualWeaponLength * analysis.bladeEndRatio, 0.0f);
                    }

                    Matrix4f matrix = poseStack.last().pose();
                    Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

                    Vector4f startRel = new Vector4f(jsonStart, 1.0f).mul(matrix);
                    Vector4f endRel = new Vector4f(jsonEnd, 1.0f).mul(matrix);

                    Vector3f worldStart = new Vector3f(startRel.x, startRel.y, startRel.z)
                            .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);

                    Vector3f worldEnd = new Vector3f(endRel.x, endRel.y, endRel.z)
                            .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);

                    if (entity == Minecraft.getInstance().player) {
                        BladeTracker.updateBladePositions(worldStart, worldEnd);
                    }
                }
            }
        }
    }
}
