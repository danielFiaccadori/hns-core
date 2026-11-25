package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import org.jetbrains.annotations.NotNull;
import net.minecraft.world.entity.HumanoidArm;

public class ArmSwingModifier extends AbstractModifier {
    private final AbstractClientPlayer player;

    public ArmSwingModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        String name = bone.getName();
        boolean isRightArm = name.equals("right_arm");
        boolean isLeftArm = name.equals("left_arm");

        if (!isRightArm && !isLeftArm) {
            return bone;
        }

        float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float attackTime = player.getAttackAnim(partialTicks);

        if (attackTime > 0.0F) {
            boolean swingingMainHand = player.swingingArm == InteractionHand.MAIN_HAND;
            boolean isMainHandRight = player.getMainArm() == HumanoidArm.RIGHT;
            boolean swingingRightArm = swingingMainHand ? isMainHandRight : !isMainHandRight;

            if ((isRightArm && swingingRightArm) || (isLeftArm && !swingingRightArm)) {
                // Vanilla swing math formula (from HumanoidModel.setupAnim)
                float f1 = 1.0F - attackTime;
                f1 = f1 * f1;
                f1 = f1 * f1;
                f1 = 1.0F - f1;
                float f2 = Mth.sin(f1 * (float) Math.PI);
                
                // Head pitch in radians
                float headPitch = player.getXRot() * ((float)Math.PI / 180F);
                float f3 = Mth.sin(attackTime * (float) Math.PI) * -(headPitch - 0.7F) * 0.75F;

                float xRotOffset = -((f2 * 1.2F) + f3);
                float zRotOffset = Mth.sin(attackTime * (float) Math.PI) * -0.4F;

                bone.setRotX(bone.getRotX() + xRotOffset);
                // Omitting yRot (body rotation compensation) since PlayerAnimator handles relative body rotation
                bone.setRotZ(bone.getRotZ() + zRotOffset);
            }
        }

        return bone;
    }
}
