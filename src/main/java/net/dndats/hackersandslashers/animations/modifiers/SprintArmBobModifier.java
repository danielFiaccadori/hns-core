package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

public class SprintArmBobModifier extends AbstractModifier {
    private final AbstractClientPlayer player;

    private static final float FREQUENCY = 1.0f;
    private static final float PITCH_AMPLITUDE = 0.08f;
    private static final float ROLL_AMPLITUDE = 0.04f;

    public SprintArmBobModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        if (!player.isSprinting()) {
            return bone;
        }

        String name = bone.getName();
        boolean isRightArm = name.equals("right_arm");
        boolean isLeftArm = name.equals("left_arm");

        if (!isRightArm && !isLeftArm) {
            return bone;
        }

        float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float walkPos = player.walkAnimation.position(partialTicks);
        float phase = walkPos * FREQUENCY;

        float pitchOffset = Mth.sin(phase) * PITCH_AMPLITUDE;
        float rollOffset = Mth.cos(phase) * ROLL_AMPLITUDE;

        if (isRightArm) {
            bone.setRotX(bone.getRotX() + pitchOffset);
            bone.setRotZ(bone.getRotZ() + rollOffset);
        } else {
            bone.setRotX(bone.getRotX() + pitchOffset);
            bone.setRotZ(bone.getRotZ() - rollOffset);
        }

        return bone;
    }
}
