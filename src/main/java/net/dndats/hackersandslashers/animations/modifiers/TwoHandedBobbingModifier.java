package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

public class TwoHandedBobbingModifier extends AbstractModifier {
    private final AbstractClientPlayer player;

    private static final float FREQUENCY = 1.0f;
    private static final float TORSO_PITCH_AMPLITUDE = 0.012f;
    private static final float TORSO_ROLL_AMPLITUDE  = 0.008f;
    private static final float ARM_PITCH_AMPLITUDE   = 0.025f;
    private static final float ARM_ROLL_AMPLITUDE    = 0.008f;
    private static final float SPEED_CURVE_EXPONENT  = 1.5f;

    public TwoHandedBobbingModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        if (ItemHelper.getHandedness(player.getMainHandItem()) != WeaponHandedness.TWO_HANDED) {
            return bone;
        }

        float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);

        float walkSpeed = player.walkAnimation.speed(partialTicks);
        if (walkSpeed < 0.01f) return bone;

        float walkPos = player.walkAnimation.position(partialTicks);

        float phase = walkPos * FREQUENCY;
        float intensity = (float) Math.pow(Mth.clamp(walkSpeed, 0f, 1f), SPEED_CURVE_EXPONENT);

        String name = bone.getName();

        switch (name) {
            case "torso" -> {
                float pitchOffset = (float) Math.sin(phase) * TORSO_PITCH_AMPLITUDE * intensity;
                float rollOffset = (float) Math.cos(phase * 0.5f) * TORSO_ROLL_AMPLITUDE * intensity;

                bone.setRotX(bone.getRotX() + pitchOffset);
                bone.setRotZ(bone.getRotZ() + rollOffset);
            }

            case "right_arm", "left_arm" -> {
                float pitchOffset = (float) Math.sin(phase) * ARM_PITCH_AMPLITUDE * intensity;
                float rollOffset = (float) Math.cos(phase) * ARM_ROLL_AMPLITUDE * intensity;

                bone.setRotX(bone.getRotX() + pitchOffset);
                bone.setRotZ(bone.getRotZ() + rollOffset);
            }
        }

        return bone;
    }
}
