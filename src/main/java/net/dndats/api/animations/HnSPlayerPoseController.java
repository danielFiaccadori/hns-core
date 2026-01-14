package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

public class HnSPlayerPoseController extends PlayerAnimationController {

    public final MirrorModifier mirrorModifier;

    public HnSPlayerPoseController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> PlayState.CONTINUE);

        this.mirrorModifier = new MirrorModifier();

        this.mirrorModifier.enabled = false;

        this.addModifierBefore(this.mirrorModifier);
//        this.addModifierLast(new BodyAlignmentModifier(player));
    }

    public static class BodyAlignmentModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        public BodyAlignmentModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public void setupAnim(AnimationData state) {
            super.setupAnim(state);
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);
            float globalTickDelta = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            float bodyYaw = Mth.lerp(globalTickDelta, player.yBodyRotO, player.yBodyRot);
            float headYaw = player.getViewYRot(globalTickDelta);

            float yawDiff = Mth.wrapDegrees(headYaw - bodyYaw);
            float yawDiffRad = (float) Math.toRadians(yawDiff);

            if (bone.getName().equals("body")) {
                bone.setRotY(bone.getRotY() + yawDiffRad);
            } else if (bone.getName().equals("head")) {
                float headPitch = player.getViewXRot(globalTickDelta);

                float pitchRad = (float) Math.toRadians(headPitch);

                bone.setRotX(pitchRad);
                bone.setRotY(0);
                bone.setRotZ(0);
            } else if ((bone.getName().equals("right_leg") || bone.getName().equals("left_leg")) && !player.isPassenger()) {
                bone.setRotY(bone.getRotY() - yawDiffRad);
            }

            return bone;
        }
    }

}
