package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AdjustmentModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.enums.PlayState;
import com.zigythebird.playeranimcore.math.Vec3f;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.Optional;

public class HnSPlayerActionController extends PlayerAnimationController {

    public final DynamicAttackSpeedModifier speedModifier;
    public final MirrorModifier mirrorModifier;

    public HnSPlayerActionController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> {

            return PlayState.CONTINUE;
        });

        AdjustmentModifier adjustmentModifier = new AdjustmentModifier((partName) -> {
            float rotX = 0;
            float rotY = 0;
            float rotZ = 0;

            float pitch = player.getXRot();
            float pitchRad = (float) Math.toRadians(pitch);

            float bodyBend = 0.05F;
            float torsoBend = 0.05F;

            float spineTotalRotation = (pitchRad * bodyBend) + (pitchRad * torsoBend);

            switch (partName) {
                case "body" -> {
                    rotX = pitchRad * bodyBend;
                }

                case "torso" -> {
                    rotX = pitchRad * torsoBend;
                }

                case "right_arm", "left_arm" -> {
                    rotX = pitchRad - spineTotalRotation;
                    rotY = 0;
                    rotZ = 0;
                }

                case "head" -> {
                    rotX = pitchRad - spineTotalRotation;
                }

                case "right_leg", "left_leg" -> {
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
        this.addModifierBefore(this.mirrorModifier);

        this.addModifierLast(new RidingLegBlocker(player));
    }

    public static class RidingLegBlocker extends AbstractModifier {
        private final AbstractClientPlayer player;

        public RidingLegBlocker(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public com.zigythebird.playeranimcore.bones.PlayerAnimBone get3DTransform(@org.jetbrains.annotations.NotNull com.zigythebird.playeranimcore.bones.PlayerAnimBone bone) {
            super.get3DTransform(bone);
            
            if (!player.isPassenger()) return bone;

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
