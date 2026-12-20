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

/**
 * Gives player animations a shared "arms" group bone so both arms can swing together as one unit.
 * <p>
 * Normally, Blockbench exports player animations without hierarchy metadata, so Player Animation Library (PAL)
 * ignores custom bones like {@code "arms"} and only animates {@code "right_arm"} and {@code "left_arm"}
 * separately. That makes two-handed swings drift apart mid-swing because each arm's
 * rotation is interpolated on its own.
 * <p>
 * Right after PAL finishes loading all animation files, this mixin checks each animation: if it animates a
 * bone named {@code "arms"}, we tell PAL that {@code "arms"} sits at shoulder height ({@code [0, 22, 0]})
 * and acts as the parent of both {@code "right_arm"} and {@code "left_arm"}. That way, you can keep exporting
 * animations from Blockbench normally without manual JSON edits.
 * <p>
 * Example animation JSON snippet supported by this mixin:
 * <pre>{@code
 * "bones": {
 *     "right_arm": {
 *         "rotation": { "0.0": { "vector": [-100, 17, -38] } }
 *     },
 *     "left_arm": {
 *         "rotation": { "0.0": { "vector": [-100, -17, 38] } }
 *     },
 *     "arms": {
 *         "rotation": {
 *             "0.0": { "vector": [0, 0, 0] },
 *             "0.5": { "vector": [190, 0, 0], "easing": "easeOutBack" }
 *         }
 *     }
 * }
 * }</pre>
 */
@Mixin(value = PlayerAnimResources.class, remap = false)
public abstract class PlayerAnimResourcesMixin {

    @Unique
    private static final Vec3f HNS_SHOULDER_PIVOT = new Vec3f(0.0f, 22.0f, 0.0f);

    /**
     * Runs right after PAL reloads all animation JSONs and wires up the virtual {@code "arms"} parent bone
     * for any animation that uses it.
     */
    @Inject(method = "onResourceManagerReload", at = @At("TAIL"))
    private void hns$registerVirtualArmsHierarchy(ResourceManager resourceManager, CallbackInfo ci) {
        for (Animation animation : PlayerAnimResources.getAnimations().values()) {
            hns$attachArmsParent(animation);
        }
    }

    /**
     * Connects {@code "right_arm"} and {@code "left_arm"} under {@code "arms"} using PAL's built-in pivot
     * and parent maps for any animation that animates {@code "arms"} or either arm bone, without overwriting
     * explicit definitions if an animation already provides them.
     */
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

