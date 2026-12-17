package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

public class PlayerBreathingModifier extends AbstractModifier {
    private final AbstractClientPlayer player;
    private final boolean ignoreWalkSpeed;

    private static final float BREATH_FREQ = 0.067f;
    private static final float BREATH_AMPLITUDE = 0.02f;

    public PlayerBreathingModifier(AbstractClientPlayer player) {
        this(player, false);
    }

    public PlayerBreathingModifier(AbstractClientPlayer player, boolean ignoreWalkSpeed) {
        this.player = player;
        this.ignoreWalkSpeed = ignoreWalkSpeed;
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        String name = bone.getName();
        if (!name.equals("torso") && !name.equals("right_arm") && !name.equals("left_arm")) {
            return bone;
        }

        float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        if (!this.ignoreWalkSpeed && player.walkAnimation.speed(partialTicks) > 0.05f) {
            return bone;
        }

        float ageInTicks = player.tickCount + partialTicks;

        if (name.equals("torso")) {
            float pitchOffset = Mth.sin(ageInTicks * BREATH_FREQ) * BREATH_AMPLITUDE;
            bone.setRotX(bone.getRotX() + pitchOffset);
        } else {
            WeaponHandedness handedness = ItemHelper.getHandedness(player.getMainHandItem());
            boolean isTwoHanded = handedness == WeaponHandedness.TWO_HANDED;
            
            float multiplier = isTwoHanded ? 0.35f : 1.0f;
            
            float armZRot = (Mth.cos(ageInTicks * 0.09f) * 0.05f + 0.05f) * multiplier;
            float armXRot = Mth.sin(ageInTicks * 0.067f) * 0.05f * multiplier;

            if (name.equals("right_arm")) {
                bone.setRotZ(bone.getRotZ() + armZRot);
                bone.setRotX(bone.getRotX() + armXRot);
            } else if (name.equals("left_arm")) {
                bone.setRotZ(bone.getRotZ() - armZRot);
                bone.setRotX(bone.getRotX() - armXRot);
            }
        }

        return bone;
    }
}
