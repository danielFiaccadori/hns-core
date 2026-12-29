package net.dndats.hackersandslashers.compat.emf;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.animations.HnSPlayerBaseController;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import traben.entity_model_features.EMFAnimationApi;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;

public class EmfCompatHandler extends EMFAnimationApi.EMFAnimationHook {

    private static final String[] RIGHT_ARM = {"right_arm", "right_sleeve"};
    private static final String[] LEFT_ARM = {"left_arm", "left_sleeve"};
    private static final String[] TORSO = {"body", "jacket"};
    private static final String[] HEAD = {"head", "hat", "headwear"};
    private static final String[] RIGHT_LEG = {"right_leg", "right_pants"};
    private static final String[] LEFT_LEG = {"left_leg", "left_pants"};
    private final Map<ModelPart, SavedPose> poses = new IdentityHashMap<>();
    private final Map<AbstractClientPlayer, PoseBlend> blends = new WeakHashMap<>();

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
            return !usesFirstPersonModel(player, PlayerAnimator.ATTACK_LAYER)
                    && !usesFirstPersonModel(player, PlayerAnimator.DEFENSE_LAYER)
                    && !usesFirstPersonModel(player, PlayerAnimator.FIRST_PERSON_POSE_LAYER)
                    && !usesFirstPersonModel(player, PlayerAnimator.POSE_ACTION_LAYER);
        }
        if (context.activeState().isFirstPersonHand()) return true;

        boolean dodge = active(player, PlayerAnimator.DODGE_LAYER);
        boolean action = dodge || active(player, PlayerAnimator.ATTACK_LAYER)
                || active(player, PlayerAnimator.DEFENSE_LAYER) || active(player, PlayerAnimator.ACTION_LAYER)
                || active(player, PlayerAnimator.POSE_ACTION_LAYER);
        var layer = action ? null : activeLayer(player, PlayerAnimator.POSE_LAYER);
        var pose = layer == null ? null : layer.getCurrentAnimationInstance();
        if (!action && pose == null && !blends.containsKey(player)) return true;

        // HnS can go from a full stance to a walk that only keys the legs.
        // PAL fades between those clips, but EMF runs after that fade. Blend
        // the two live poses for the parts that change hands during the fade.
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        PoseBlend blend = blends.computeIfAbsent(player, ignored -> new PoseBlend());
        blend.advance(player.tickCount + partial, action);
        var parts = context.animatingModelRoot().getAllVanillaPartsByNameEMF();
        // A player model has sibling parts. Restoring the torso without the
        // neck and hip pivots separates them when an EMF jump moves the body.
        // Share the translation weight while keeping each part's rotation.
        float torso = blend.weight(PoseBlend.TORSO, action || pose != null && pose.getBone("torso") != null);
        save(parts, TORSO, torso, torso);
        save(parts, RIGHT_ARM, torso, blend.weight(PoseBlend.RIGHT_ARM, action || pose != null && pose.getBone("right_arm") != null));
        save(parts, LEFT_ARM, torso, blend.weight(PoseBlend.LEFT_ARM, action || pose != null && pose.getBone("left_arm") != null));
        // PAL rotates the whole player on "body" and counter-rotates the head.
        boolean head = action || pose != null && (pose.getBone("body") != null || pose.getBone("head") != null);
        save(parts, HEAD, torso, blend.weight(PoseBlend.HEAD, head));

        boolean grounded = player.onGround() && !player.isPassenger();
        boolean planted = player.walkAnimation.speed(partial) < 0.01F || dodge;
        boolean rightLeg = planted && (action || grounded && pose != null && pose.getBone("right_leg") != null);
        boolean leftLeg = planted && (action || grounded && pose != null && pose.getBone("left_leg") != null);
        save(parts, RIGHT_LEG, torso, blend.weight(PoseBlend.RIGHT_LEG, rightLeg));
        save(parts, LEFT_LEG, torso, blend.weight(PoseBlend.LEFT_LEG, leftLeg));
        if (!action && pose == null && poses.isEmpty()) blends.remove(player);
        return true;
    }

    private static boolean usesFirstPersonModel(AbstractClientPlayer player, ResourceLocation id) {
        return PlayerAnimationAccess.getPlayerAnimationLayer(player, id) instanceof HnSPlayerBaseController layer
                && layer.isActive() && layer.getFirstPersonMode() == FirstPersonMode.THIRD_PERSON_MODEL;
    }

    private static boolean active(AbstractClientPlayer player, ResourceLocation id) {
        return activeLayer(player, id) != null;
    }

    private static HnSPlayerBaseController activeLayer(AbstractClientPlayer player, ResourceLocation id) {
        var animation = PlayerAnimationAccess.getPlayerAnimationLayer(player, id);
        if (!(animation instanceof HnSPlayerBaseController layer) || !layer.isActive()) return null;
        // Cancelling a pose action starts an empty idle clip. Its fade counter
        // isn't ticked by DynamicAnimationManager, so let PoseBlend release it.
        if (layer.fadeOutTicks > 0 && !PlayerAnimator.POSE_ACTION_LAYER.equals(id)) return layer;
        return layer.currentAnim != null && !layer.currentAnim.getPath().equals("idle") ? layer : null;
    }

    private void save(Map<String, ? extends ModelPart> parts, String[] names, float position, float rotation) {
        if (position <= 0 && rotation <= 0) return;
        for (String name : names) {
            ModelPart part = parts.get(name);
            if (part != null) poses.put(part, new SavedPose(part.storePose(), position, rotation));
        }
    }

    @Override
    public void onAnimationEnd(AnimationContext context, boolean cancelled) {
        if (poses.isEmpty()) return;
        if (!cancelled) poses.forEach((part, saved) -> saved.apply(part));
        poses.clear();
    }

    private record SavedPose(PartPose pose, float position, float rotation) {
        void apply(ModelPart part) {
            if (position >= 1 && rotation >= 1) {
                part.loadPose(pose);
                return;
            }
            if (position > 0) {
                part.setPos(Mth.lerp(position, part.x, pose.x), Mth.lerp(position, part.y, pose.y),
                        Mth.lerp(position, part.z, pose.z));
            }
            if (rotation > 0) {
                part.setRotation(angle(part.xRot, pose.xRot), angle(part.yRot, pose.yRot), angle(part.zRot, pose.zRot));
            }
        }

        private float angle(float from, float to) {
            return from + rotation * (float) Math.IEEEremainder(to - from, 2 * Math.PI);
        }
    }
}
