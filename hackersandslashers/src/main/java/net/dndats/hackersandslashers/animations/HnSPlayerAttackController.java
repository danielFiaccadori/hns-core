package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranimcore.animation.layered.modifier.AdjustmentModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.math.Vec3f;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

import net.dndats.hackersandslashers.scripting.enums.HitType;

import net.dndats.hackersandslashers.animations.modifiers.BodyAlignmentModifier;
import net.dndats.hackersandslashers.animations.modifiers.RidingLegModifier;
import net.dndats.hackersandslashers.animations.modifiers.WeaponReachModifier;
import net.dndats.hackersandslashers.animations.modifiers.CrosshairAimModifier;
import net.dndats.hackersandslashers.animations.modifiers.CameraHeightSyncModifier;
import net.dndats.hackersandslashers.animations.modifiers.CrouchPostureModifier;
import net.dndats.hackersandslashers.animations.modifiers.FirstPersonBoneCameraModifier;
import net.dndats.hackersandslashers.animations.modifiers.ProceduralDashLegModifier;

/**
 * Animation controller driving active melee/ability attack animations, vertical aim spine compensation,
 * and fade-out alignment preservation on {@link PlayerAnimator#ATTACK_LAYER}.
 */
public class HnSPlayerAttackController extends HnSPlayerBaseController {

    public final DynamicAttackSpeedModifier speedModifier;
    public final MirrorModifier mirrorModifier;
    public boolean fadeLocksBodyAlignment = false;
    public float smoothSpinePitch = 0f;
    public float smoothArmPitch = 0f;
    private VerticalAimHelper.VerticalAimSolution currentAimSolution = VerticalAimHelper.VerticalAimSolution.ZERO;

    public HnSPlayerAttackController(AbstractClientPlayer player) {
        super(player);
        // Spine Bending Modifier: dynamically tilts hips, torso, head, and legs to follow vertical aim,
        // while the shared "arms" bone bends both arms together directly toward the camera.
        AdjustmentModifier adjustmentModifier = new AdjustmentModifier((partName) -> {
            if (this.isCancelling) {
                return Optional.of(new AdjustmentModifier.PartModifier(
                        new Vec3f(0, 0, 0),
                        Vec3f.ZERO,
                        Vec3f.ZERO));
            }

            VerticalAimHelper.VerticalAimSolution sol = this.currentAimSolution;
            float rotX = 0;
            float posY = 0;
            float posZ = 0;

            switch (partName) {
                case "body" -> {
                    rotX = sol.bodyRotX();
                    posY = sol.bodyPosY();
                    posZ = sol.bodyPosZ();
                }
                case "torso" -> rotX = sol.torsoRotX();
                case "head" -> rotX = sol.headRotX();
                case "right_arm", "left_arm", "right_item", "left_item" -> {
                    if (Math.abs(sol.legacyArmEulerRotX()) <= 1.0E-5f) {
                        return Optional.empty();
                    }
                    rotX = sol.legacyArmEulerRotX();
                }
                case "right_leg", "left_leg" -> {
                    rotX = sol.legRotX();
                    posY = sol.legPosY();
                    posZ = sol.legPosZ();
                }
                default -> {
                    return Optional.empty();
                }
            }

            return Optional.of(new AdjustmentModifier.PartModifier(
                    new Vec3f(rotX, 0, 0),
                    Vec3f.ZERO,
                    new Vec3f(0, posY, posZ)));
        });

        this.addModifierBefore(adjustmentModifier);

        this.speedModifier = new DynamicAttackSpeedModifier(1.0F);
        this.mirrorModifier = new MirrorModifier();

        this.mirrorModifier.enabled = false;

        this.addModifierLast(this.speedModifier);
        this.addModifierBefore(this.mirrorModifier);

        this.addModifierLast(new BodyAlignmentModifier(player, true, () -> this.isCancelling && this.fadeLocksBodyAlignment));
        this.addModifierLast(new RidingLegModifier(player));
        this.addModifierLast(new WeaponReachModifier(player));
        this.addModifierLast(new CrosshairAimModifier());
        FirstPersonBoneCameraModifier.attachTo(this, player, () -> this.currentAnim, () -> this.mirrorModifier.enabled);
        this.addModifierLast(new CameraHeightSyncModifier(player));
        this.addModifierLast(new CrouchPostureModifier(player, false, true, -4.0f));
        this.addModifierLast(new ProceduralDashLegModifier(player));
        this.addModifierLast(
                new AnimationSoundModifier(() -> this.currentAnim, () -> this.speedModifier.getDynamicSpeed()));
    }

    @Override
    protected void onBeforePlayAnimation(ResourceLocation resourceLocation) {
        this.fadeLocksBodyAlignment = false;
        if ((!this.isActive() || this.isCancelling) && getPlayer() instanceof AbstractClientPlayer clientPlayer) {
            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            float cameraPitch = clientPlayer.getViewXRot(partialTicks);
            HitType activeHitType = CombatHelper.resolveActiveAttackHitType(clientPlayer);
            this.smoothSpinePitch = VerticalAimHelper.resolveAttackSpineTargetPitch(cameraPitch, activeHitType);
            this.smoothArmPitch = VerticalAimHelper.resolveAttackArmTargetPitch(cameraPitch, activeHitType);
            this.currentAimSolution = VerticalAimHelper.computeAttackSolution(this.smoothSpinePitch, this.smoothArmPitch, activeHitType);
            this.armsAimPitchRad = this.currentAimSolution.armsPitchRad();
            this.thrustSingleArmPitchRad = this.currentAimSolution.thrustSingleArmPitchRad();
        }
    }

    @Override
    protected void updateAimState(float partialTicks) {
        if (!(getPlayer() instanceof AbstractClientPlayer clientPlayer)) {
            this.currentAimSolution = VerticalAimHelper.VerticalAimSolution.ZERO;
            this.armsAimPitchRad = 0.0f;
            this.thrustSingleArmPitchRad = 0.0f;
            return;
        }
        HitType activeHitType = CombatHelper.resolveActiveAttackHitType(clientPlayer);
        if (activeHitType != null && activeHitType.locksVerticalAim()) {
            this.smoothSpinePitch = 0.0f;
            this.smoothArmPitch = 0.0f;
            this.currentAimSolution = VerticalAimHelper.VerticalAimSolution.ZERO;
            this.armsAimPitchRad = 0.0f;
            this.thrustSingleArmPitchRad = 0.0f;
            return;
        }

        float cameraPitch = clientPlayer.getViewXRot(partialTicks);
        float targetSpinePitch = VerticalAimHelper.resolveAttackSpineTargetPitch(cameraPitch, activeHitType);
        float targetArmPitch = VerticalAimHelper.resolveAttackArmTargetPitch(cameraPitch, activeHitType);

        this.smoothSpinePitch = Mth.lerp(0.5f, this.smoothSpinePitch, targetSpinePitch);
        this.smoothArmPitch = Mth.lerp(0.5f, this.smoothArmPitch, targetArmPitch);
        this.currentAimSolution = VerticalAimHelper.computeAttackSolution(this.smoothSpinePitch, this.smoothArmPitch, activeHitType);
        this.armsAimPitchRad = this.currentAimSolution.armsPitchRad();
        this.thrustSingleArmPitchRad = this.currentAimSolution.thrustSingleArmPitchRad();
    }

    @Override
    protected void onCancelToIdle() {
        HitType activeHitType = getPlayer() instanceof AbstractClientPlayer clientPlayer
                ? CombatHelper.resolveActiveAttackHitType(clientPlayer)
                : null;
        this.fadeLocksBodyAlignment = activeHitType != null && activeHitType.locksBodyAlignment();
    }
}
