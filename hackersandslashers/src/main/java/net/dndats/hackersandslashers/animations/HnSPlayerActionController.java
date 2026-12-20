package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranimcore.animation.layered.modifier.AdjustmentModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.math.Vec3f;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import net.dndats.hackersandslashers.animations.modifiers.CrosshairAimModifier;
import net.dndats.hackersandslashers.animations.modifiers.FirstPersonBoneCameraModifier;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;

/**
 * Animation controller managing charged power-attack holds, bashes, vault tilts, and action gestures
 * on {@link PlayerAnimator#ACTION_LAYER}.
 */
public class HnSPlayerActionController extends HnSPlayerBaseController {

    public final DynamicAttackSpeedModifier speedModifier;
    public final MirrorModifier mirrorModifier;

    public HnSPlayerActionController(AbstractClientPlayer player) {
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

            float pitch = player.getXRot();
            float pitchRad = (float) Math.toRadians(pitch);

            float bodyBend = 0.05F;
            float torsoBend = 0.05F;

            float spineTotalRotation = (pitchRad * bodyBend) + (pitchRad * torsoBend);

            float cw = ComboManager.getState(player).chargeBlendWeight;

            // Dynamic camera bending based on pitchRad
            // Looking up (negative pitch) yields negative dynamicLean.
            float dynamicLean = cw * pitchRad;

            switch (partName) {
                case "body" -> {
                    rotX = (pitchRad * bodyBend) + (dynamicLean * 0.15f);
                    rotZ = 0f;
                }

                case "torso" -> {
                    rotX = (pitchRad * torsoBend) + (dynamicLean * 0.15f);
                    rotZ = 0f;
                }

                case "head" -> {
                    // Head compensates torso exaggeration to remain aligned with crosshair
                    rotX = (pitchRad - spineTotalRotation) - (dynamicLean * 0.6f);
                    rotZ = 0f;
                }

                case "right_leg", "left_leg" -> {
                    if (pitch > 0) {
                        rotX = -pitchRad * 0.30F; // Standard behavior looking down
                    } else {
                        rotX = 0;
                    }
                    // Legs shift backwards when looking up (negative pitch -> negative dynamicLean -> positive rotX)
                    rotX -= dynamicLean * 0.5f;
                }

                default -> {
                    return Optional.empty();
                }
            }

            return Optional.of(new AdjustmentModifier.PartModifier(
                    new Vec3f(rotX, rotY, rotZ),
                    new Vec3f(0, 0, 0),
                    new Vec3f(0, 0, 0)));
        });

        this.addModifierBefore(adjustmentModifier);

        this.speedModifier = new DynamicAttackSpeedModifier(1.0F);
        this.mirrorModifier = new MirrorModifier();

        this.mirrorModifier.enabled = false;

        this.addModifierLast(this.speedModifier);
        this.addModifierBefore(new CrosshairAimModifier());
        this.addModifierBefore(this.mirrorModifier);

        this.addModifierLast(new RidingLegBlocker(player));
        FirstPersonBoneCameraModifier.attachTo(this, player, () -> this.currentAnim, () -> this.mirrorModifier.enabled);
        this.addModifierLast(new AnimationSoundModifier(() -> this.currentAnim, () -> this.speedModifier.getDynamicSpeed()));
    }

    @Override
    protected void updateAimState(float partialTicks) {
        if (!(getPlayer() instanceof AbstractClientPlayer clientPlayer)) {
            this.armsAimPitchRad = 0.0f;
            return;
        }
        ClientCombatState state = ComboManager.getState(clientPlayer);
        float targetCharge = state.isPowerAttackCharging ? 1.0f : 0.0f;
        state.chargeBlendWeight = Mth.lerp(0.15f, state.chargeBlendWeight, targetCharge);

        float pitchRad = (float) Math.toRadians(clientPlayer.getViewXRot(partialTicks));
        float spineTotalRotation = (pitchRad * 0.05F) + (pitchRad * 0.05F);
        this.armsAimPitchRad = Mth.lerp(state.chargeBlendWeight, pitchRad - spineTotalRotation, 0.0f);
    }

    public static class RidingLegBlocker extends AbstractModifier {
        private final AbstractClientPlayer player;

        public RidingLegBlocker(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);

            if (!player.isPassenger())
                return bone;

            String name = bone.getName();
            if (name.equals("right_leg")) {
                bone.setRotX(-1.4137167F);
                bone.setRotY(0.31415927F);
                bone.setRotZ(0.07853982F);
            } else if (name.equals("left_leg")) {
                bone.setRotX(-1.4137167F);
                bone.setRotY(-0.31415927F);
                bone.setRotZ(-0.07853982F);
            }

            return bone;
        }
    }
}
