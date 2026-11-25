package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;

import net.dndats.hackersandslashers.animations.modifiers.FirstPersonBoneCameraModifier;
import net.dndats.hackersandslashers.animations.modifiers.RollAngleWrapModifier;
import net.dndats.hackersandslashers.animations.modifiers.ProceduralDashLegModifier;

public class HnSPlayerParkourController extends PlayerAnimationController {

    public final MirrorModifier mirrorModifier;
    public ResourceLocation currentAnim = null;
    public boolean isCancelling = false;
    public int fadeOutTicks = 0;

    public HnSPlayerParkourController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> {
            if (!controller.isActive()) return PlayState.STOP;
            return PlayState.CONTINUE;
        });

        this.mirrorModifier = new MirrorModifier();
        this.mirrorModifier.enabled = false;

        this.addModifierBefore(this.mirrorModifier);
        this.addModifierLast(new RollAngleWrapModifier());
        this.addModifierLast(new ProceduralDashLegModifier(player));
        FirstPersonBoneCameraModifier.attachTo(this, player, () -> this.currentAnim, () -> this.mirrorModifier.enabled);
        this.addModifierLast(new AnimationSoundModifier(() -> this.currentAnim, () -> 1.0f));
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

