package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.AdjustmentModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import com.zigythebird.playeranimcore.math.Vec3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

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

            float bodyBend = 0.5F;
            float torsoBend = 0.2F;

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
    }

}
