package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import net.dndats.hackersandslashers.animations.modifiers.FirstPersonBoneCameraModifier;
import net.dndats.hackersandslashers.animations.modifiers.ProceduralDashLegModifier;
import net.dndats.hackersandslashers.animations.modifiers.RollAngleWrapModifier;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * Animation controller responsible for rolls, dashes, and dodge maneuvers
 * on {@link PlayerAnimator#DODGE_LAYER}.
 * Automatically yields during the first-person render pass so weapon first-person
 * stance animations on {@link PlayerAnimator#FIRST_PERSON_POSE_LAYER} continue smoothly.
 */
public class HnSPlayerDodgeController extends HnSPlayerBaseController {

    public final MirrorModifier mirrorModifier;

    public HnSPlayerDodgeController(AbstractClientPlayer player) {
        super(player);

        this.mirrorModifier = new MirrorModifier();
        this.mirrorModifier.enabled = false;

        this.addModifierBefore(this.mirrorModifier);
        this.addModifierLast(new RollAngleWrapModifier());
        this.addModifierLast(new ProceduralDashLegModifier(player));
        FirstPersonBoneCameraModifier.attachTo(this, player, () -> this.currentAnim, () -> this.mirrorModifier.enabled);
        this.addModifierLast(new AnimationSoundModifier(() -> this.currentAnim, () -> 1.0f));
    }

    @Override
    public boolean isActive() {
        if (FirstPersonMode.isFirstPersonPass()) {
            return false;
        }
        return super.isActive();
    }

    @Override
    public boolean shouldStopImmediatelyOnCancel() {
        return true;
    }
}
