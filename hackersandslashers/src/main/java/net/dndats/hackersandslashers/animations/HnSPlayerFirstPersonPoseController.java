package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranimcore.enums.PlayState;
import net.dndats.hackersandslashers.client.utils.ShaderHelper;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * First-person pose controller responsible for driving weapon-specific
 * first-person stance animations, camera offsets, and inertial sway
 * on {@link PlayerAnimator#FIRST_PERSON_POSE_LAYER}.
 * Automatically yields to third-person layers during shader shadow passes
 * to render accurate player shadows.
 */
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

    /**
     * Gets the currently active first-person pose animation.
     *
     * @return The resource location of the pose animation, or null.
     */
    @Override
    public ResourceLocation getCurrentPoseAnim() {
        return this.currentPoseAnim;
    }

    /**
     * Sets the currently active first-person pose animation.
     *
     * @param anim The resource location of the pose animation.
     */
    @Override
    public void setCurrentPoseAnim(ResourceLocation anim) {
        this.currentPoseAnim = anim;
    }

    /**
     * Gets the last tracked main hand ItemStack for first-person pose state.
     *
     * @return The cached main hand ItemStack.
     */
    @Override
    public ItemStack getLastMainHandItem() {
        return this.lastMainHandItem;
    }

    /**
     * Sets the last tracked main hand ItemStack for first-person pose state.
     *
     * @param stack The main hand ItemStack.
     */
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
