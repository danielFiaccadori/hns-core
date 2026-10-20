package net.dndats.api.animations.modifiers;

import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

public class CrouchPostureModifier extends AbstractModifier {

    private final AbstractClientPlayer player;
    private float smoothCrouch = 0.0f;

    private static final float CROUCH_Y_OFFSET = -4.0f;
    private static final float CROUCH_PITCH_RAD = (float) Math.toRadians(20.0f);
    private static final float LERP_SPEED = 0.2f;

    public CrouchPostureModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    /**
     * Updates the smooth crouch progress on each animation tick.
     *
     * @param state the animation data state
     */
    @Override
    public void setupAnim(AnimationData state) {
        super.setupAnim(state);
        float targetCrouch = (player != null && player.isCrouching()) ? 1.0f : 0.0f;
        smoothCrouch = Mth.lerp(LERP_SPEED, smoothCrouch, targetCrouch);
        if (smoothCrouch < 0.001f) {
            smoothCrouch = 0.0f;
        }
    }

    /**
     * Applies procedural crouch offsets to the upper body bones while keeping hips and legs intact.
     *
     * @param bone the player animation bone being transformed
     * @return the transformed bone
     */
    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);
        if (smoothCrouch <= 0.0f) {
            return bone;
        }

        String name = bone.getName();
        switch (name) {
            case "torso" -> {
                bone.setRotX(bone.getRotX() + smoothCrouch * CROUCH_PITCH_RAD);
                bone.setPosY(bone.getPosY() + smoothCrouch * CROUCH_Y_OFFSET);
            }
            case "head", "right_arm", "left_arm", "right_item", "left_item" -> {
                bone.setPosY(bone.getPosY() + smoothCrouch * CROUCH_Y_OFFSET);
            }
        }

        return bone;
    }
}
