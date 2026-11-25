package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

public class CombatAlignmentModifier extends AbstractModifier {
    private final AbstractClientPlayer player;
    public boolean enabled;

    public CombatAlignmentModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        bone = super.get3DTransform(bone);
        if (!enabled) return bone;

        String name = bone.getName();
        if (!name.equals("head") && !name.equals("right_leg") && !name.equals("left_leg")) {
            return bone;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || mc.screen != null) return bone;

        float globalTickDelta = mc.getTimer().getGameTimeDeltaPartialTick(true);

        float bodyYaw = Mth.lerp(globalTickDelta, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.lerp(globalTickDelta, player.yHeadRotO, player.yHeadRot);
        float headPitch = Mth.lerp(globalTickDelta, player.xRotO, player.getXRot());

        float yawDiff = Mth.wrapDegrees(headYaw - bodyYaw);
        float vanillaYawRad = (float) Math.toRadians(yawDiff);
        float vanillaPitchRad = (float) Math.toRadians(headPitch);

        var controller = this.getController();
        if (controller == null) return bone;
        var bodyBone = controller.getBone("body");
        float bodyAnimRotY = (bodyBone != null) ? bodyBone.rotY : 0;

        if (name.equals("head")) {
            float targetHeadRot = vanillaYawRad - bodyAnimRotY;
            float maxHeadAngle = (float) Math.toRadians(60);

            bone.setRotY(Mth.clamp(targetHeadRot, -maxHeadAngle, maxHeadAngle));
            bone.setRotX(vanillaPitchRad);
            bone.setRotZ(0);
        }
        else if (!player.isPassenger()) {
            float stiffness = 0.7f;

            float counterRotation = (vanillaYawRad - bodyAnimRotY) * stiffness;

            float maxLegAngle = (float) Math.toRadians(45);
            float clampedLegRot = Mth.clamp(counterRotation, -maxLegAngle, maxLegAngle);
            bone.setRotY(bone.getRotY() + clampedLegRot);
        }

        return bone;
    }
}
