package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import net.dndats.hackersandslashers.animations.HnSPlayerPoseController;

public class LegFreedomModifier extends AbstractModifier {
    private final AbstractClientPlayer player;

    private static final float WALK_THRESHOLD = 0.01f;
    private static final float BLEND_RANGE = 0.15f;
    private static final float VANILLA_WALK_FREQUENCY = 0.6662f;
    private static final float VANILLA_WALK_AMPLITUDE = 1.4f;

    public LegFreedomModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        String name = bone.getName();
        boolean isRightLeg = name.equals("right_leg");
        boolean isLeftLeg = name.equals("left_leg");
        if (!isRightLeg && !isLeftLeg) {
            return bone;
        }

        var controller = this.getController();
        if (controller == null) return bone;
        if (controller instanceof HnSPlayerPoseController poseCtrl) {
            if (poseCtrl.currentPoseAnim == null) return bone;
            if (poseCtrl.jumpState == HnSPlayerPoseController.JumpCycleState.TAKEOFF
                    || poseCtrl.jumpState == HnSPlayerPoseController.JumpCycleState.VERTEX_HOLD
                    || poseCtrl.jumpState == HnSPlayerPoseController.JumpCycleState.DESCENDING) {
                return bone;
            }
            ResourceLocation idleLoc = ResourceLocation.fromNamespaceAndPath(
                    "hackersandslashers", "idle");
            if (poseCtrl.currentPoseAnim.equals(idleLoc)) return bone;
        }

        float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);

        float walkSpeed = player.walkAnimation.speed(partialTicks);
        if (walkSpeed < WALK_THRESHOLD) return bone;

        float blendFactor = Mth.clamp(
                (walkSpeed - WALK_THRESHOLD) / BLEND_RANGE,
                0f, 1f
        );
        blendFactor = blendFactor * blendFactor;

        float walkPos = player.walkAnimation.position(partialTicks);

        float phase = walkPos * VANILLA_WALK_FREQUENCY;
        float clampedWalkSpeed = Mth.clamp(walkSpeed, 0f, 1f);

        float vanillaRotX;
        if (isRightLeg) {
            vanillaRotX = Mth.cos(phase) * VANILLA_WALK_AMPLITUDE * clampedWalkSpeed;
        } else {
            vanillaRotX = Mth.cos(phase + (float) Math.PI) * VANILLA_WALK_AMPLITUDE * clampedWalkSpeed;
        }

        float vanillaRotY = 0f;
        float vanillaRotZ = 0f;

        bone.setRotX(Mth.lerp(blendFactor, bone.getRotX(), vanillaRotX));
        bone.setRotY(Mth.lerp(blendFactor, bone.getRotY(), vanillaRotY));
        bone.setRotZ(Mth.lerp(blendFactor, bone.getRotZ(), vanillaRotZ));

        return bone;
    }
}
