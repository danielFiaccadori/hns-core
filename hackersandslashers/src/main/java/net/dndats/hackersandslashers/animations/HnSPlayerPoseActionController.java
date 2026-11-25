package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;


public class HnSPlayerPoseActionController extends PlayerAnimationController {

    public final DynamicAttackSpeedModifier speedModifier;
    public ResourceLocation currentAnim = null;
    public boolean isCancelling = false;
    public int fadeOutTicks = 0;

    public HnSPlayerPoseActionController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> {
            if (!controller.isActive()) return PlayState.STOP;
            return PlayState.CONTINUE;
        });
        
        this.speedModifier = new DynamicAttackSpeedModifier(1.0f);
        this.addModifierLast(this.speedModifier);
        this.addModifierLast(new AnimationSoundModifier(() -> this.currentAnim, () -> this.speedModifier.getDynamicSpeed()));
    }

    @Override
    public boolean replaceAnimationWithFade(
            AbstractFadeModifier fadeModifier,
            ResourceLocation resourceLocation) {
        // Only track real animations, not the idle.json cancel placeholder
        if (resourceLocation != null && !resourceLocation.getPath().equals("idle")) {
            this.currentAnim = resourceLocation;
        }
        return super.replaceAnimationWithFade(fadeModifier, resourceLocation);
    }
}
