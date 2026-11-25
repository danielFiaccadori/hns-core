package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.client.player.AbstractClientPlayer;
import org.jetbrains.annotations.NotNull;

public class RidingLegModifier extends AbstractModifier {
    private final AbstractClientPlayer player;

    public RidingLegModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        if (!player.isPassenger())
            return bone;

        String name = bone.getName();
        if (name.equals("right_leg")) {
            bone.setRotX(-1.4137167F);
            bone.setRotY(0.31415927F);
            bone.setRotZ(0.07853982F);
        } else if (name.equals("left_leg")) {
            bone.setRotX(-1.4137167F);
            bone.setRotY(-0.31415927F);
            bone.setRotZ(-0.07853982F);
        }

        return bone;
    }
}
