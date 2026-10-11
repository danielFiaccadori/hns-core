package net.dndats.hackersandslashers.client.rendering;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.dndats.api.animations.FirstPersonCameraModifier;
import net.dndats.hackersandslashers.datapacks.models.WeaponHitboxData;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/**
 * Centralizes visual transformations (offsets, first-person inertia tilt, scale overrides)
 * applied to weapons across all rendering pipelines (PAL first-person pass and Vanilla).
 */
public class WeaponRenderTransformHelper {

    private static final float MAX_SCALE = 3.0f;

    public static void applyTransforms(LivingEntity entity, ItemStack stack, boolean isLeftHand, PoseStack poseStack, boolean isFirstPerson) {
        if (stack.isEmpty()) return;

        WeaponStatOverride override = ItemHelper.resolvePresetStats(stack);
        if (override == null) return;

        // 1. Positional Offsets
        float offsetX = override.offset_x != null ? override.offset_x : 0.0f;
        float offsetY = override.offset_y != null ? override.offset_y : 0.0f;
        float offsetZ = override.offset_z != null ? override.offset_z : 0.0f;

        if (offsetX != 0.0f || offsetY != 0.0f || offsetZ != 0.0f) {
            poseStack.translate(offsetX, offsetY, offsetZ);
        }

        // 2. Weapon Inertia Tilt (First-Person, Local Player)
        if (isFirstPerson && entity == Minecraft.getInstance().player) {
            WeaponStatOverride.WeaponHandlingData handling = override.handling != null ? override.handling : new WeaponStatOverride.WeaponHandlingData();
            float wepInertia = handling.weapon_inertia_tilt > 0.0f ? handling.weapon_inertia_tilt : handling.inertia_tilt;

            if (wepInertia > 0.001f) {
                var analysis = WeaponAnalyzerCache.getAnalysis(stack);
                float weaponLength = (analysis != null) ? (analysis.modelLength * analysis.modelScale) : 1.0f;
                Vector3f hitboxEnd = resolveHitboxEnd(override.hitboxData, weaponLength);
                float bladeLength = hitboxEnd.length();
                if (bladeLength <= 0.05f) bladeLength = 1.0f;

                // Tip lever ratio: baseline is a standard 1.2m sword
                float tipLever = Mth.clamp(bladeLength / 1.2f, 0.4f, 2.5f);
                float weight = handling.weight > 0.0f ? handling.weight : 1.0f;
                float attackDampen = FirstPersonCameraModifier.isCurrentlyAttacking ? 0.25f : 1.0f;

                // Strafe weapon tilt: opposes lateral movement, intensity scales directly with weapon weight
                float strafeWeaponTilt = -FirstPersonCameraModifier.currentStrafe * 8.5f * wepInertia * tipLever * weight * attackDampen;

                // Angular inertia tilt: opposes camera movement, walking step, and strafing, scaled by weapon tip length and weight
                float tiltYaw = (FirstPersonCameraModifier.currentVelocityYaw * wepInertia * 3.0f * tipLever * weight * attackDampen)
                        + (float) Math.toDegrees(FirstPersonCameraModifier.currentStepWeaponYaw)
                        + strafeWeaponTilt;
                float tiltPitch = (-FirstPersonCameraModifier.currentVelocityPitch * wepInertia * 2.5f * tipLever * weight * attackDampen)
                        + (float) Math.toDegrees(FirstPersonCameraModifier.currentStepWeaponPitch);

                // Clamp to natural ranges (prevent flipping or distortion)
                tiltYaw = Mth.clamp(tiltYaw, -25.0f, 25.0f);
                tiltPitch = Mth.clamp(tiltPitch, -20.0f, 20.0f);

                // In Minecraft's item render space, the blade extends along +Y.
                // Rotating around Z tilts the blade horizontally (yaw in screen space).
                // Rotating around X tilts the blade forward/backward (pitch in screen space).
                float handSign = isLeftHand ? -1.0f : 1.0f;
                poseStack.mulPose(Axis.ZP.rotationDegrees(tiltYaw * handSign));
                poseStack.mulPose(Axis.XP.rotationDegrees(tiltPitch));
            }
        }

        // 3. Scale Override
        if (override.scale_override != null) {
            var analysis = WeaponAnalyzerCache.getAnalysis(stack);
            if (analysis != null) {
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

    public static Vector3f resolveHitboxEnd(WeaponHitboxData hitboxData, float weaponLength) {
        float multiplier = (hitboxData != null && hitboxData.rangeMultiplier != null) ? hitboxData.rangeMultiplier : 1.0f;
        if (hitboxData != null) {
            Vector3f override = hitboxData.getHitboxEnd();
            if (override != null) return new Vector3f(override.x, override.y * multiplier, override.z);
        }
        return new Vector3f(0.0f, weaponLength * multiplier, 0.0f);
    }
}
