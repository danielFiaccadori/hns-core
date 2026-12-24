package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranimcore.enums.PlayState;
import net.dndats.hackersandslashers.client.utils.ShaderHelper;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public class HnSPlayerFirstPersonPoseController extends HnSPlayerBaseController implements IHnSPoseController {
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

    @Override
    public boolean isActive() {
        if (ShaderHelper.isShadowPass()) {
            return false;
        }
        return super.isActive();
    }

    @Override
    public ResourceLocation getCurrentPoseAnim() {
        return this.currentPoseAnim;
    }

    @Override
    public void setCurrentPoseAnim(ResourceLocation anim) {
        this.currentPoseAnim = anim;
    }

    @Override
    public ItemStack getLastMainHandItem() {
        return this.lastMainHandItem;
    }

    @Override
    public void setLastMainHandItem(ItemStack stack) {
        this.lastMainHandItem = stack;
    }

    @Override
    public void prepareForCancel(int defaultFadeOutTicks) {
        super.prepareForCancel(defaultFadeOutTicks);
        this.currentPoseAnim = null;
    }

    @Override
    public boolean shouldStopImmediatelyOnCancel() {
        return true;
    }
}
