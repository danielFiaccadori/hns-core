package net.dndats.hackersandslashers;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.easing.EasingType;
import net.minecraft.resources.ResourceLocation;

public class TestPAL {
    public static void test(PlayerAnimationController controller) {
        AbstractFadeModifier fade = AbstractFadeModifier.standardFadeIn(5, EasingType.EASE_IN_OUT_QUAD);
        controller.replaceAnimationWithFade(fade, (ResourceLocation) null);
    }
}
