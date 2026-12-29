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

    private static final String[] ARMS = {"right_arm", "left_arm", "right_sleeve", "left_sleeve"};
    private static final String[] BODY = {"body", "jacket", "head", "hat", "right_leg", "left_leg", "right_pants", "left_pants"};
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
        for (String name : ARMS) save(parts.get(name));
        if (action) {
            for (String name : BODY) save(parts.get(name));
        }
        return true;
    }

    private static boolean active(AbstractClientPlayer player, ResourceLocation id) {
        var animation = PlayerAnimationAccess.getPlayerAnimationLayer(player, id);
        if (!(animation instanceof HnSPlayerBaseController layer) || !layer.isActive()) return false;
        return layer.fadeOutTicks > 0 || (layer.currentAnim != null && !layer.currentAnim.getPath().equals("idle"));
    }

    private void save(ModelPart part) {
        if (part != null) poses.put(part, part.storePose());
    }

    @Override
    public void onAnimationEnd(AnimationContext context, boolean cancelled) {
        if (poses.isEmpty()) return;
        poses.forEach(ModelPart::loadPose);
        poses.clear();
    }
}
