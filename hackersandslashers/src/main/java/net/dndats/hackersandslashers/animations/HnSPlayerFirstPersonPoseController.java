package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.AnimationSnapshot;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.bones.AdvancedBoneSnapshot;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.dndats.hackersandslashers.client.utils.ShaderHelper;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * First-person pose controller responsible for driving weapon-specific
 * first-person stance animations, camera offsets, and inertial sway.
 * Automatically yields to third-person layers during shader shadow passes
 * to render accurate player shadows.
 */
public class HnSPlayerFirstPersonPoseController extends PlayerAnimationController implements IHnSPoseController {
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

    /**
     * Replaces the currently playing animation with a fade transition,
     * starting playback from a designated tick offset.
     *
     * @param fadeModifier The fade modifier to apply to the transition.
     * @param newAnimation The resource location of the target animation.
     * @param startAnimFromTicks The tick offset from which the new animation should start.
     * @return True if the animation was successfully scheduled, false otherwise.
     */
    @Override
    public boolean replaceAnimationWithFade(
            AbstractFadeModifier fadeModifier,
            ResourceLocation newAnimation,
            float startAnimFromTicks) {
        if (newAnimation == null) {
            stop();
            return false;
        }
        if (this.isActive()) {
            Map<String, AdvancedBoneSnapshot> snapshots = new HashMap<>();
            for (PlayerAnimBone bone : this.activeBones.values()) {
                snapshots.put(bone.getName(), new AdvancedBoneSnapshot(bone));
            }
            fadeModifier.setTransitionAnimation(new AnimationSnapshot(snapshots));
            this.addModifierLast(fadeModifier);
        }
        return this.triggerAnimation(newAnimation, startAnimFromTicks);
    }
}
