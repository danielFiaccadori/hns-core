package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public interface IHnSPoseController {

    ResourceLocation getCurrentPoseAnim();

    void setCurrentPoseAnim(ResourceLocation anim);

    ItemStack getLastMainHandItem();

    void setLastMainHandItem(ItemStack stack);

    boolean replaceAnimationWithFade(
            AbstractFadeModifier fadeModifier,
            ResourceLocation newAnimation,
            float startAnimFromTicks);
}

