package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

public class HnSPlayerPoseController extends PlayerAnimationController {

    public final MirrorModifier mirrorModifier;
    public final CombatAlignmentModifier combatModifier;

    public HnSPlayerPoseController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> PlayState.CONTINUE);

        this.mirrorModifier = new MirrorModifier();
        this.mirrorModifier.enabled = false;
        this.addModifierBefore(this.mirrorModifier);

        this.combatModifier = new CombatAlignmentModifier(player);
        this.addModifierLast(this.combatModifier);
    }

    public static class CombatAlignmentModifier extends AbstractModifier {
        private final AbstractClientPlayer player;
        public boolean enabled;

        public CombatAlignmentModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            if (!enabled) return bone;

            super.get3DTransform(bone);

            String name = bone.getName();

            if (!name.equals("head") && !name.equals("right_leg") && !name.equals("left_leg")) {
                return bone;
            }

            float globalTickDelta = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);

            float bodyYaw = Mth.lerp(globalTickDelta, player.yBodyRotO, player.yBodyRot);
            float headYaw = Mth.lerp(globalTickDelta, player.yHeadRotO, player.yHeadRot);
            float headPitch = Mth.lerp(globalTickDelta, player.xRotO, player.getXRot());

            float yawDiff = Mth.wrapDegrees(headYaw - bodyYaw);
            float vanillaYawRad = (float) Math.toRadians(yawDiff);
            float vanillaPitchRad = (float) Math.toRadians(headPitch);

            float bodyAnimRotY = Objects.requireNonNull(Objects.requireNonNull(this.getController()).getBone("body")).rotY;

            if (name.equals("head")) {
                bone.setRotY(vanillaYawRad - bodyAnimRotY);
                bone.setRotX(vanillaPitchRad);
                bone.setRotZ(0);
            } else if (!player.isPassenger()) {
                bone.setRotY(vanillaYawRad - bodyAnimRotY);
            }

            return bone;
        }
    }

}
