package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

public class HnSPlayerParkourController extends PlayerAnimationController {

    public final DynamicAttackSpeedModifier speedModifier;
    public final MirrorModifier mirrorModifier;
    public ResourceLocation currentAnim = null;
    
    public float currentSpeed = 1.0f;

    public HnSPlayerParkourController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> {
            return PlayState.CONTINUE;
        });

        this.speedModifier = new DynamicAttackSpeedModifier(1.0F);
        this.mirrorModifier = new MirrorModifier();
        this.mirrorModifier.enabled = false;

        this.addModifierLast(this.speedModifier);
        this.addModifierBefore(this.mirrorModifier);
    }
    
    public void setDynamicSpeed(float targetSpeed, boolean instant) {
        if (instant) {
            this.currentSpeed = targetSpeed;
        } else {
            this.currentSpeed = net.minecraft.util.Mth.lerp(0.15f, this.currentSpeed, targetSpeed);
        }
        this.speedModifier.setDynamicSpeed(this.currentSpeed);
    }

    @Override
    public boolean replaceAnimationWithFade(
            com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier fadeModifier,
            ResourceLocation resourceLocation) {
        this.currentAnim = resourceLocation;
        return super.replaceAnimationWithFade(fadeModifier, resourceLocation);
    }
}
