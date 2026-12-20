package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.animations.HnSPlayerBaseController;
import net.dndats.hackersandslashers.animations.VerticalAimHelper;
import org.jetbrains.annotations.NotNull;

/**
 * Applies vertical camera aim onto individual arm bones when required:
 * <ul>
 *     <li>Single-arm {@code THRUST} mode: applies legacy parent-space quaternion pitch onto {@code "right_arm"} within {@code ±35°}.</li>
 *     <li>Fallback {@code "arms"}-pivot mode: applies parent-space pitch to any arm not driven by the active layer's {@code "arms"} pivot.</li>
 * </ul>
 */
public class CrosshairAimModifier extends AbstractModifier {

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        String name = bone.getName();
        if (!name.equals("right_arm") && !name.equals("left_arm")) {
            return bone;
        }

        if (!(this.getController() instanceof HnSPlayerBaseController baseCtrl) || baseCtrl.isCancelling) {
            return bone;
        }

        float thrustPitch = baseCtrl.getThrustSingleArmPitchRad();
        if (Math.abs(thrustPitch) > 1.0E-5f) {
            if (name.equals("right_arm")) {
                VerticalAimHelper.applyThrustSingleArmPitch(bone, thrustPitch);
            }
            return bone;
        }

        if (baseCtrl.isArmDrivenByArmsPivot(name)) {
            return bone;
        }

        float aimPitch = baseCtrl.getArmsAimPitchRad();
        if (Math.abs(aimPitch) > 1.0E-5f) {
            VerticalAimHelper.applyParentSpacePitch(bone, aimPitch);
        }

        return bone;
    }
}
