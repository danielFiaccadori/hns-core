package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import org.jetbrains.annotations.NotNull;

public class RollAngleWrapModifier extends AbstractModifier {

    private static final float THREE_QUARTER_PI = (float) Math.PI * 1.5f;
    private static final float TWO_PI = (float) (Math.PI * 2);

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        if ("body".equals(bone.getName())) {
            float rotX = bone.getRotX();
            if (Math.abs(rotX) >= THREE_QUARTER_PI) {
                bone.setRotX(rotX - Math.signum(rotX) * TWO_PI);
            }
        }

        return bone;
    }
}
