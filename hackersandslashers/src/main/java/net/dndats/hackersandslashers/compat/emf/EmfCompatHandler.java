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

    private static final String[] RIGHT_ARM = {"right_arm", "right_sleeve"};
    private static final String[] LEFT_ARM = {"left_arm", "left_sleeve"};
    private static final String[] TORSO = {"body", "jacket"};
    private static final String[] HEAD = {"head", "hat", "headwear"};
    private static final String[] RIGHT_LEG = {"right_leg", "right_pants"};
    private static final String[] LEFT_LEG = {"left_leg", "left_pants"};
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

        boolean dodge = active(player, PlayerAnimator.DODGE_LAYER);
        boolean action = dodge || active(player, PlayerAnimator.ATTACK_LAYER)
                || active(player, PlayerAnimator.DEFENSE_LAYER) || active(player, PlayerAnimator.ACTION_LAYER)
                || active(player, PlayerAnimator.POSE_ACTION_LAYER);
        var layer = action ? null : activeLayer(player, PlayerAnimator.POSE_LAYER);
        var pose = layer == null ? null : layer.getCurrentAnimationInstance();
        if (!action && pose == null) return true;

        // EMF runs after PAL. Leave unused bones to the resource pack.
        var parts = context.animatingModelRoot().getAllVanillaPartsByNameEMF();
        if (action || pose.getBone("right_arm") != null) {
            for (String name : RIGHT_ARM) save(parts.get(name));
        }
        if (action || pose.getBone("left_arm") != null) {
            for (String name : LEFT_ARM) save(parts.get(name));
        }
        if (action || pose.getBone("torso") != null) {
            for (String name : TORSO) save(parts.get(name));
        }
        // PAL rotates the whole player on "body" and counter-rotates the head.
        if (action || pose.getBone("body") != null || pose.getBone("head") != null) {
            for (String name : HEAD) save(parts.get(name));
        }
        // An attack can key a planted foot for its entire duration. Restoring
        // that key after EMF makes a walking player slide through the swing.
        boolean grounded = player.onGround() && !player.isPassenger();
        boolean walking = grounded && player.walkAnimation.speed() >= 0.01F;
        if (walking && !dodge) return true;
        if (action || (grounded && pose.getBone("right_leg") != null)) {
            for (String name : RIGHT_LEG) save(parts.get(name));
        }
        if (action || (grounded && pose.getBone("left_leg") != null)) {
            for (String name : LEFT_LEG) save(parts.get(name));
        }
        return true;
    }

    private static boolean active(AbstractClientPlayer player, ResourceLocation id) {
        return activeLayer(player, id) != null;
    }

    private static HnSPlayerBaseController activeLayer(AbstractClientPlayer player, ResourceLocation id) {
        var animation = PlayerAnimationAccess.getPlayerAnimationLayer(player, id);
        if (!(animation instanceof HnSPlayerBaseController layer) || !layer.isActive()) return null;
        if (layer.fadeOutTicks > 0) return layer;
        return layer.currentAnim != null && !layer.currentAnim.getPath().equals("idle") ? layer : null;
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
