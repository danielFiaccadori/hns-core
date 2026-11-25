package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;

public class CrouchPostureModifier extends AbstractModifier {

    private final AbstractClientPlayer player;
    private final boolean affectTorsoAndHead;
    private final boolean affectArms;
    private final float crouchYOffset;
    private float smoothCrouch = 0.0f;

    private static final float DEFAULT_CROUCH_Y_OFFSET = -4.0f;
    private static final float CROUCH_PITCH_RAD = (float) Math.toRadians(20.0f);
    private static final float LERP_SPEED = 0.2f;

    public CrouchPostureModifier(AbstractClientPlayer player) {
        this(player, true, true, DEFAULT_CROUCH_Y_OFFSET);
    }

    public CrouchPostureModifier(AbstractClientPlayer player, boolean affectTorsoAndHead, boolean affectArms) {
        this(player, affectTorsoAndHead, affectArms, DEFAULT_CROUCH_Y_OFFSET);
    }

    public CrouchPostureModifier(AbstractClientPlayer player, boolean affectTorsoAndHead, boolean affectArms, float crouchYOffset) {
        this.player = player;
        this.affectTorsoAndHead = affectTorsoAndHead;
        this.affectArms = affectArms;
        this.crouchYOffset = crouchYOffset;
    }

    /**
     * Updates the smooth crouch progress on each animation tick.
     *
     * @param state the animation data state
     */
    @Override
    public void setupAnim(AnimationData state) {
        super.setupAnim(state);
        boolean canCrouch = player != null && player.isCrouching() && !PlayerHelper.isGrappling(player);
        float targetCrouch = canCrouch ? 1.0f : 0.0f;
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
        if (affectTorsoAndHead) {
            if (name.equals("torso")) {
                bone.setRotX(bone.getRotX() + smoothCrouch * CROUCH_PITCH_RAD);
                bone.setPosY(bone.getPosY() + smoothCrouch * crouchYOffset);
            } else if (name.equals("head")) {
                bone.setPosY(bone.getPosY() + smoothCrouch * crouchYOffset);
            }
        }

        if (affectArms) {
            if (name.equals("right_arm") || name.equals("left_arm")) {
                bone.setPosY(bone.getPosY() + smoothCrouch * crouchYOffset);
            }
        }

        return bone;
    }
}
