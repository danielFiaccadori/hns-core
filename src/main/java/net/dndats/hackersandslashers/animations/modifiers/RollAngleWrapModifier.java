package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import org.jetbrains.annotations.NotNull;

/**
 * Normalizes 360-degree Euler rotations on the body bone during roll animations.
 * When a roll reaches its latter half (approaching 360 degrees), wrapping the angle
 * into [-PI, PI] (e.g., 350 deg -> -10 deg) ensures that any transition or blend
 * into idle (0 deg) or an attack interpolates forward (+10 deg) instead of rewinding
 * backwards by 350 degrees.
 */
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
