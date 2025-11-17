package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AdjustmentModifier;
import com.zigythebird.playeranimcore.enums.PlayState;
import com.zigythebird.playeranimcore.math.Vec3f;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.Optional;

public class HnSPlayerAnimationController extends PlayerAnimationController {

    private final DynamicAttackSpeedModifier speedModifier;

    public HnSPlayerAnimationController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> {

            float strength = player.getAttackStrengthScale(state.getPartialTick());
            float minSpeed = 0.45f;
            float maxSpeed = 1.35f;
            float animSpeed = Mth.lerp(strength, minSpeed, maxSpeed);
            ((HnSPlayerAnimationController)controller).speedModifier.setDynamicSpeed(animSpeed);

            return PlayState.CONTINUE;
        });
        AdjustmentModifier adjustmentModifier = new AdjustmentModifier((partName) -> {
            float rotX = 0;
            float rotY = 0;
            float rotZ = 0;

            float pitch = player.getXRot();

            float pitchRad = (float) Math.toRadians(pitch);

            switch (partName) {
                case "torso" -> {
                    rotX = pitchRad * 0.2F;
                }

                case "right_arm", "left_arm" -> {
                    rotX = pitchRad;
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
        this.addModifierLast(this.speedModifier);

    }
}
