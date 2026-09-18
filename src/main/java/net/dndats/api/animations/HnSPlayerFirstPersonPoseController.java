package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public class HnSPlayerFirstPersonPoseController extends PlayerAnimationController {
    public ResourceLocation currentPoseAnim = null;
    public ItemStack lastMainHandItem = ItemStack.EMPTY;
    public final DynamicAttackSpeedModifier speedModifier;
    public final FirstPersonCameraModifier cameraModifier;
    public final ArmSwingModifier armSwingModifier;

    public HnSPlayerFirstPersonPoseController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> PlayState.CONTINUE);
        this.speedModifier = new DynamicAttackSpeedModifier(1.0F);
        this.cameraModifier = new FirstPersonCameraModifier();
        this.armSwingModifier = new ArmSwingModifier(player);
        this.addModifierLast(this.speedModifier);
        this.addModifierLast(this.cameraModifier);
        this.addModifierLast(this.armSwingModifier);
        this.addModifierLast(new InventoryPoseOverrideModifier(player));
    }
}
