package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.AdjustmentModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import com.zigythebird.playeranimcore.math.Vec3f;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;

import net.dndats.api.animations.modifiers.BodyAlignmentModifier;
import net.dndats.api.animations.modifiers.RidingLegModifier;
import net.dndats.api.animations.modifiers.WeaponReachModifier;
import net.dndats.api.animations.modifiers.CrosshairAimModifier;
import net.dndats.api.animations.modifiers.CameraHeightSyncModifier;
import net.dndats.api.animations.modifiers.CrouchPostureModifier;
import net.dndats.api.animations.modifiers.FirstPersonBoneCameraModifier;
import net.dndats.api.animations.modifiers.ProceduralDashLegModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;

public class HnSPlayerAttackController extends PlayerAnimationController {

    public final DynamicAttackSpeedModifier speedModifier;
    public final MirrorModifier mirrorModifier;
    public ResourceLocation currentAnim = null;
    public boolean isCancelling = false;
    public int fadeOutTicks = 0;
    public float smoothPitch = 0f;

    // ─── Aim-Following Tuning Constants ──────────────────────────────────────────
    //
    // These values control how much the upper body bends to follow the crosshair
    // vertically during attack animations. References: Vermintide 2, Chivalry 2.
    //
    // BODY_FACTOR + TORSO_FACTOR = total proportion absorbed by the spine.
    // The remainder (1 - sum) goes to the arms, pointing the weapon at the crosshair.
    // ──────────────────────────────────────────────────────────────────────────────

    /**
     * Maximum vertical bend angle (in degrees). Beyond this, the soft-clamp
     * smooths the rotation.
     */
    private static final float MAX_VERTICAL_AIM_DEGREES = 85.0f;

    /** Fraction of pitch absorbed by the "body" bone (hips/lower spine). */
    private static final float BODY_FACTOR = 0.50f;

    /** Fraction of pitch absorbed by the "torso" bone (chest/shoulders). */
    private static final float TORSO_FACTOR = 0.20f;

    /**
     * Leg compensation when looking down (counter-weight to avoid "floating").
     */
    private static final float LEG_DOWN_FACTOR = 0.25f;

    /**
     * Leg compensation when looking up (slight counter-weight for stability).
     */
    private static final float LEG_UP_FACTOR = 0.10f;

    /**
     * Smooth soft-clamp based on smoothstep.
     * Instead of abruptly cutting the pitch at the limit, it gradually decelerates,
     * allowing a ~20% compressed overshoot. This prevents visual "snapping"
     * when the player crosses the max angle quickly.
     *
     * @param value the input value (pitch in radians)
     * @param limit the soft limit (MAX_VERTICAL_AIM_DEGREES converted to rad)
     * @return the value with soft-clamp applied
     */
    private static float softClamp(float value, float limit) {
        float abs = Math.abs(value);
        if (abs <= limit)
            return value;

        float sign = Math.signum(value);
        float excess = abs - limit;
        float maxExcess = (float) Math.toRadians(90.0) - limit;

        // Avoid division by zero in edge cases
        if (maxExcess <= 0.0001f)
            return sign * limit;

        float t = Math.min(excess / maxExcess, 1.0f);

        // Smoothstep: compresses excess into 20% extra limit
        // 3t² - 2t³ creates a smooth deceleration S-curve
        float dampened = limit + (limit * 0.2f) * (3.0f * t * t - 2.0f * t * t * t);
        return sign * dampened;
    }

    public HnSPlayerAttackController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> {
            if (!controller.isActive())
                return PlayState.STOP;
            return PlayState.CONTINUE;
        });
        // Spine Bending Modifier: This modifier dynamically adds Euler rotation offsets to the spine, legs, and arms
        // to make the character's body naturally lean into the aim pitch, applying smooth damping and constraints.
        AdjustmentModifier adjustmentModifier = new AdjustmentModifier((partName) -> {
            if (this.isCancelling)
                return Optional.of(new AdjustmentModifier.PartModifier(
                        new Vec3f(0, 0, 0),
                        Vec3f.ZERO,
                        Vec3f.ZERO));

            float rotX = 0;
            float rotY = 0;
            float rotZ = 0;
            float posX = 0;
            float posY = 0;
            float posZ = 0;

            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            float targetPitch = player.getViewXRot(partialTicks);

            ClientCombatState state = ComboManager.getState(player);
            if (state != null && state.currentMoveId != null) {
                MoveDefinition currentMove = MoveDefinitionLoader.INSTANCE.getMove(state.currentMoveId);
                if (currentMove != null) {
                    if (currentMove.hitType == HitType.SLAM || currentMove.hitType == HitType.SMASH) {
                        HnSPlayerAttackController.this.smoothPitch = 0f;
                        return Optional.of(new AdjustmentModifier.PartModifier(
                                Vec3f.ZERO,
                                Vec3f.ZERO,
                                Vec3f.ZERO));
                    } else if (currentMove.hitType == HitType.THRUST) {
                        float limit = 35.0f;
                        if (targetPitch > limit) {
                            targetPitch = targetPitch - limit;
                        } else if (targetPitch < -limit) {
                            targetPitch = targetPitch + limit;
                        } else {
                            targetPitch = 0f;
                        }
                    } else if (currentMove.hitType == HitType.SLASH) {
                    } else {
                        targetPitch = 0f;
                    }
                }
            }

            HnSPlayerAttackController.this.smoothPitch = Mth.lerp(0.15f, HnSPlayerAttackController.this.smoothPitch, targetPitch);
            float pitchRad = (float) Math.toRadians(HnSPlayerAttackController.this.smoothPitch);

            float maxBendRad = (float) Math.toRadians(MAX_VERTICAL_AIM_DEGREES);
            float clampedPitch = softClamp(pitchRad, maxBendRad);

            float totalSpineBend = (clampedPitch * BODY_FACTOR) + (clampedPitch * TORSO_FACTOR);
            float lookDownFactor = Math.max(0, clampedPitch) / maxBendRad;

            switch (partName) {
                case "body" -> {
                    rotX = clampedPitch * BODY_FACTOR;
                    posZ = lookDownFactor * 4.0f;
                    posY = lookDownFactor * 1.5f;
                }

                case "torso" -> {
                    rotX = clampedPitch * TORSO_FACTOR;
                }

                case "head" -> {
                    rotX = clampedPitch - totalSpineBend;
                }

                case "right_arm", "left_arm", "right_item", "left_item" -> {
                    rotX = pitchRad - totalSpineBend;
                }
                
                case "right_leg", "left_leg" -> {
                    rotX = -clampedPitch * LEG_DOWN_FACTOR;
                    posZ = lookDownFactor * -4.0f;
                    posY = lookDownFactor * -1.5f;
                }
            }

            return Optional.of(new AdjustmentModifier.PartModifier(
                    new Vec3f(rotX, 0, 0),
                    Vec3f.ZERO,
                    new Vec3f(posX, posY, posZ)));
        });

        this.addModifierBefore(adjustmentModifier);

        this.speedModifier = new DynamicAttackSpeedModifier(1.0F);
        this.mirrorModifier = new MirrorModifier();

        this.mirrorModifier.enabled = false;

        this.addModifierLast(this.speedModifier);
        this.addModifierBefore(this.mirrorModifier);

        this.addModifierLast(new BodyAlignmentModifier(player));
        this.addModifierLast(new RidingLegModifier(player));
        this.addModifierLast(new WeaponReachModifier(player));
        this.addModifierLast(new CrosshairAimModifier(player));
        FirstPersonBoneCameraModifier.attachTo(this, player, () -> this.currentAnim, () -> this.mirrorModifier.enabled);
        this.addModifierLast(new CameraHeightSyncModifier(player));
        this.addModifierLast(new CrouchPostureModifier(player, false, true, -4.0f));
        this.addModifierLast(new ProceduralDashLegModifier(player));
        this.addModifierLast(
                new AnimationSoundModifier(() -> this.currentAnim, () -> this.speedModifier.getDynamicSpeed()));
    }

    @Override
    public boolean replaceAnimationWithFade(
            AbstractFadeModifier fadeModifier,
            ResourceLocation resourceLocation) {
        if (resourceLocation != null && resourceLocation.getPath().equals("idle")) {
            this.isCancelling = true;
        } else {
            this.isCancelling = false;
            this.currentAnim = resourceLocation;
        }
        return super.replaceAnimationWithFade(fadeModifier, resourceLocation);
    }
}
