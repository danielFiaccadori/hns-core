package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AdjustmentModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.enums.PlayState;
import com.zigythebird.playeranimcore.math.Vec3f;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import net.dndats.hackersandslashers.animations.modifiers.FirstPersonBoneCameraModifier;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;


public class HnSPlayerActionController extends PlayerAnimationController {

    public final DynamicAttackSpeedModifier speedModifier;
    public final MirrorModifier mirrorModifier;
    public ResourceLocation currentAnim = null;
    public boolean isCancelling = false;
    public int fadeOutTicks = 0;

    public HnSPlayerActionController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> {
            if (!controller.isActive()) return PlayState.STOP;
            return PlayState.CONTINUE;
        });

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

            ClientCombatState state = ComboManager
                    .getState(player);
            float targetCharge = state.isPowerAttackCharging ? 1.0f : 0.0f;

            // Only update the blend weight once per entity render to avoid super-speed
            // lerping
            if (partName.equals("body")) {
                state.chargeBlendWeight = Mth.lerp(0.15f, state.chargeBlendWeight, targetCharge);
            }
            float cw = state.chargeBlendWeight;

            // Dynamic camera bending based on pitchRad
            // Looking up (negative pitch) yields negative dynamicLean.
            float dynamicLean = cw * pitchRad;

            // Vault Tilt Logic
            float vaultTiltAmountX = 0; // Forward/Backward rotation (RotX)
            float vaultTiltAmountZ = 0; // Sideways rotation (RotZ)
            if (state.vaultAnimStartTick != -1) {
                int ticksSinceVault = player.tickCount - state.vaultAnimStartTick;
                if (ticksSinceVault < 20) {
                    // Animation length is usually ~1 second (20 ticks). Let's use a sine wave to
                    // smooth the tilt.
                    float progress = ticksSinceVault / 20f; // 0 to 1
                    float ease = (float) Math.sin(progress * Math.PI); // Peaks at 0.5 (10 ticks)

                    // state.vaultTiltZ is forward tilt. Forward tilt is negative RotX.
                    vaultTiltAmountX = -state.vaultTiltZ * 0.4f * ease;

                    // state.vaultTiltX is sideways tilt. Left is positive RotZ, right is negative.
                    vaultTiltAmountZ = state.vaultTiltX * 0.4f * ease;
                } else {
                    if (partName.equals("body")) {
                        state.vaultAnimStartTick = -1; // Reset when done
                    }
                }
            }

            switch (partName) {
                case "body" -> {
                    rotX = (pitchRad * bodyBend) + (dynamicLean * 0.15f) + vaultTiltAmountX;
                    rotZ = vaultTiltAmountZ;
                }

                case "torso" -> {
                    rotX = (pitchRad * torsoBend) + (dynamicLean * 0.15f) + (vaultTiltAmountX * 0.5f);
                    rotZ = (vaultTiltAmountZ * 0.5f);
                }

                case "right_arm", "left_arm" -> {
                    // Keep arms straight relative to pose (ignoring camera pitch)
                    rotX = Mth.lerp(cw, pitchRad - spineTotalRotation, 0f);
                    rotY = 0;
                    rotZ = 0;
                }

                case "head" -> {
                    // Head compensates torso exaggeration to remain aligned with crosshair
                    rotX = (pitchRad - spineTotalRotation) - (dynamicLean * 0.6f) - (vaultTiltAmountX * 1.5f);
                    rotZ = -vaultTiltAmountZ * 1.5f;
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
        this.addModifierBefore(this.mirrorModifier);

        this.addModifierLast(new RidingLegBlocker(player));
        FirstPersonBoneCameraModifier.attachTo(this, player, () -> this.currentAnim, () -> this.mirrorModifier.enabled);
        this.addModifierLast(new AnimationSoundModifier(() -> this.currentAnim, () -> this.speedModifier.getDynamicSpeed()));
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
