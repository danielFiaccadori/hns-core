package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Common interface for player pose and stance animation controllers,
 * supporting offset-based playback, sheathe/unsheathe timeline markers,
 * and seamless transition management across first- and third-person perspectives.
 */
public interface IHnSPoseController {

    /**
     * Gets the currently loaded pose animation resource location.
     *
     * @return The resource location of the current pose animation, or null if none is active.
     */
    ResourceLocation getCurrentPoseAnim();

    /**
     * Sets the currently tracked pose animation resource location.
     *
     * @param anim The resource location of the target pose animation.
     */
    void setCurrentPoseAnim(ResourceLocation anim);

    /**
     * Gets the main hand item stack cached during the last animation update.
     *
     * @return The cached main hand ItemStack.
     */
    ItemStack getLastMainHandItem();

    /**
     * Updates the cached main hand item stack.
     *
     * @param stack The current main hand ItemStack.
     */
    void setLastMainHandItem(ItemStack stack);

    /**
     * Replaces the currently playing animation with a fade transition,
     * starting playback from a designated tick offset.
     *
     * @param fadeModifier The fade modifier to apply to the transition.
     * @param newAnimation The resource location of the target animation.
     * @param startAnimFromTicks The tick offset from which the new animation should start.
     * @return True if the animation was successfully scheduled, false otherwise.
     */
    boolean replaceAnimationWithFade(
            AbstractFadeModifier fadeModifier,
            ResourceLocation newAnimation,
            float startAnimFromTicks);
}

