package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranimcore.animation.layered.modifier.AdjustmentModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.math.Vec3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

import net.dndats.hackersandslashers.animations.modifiers.BodyAlignmentModifier;
import net.dndats.hackersandslashers.animations.modifiers.CrosshairAimModifier;
import net.dndats.hackersandslashers.animations.modifiers.FirstPersonBoneCameraModifier;
import net.dndats.hackersandslashers.animations.modifiers.RidingLegModifier;

/**
 * Animation controller dedicated to parry, guard, and defensive stance animations
 * on {@link PlayerAnimator#DEFENSE_LAYER}.
 */
public class HnSPlayerDefenseController extends HnSPlayerBaseController {

    public final DynamicAttackSpeedModifier speedModifier;
    public final MirrorModifier mirrorModifier;
    public final FirstPersonCameraModifier cameraModifier;

    public HnSPlayerDefenseController(AbstractClientPlayer player) {
        super(player);
        AdjustmentModifier adjustmentModifier = new AdjustmentModifier((partName) -> {
            if (this.isCancelling) return Optional.of(new AdjustmentModifier.PartModifier(
                    new Vec3f(0, 0, 0),
                    Vec3f.ZERO,
                    Vec3f.ZERO
            ));
            
            float rotX = 0;
            float rotY = 0;
            float rotZ = 0;

            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            float pitch = player.getViewXRot(partialTicks);
            float pitchRad = (float) Math.toRadians(pitch);

            float bodyFactor = 0.5F;
            float torsoFactor = 0.2F;

            float totalSpineBend = (pitchRad * bodyFactor) + (pitchRad * torsoFactor);

            switch (partName) {
                case "body" -> {
                    rotX = pitchRad * bodyFactor;
                }

                case "torso" -> {
                    rotX = pitchRad * torsoFactor;
                }

                case "right_leg", "left_leg" -> {
                    if (player.isPassenger()) {
                        return Optional.empty();
                    }

                    if (pitch > 0) {
                        rotX = -pitchRad * 0.30F;
                    }
                }

                default -> {
                    return Optional.empty();
                }
            }

            return Optional.of(new AdjustmentModifier.PartModifier(
                    new Vec3f(rotX, rotY, rotZ),
                    new Vec3f(0, 0, 0),
                    new Vec3f(0, 0, 0)
            ));
        });

        this.addModifierBefore(adjustmentModifier);

        this.speedModifier = new DynamicAttackSpeedModifier(1.0F);
        this.mirrorModifier = new MirrorModifier();

        this.mirrorModifier.enabled = false;

        this.addModifierLast(this.speedModifier);
        this.addModifierBefore(new CrosshairAimModifier());
        this.addModifierBefore(this.mirrorModifier);

        this.addModifierLast(new BodyAlignmentModifier(player, false));
        this.addModifierLast(new RidingLegModifier(player));
        FirstPersonBoneCameraModifier.attachTo(this, player, () -> this.currentAnim, () -> this.mirrorModifier.enabled);
        this.addModifierLast(new AnimationSoundModifier(() -> this.currentAnim, () -> this.speedModifier.getDynamicSpeed()));

        this.cameraModifier = new FirstPersonCameraModifier();
        this.addModifierLast(this.cameraModifier);
    }

    @Override
    protected void updateAimState(float partialTicks) {
        if (!(getPlayer() instanceof AbstractClientPlayer clientPlayer)) {
            this.armsAimPitchRad = 0.0f;
            return;
        }
        float pitchRad = (float) Math.toRadians(clientPlayer.getViewXRot(partialTicks));
        float totalSpineBend = (pitchRad * VerticalAimHelper.BODY_FACTOR) + (pitchRad * VerticalAimHelper.TORSO_FACTOR);
        this.armsAimPitchRad = pitchRad - totalSpineBend;
    }

    @Override
    protected void onBeforePlayAnimation(ResourceLocation resourceLocation) {
        if (!this.isActive() || this.isCancelling) {
            this.cameraModifier.reset();
        }
    }

}
