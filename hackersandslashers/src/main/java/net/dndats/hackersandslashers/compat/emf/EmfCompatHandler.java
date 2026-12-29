package net.dndats.hackersandslashers.compat.emf;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.animations.HnSPlayerBaseController;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import traben.entity_model_features.EMFAnimationApi;

import java.util.IdentityHashMap;
import java.util.Map;

public class EmfCompatHandler extends EMFAnimationApi.EMFAnimationHook {

    private final Map<ModelPart, PartPose> poses = new IdentityHashMap<>();

    public static void register() {
        try {
            EMFAnimationApi.registerAnimationHook(new EmfCompatHandler());
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.warn("Could not register the EMF animation hook", e);
        }
    }

    @Override
    public boolean onAnimationStart(AnimationContext context, boolean cancelled) {
        if (cancelled || context.activeState() == null
                || !(context.activeState().emfEntity() instanceof AbstractClientPlayer player)) return true;

        if (FirstPersonMode.isFirstPersonPass()) {
            return !PlayerAnimator.isRenderingFirstPersonAnimation(player);
        }

        boolean action = active(player, PlayerAnimator.ATTACK_LAYER) || active(player, PlayerAnimator.DEFENSE_LAYER)
                || active(player, PlayerAnimator.ACTION_LAYER) || active(player, PlayerAnimator.DODGE_LAYER)
                || active(player, PlayerAnimator.POSE_ACTION_LAYER);
        if (!action && !active(player, PlayerAnimator.POSE_LAYER)) return true;

        // EMF runs after PAL. Keep the grip and let the pack animate the face and walking cycle.
        var parts = context.animatingModelRoot().getAllVanillaPartsByNameEMF();
        save(parts.get("right_arm"));
        save(parts.get("left_arm"));
        save(parts.get("right_sleeve"));
        save(parts.get("left_sleeve"));
        if (action) {
            save(parts.get("body"));
            save(parts.get("jacket"));
            save(parts.get("head"));
            save(parts.get("hat"));
            save(parts.get("right_leg"));
            save(parts.get("left_leg"));
            save(parts.get("right_pants"));
            save(parts.get("left_pants"));
        }
        return true;
    }

    private static boolean active(AbstractClientPlayer player, ResourceLocation id) {
        return PlayerAnimationAccess.getPlayerAnimationLayer(player, id) instanceof HnSPlayerBaseController layer
                && layer.isActive() && (layer.fadeOutTicks > 0
                || layer.currentAnim != null && !layer.currentAnim.getPath().equals("idle"));
    }

    private void save(ModelPart part) {
        if (part != null) poses.put(part, part.storePose());
    }

    @Override
    public void onAnimationEnd(AnimationContext context, boolean cancelled) {
        poses.forEach(ModelPart::loadPose);
        poses.clear();
    }
}
