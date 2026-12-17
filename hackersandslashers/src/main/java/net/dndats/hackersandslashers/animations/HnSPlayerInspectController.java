package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.RawAnimation;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.dndats.hackersandslashers.animations.modifiers.PlayerBreathingModifier;
import net.dndats.hackersandslashers.client.utils.InventoryRenderFlag;
import net.dndats.hackersandslashers.client.utils.ShaderHelper;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * Isolated PAL controller for the PlayerInspectScreen diorama.
 * Ticks while the screen is open, holds on the last frame, and applies a breathing modifier
 * while staying visually inactive outside the diorama render pass.
 */
public class HnSPlayerInspectController extends HnSPlayerBaseController {

    public HnSPlayerInspectController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> {
            if (controller instanceof HnSPlayerInspectController inspect && inspect.currentAnim != null) {
                return PlayState.CONTINUE;
            }
            return PlayState.STOP;
        });
        this.addModifierLast(new PlayerBreathingModifier(player, true));
        setFirstPersonConfiguration(new FirstPersonConfiguration().setShowArmor(false));
        setFirstPersonMode(FirstPersonMode.NONE);
    }

    @Override
    public boolean isActive() {
        if (!InventoryRenderFlag.isRenderingInspection || ShaderHelper.isShadowPass()) {
            return false;
        }
        return super.isActive();
    }

    public void playInspectionAnimation(Animation animation) {
        if (animation == null) {
            stopInspection();
            return;
        }
        setFirstPersonConfiguration(new FirstPersonConfiguration().setShowArmor(false));
        setFirstPersonMode(FirstPersonMode.NONE);
        forceAnimationReset();
        triggerAnimation(RawAnimation.begin().then(animation, Animation.LoopType.HOLD_ON_LAST_FRAME));
    }

    public void stopInspection() {
        this.currentAnim = null;
        this.triggeredAnimation = null;
        this.currentAnimation = null;
        this.activeBones.clear();
        stopAndResetFirstPerson();
    }
}
