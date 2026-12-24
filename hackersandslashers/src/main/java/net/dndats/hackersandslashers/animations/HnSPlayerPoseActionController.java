package net.dndats.hackersandslashers.animations;

import net.minecraft.client.player.AbstractClientPlayer;

public class HnSPlayerPoseActionController extends HnSPlayerBaseController {

    public final DynamicAttackSpeedModifier speedModifier;

    public HnSPlayerPoseActionController(AbstractClientPlayer player) {
        super(player);

        this.speedModifier = new DynamicAttackSpeedModifier(1.0f);
        this.addModifierLast(this.speedModifier);
        this.addModifierLast(new AnimationSoundModifier(() -> this.currentAnim, () -> this.speedModifier.getDynamicSpeed()));
    }
}
