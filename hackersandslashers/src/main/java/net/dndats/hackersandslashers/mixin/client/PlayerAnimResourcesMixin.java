package net.dndats.hackersandslashers.mixin.client;

import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.math.Vec3f;
import net.dndats.hackersandslashers.animations.VerticalAimHelper;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;

// Synthesizes a parent "arms" bone at shoulder height so two-handed swings don't drift apart in PAL
@Mixin(value = PlayerAnimResources.class, remap = false)
public abstract class PlayerAnimResourcesMixin {

    @Unique
    private static final Vec3f HNS_SHOULDER_PIVOT = new Vec3f(0.0f, 22.0f, 0.0f);

    @Inject(method = "onResourceManagerReload", at = @At("TAIL"))
    private void hns$registerVirtualArmsHierarchy(ResourceManager resourceManager, CallbackInfo ci) {
        for (Animation animation : PlayerAnimResources.getAnimations().values()) {
            hns$attachArmsParent(animation);
        }
    }

    @Unique
    private static void hns$attachArmsParent(Animation animation) {
        if (animation == null || animation.boneAnimations() == null || animation.boneAnimations().isEmpty()) {
            return;
        }
        boolean hasArms = animation.boneAnimations().containsKey(VerticalAimHelper.HNS_ARMS_BONE);
        boolean hasRightArm = animation.boneAnimations().containsKey("right_arm");
        boolean hasLeftArm = animation.boneAnimations().containsKey("left_arm");
        if (!hasArms && !hasRightArm && !hasLeftArm) {
            return;
        }
        if (!(animation.bones() instanceof HashMap) || !(animation.parents() instanceof HashMap)) {
            return;
        }

        // Shoulder-line midpoint matching PAL's arm pivots ([5, 22, 0] and [-5, 22, 0])
        animation.bones().putIfAbsent(VerticalAimHelper.HNS_ARMS_BONE, HNS_SHOULDER_PIVOT);
        if (hasArms || hasRightArm) {
            animation.parents().putIfAbsent("right_arm", VerticalAimHelper.HNS_ARMS_BONE);
        }
        if (hasArms || hasLeftArm) {
            animation.parents().putIfAbsent("left_arm", VerticalAimHelper.HNS_ARMS_BONE);
        }
    }
}

