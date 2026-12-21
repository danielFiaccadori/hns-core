package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.keyframe.event.CustomKeyFrameEvents;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.event.EventResult;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.animations.modifiers.ShortestPathFadeModifier;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketPlayAnimationSound;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayAnimationAtPlayer;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.RootMotionHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;


/**
 * Central animation controller and dispatcher for Player Animation Library (PAL) layers,
 * managing attack, defense, dodge, action, and pose animation lifecycles.
 */
@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class PlayerAnimator {

    public static final ResourceLocation ATTACK_LAYER = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "attack_layer");
    public static final ResourceLocation DEFENSE_LAYER = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "defense_layer");
    public static final ResourceLocation ACTION_LAYER = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "action_layer");
    public static final ResourceLocation DODGE_LAYER = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "dodge_layer");
    public static final ResourceLocation POSE_ACTION_LAYER = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "pose_action_layer");
    public static final ResourceLocation POSE_LAYER = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "pose_layer");
    public static final ResourceLocation FIRST_PERSON_POSE_LAYER = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "first_person_pose_layer");
    public static final ResourceLocation INSPECTION_LAYER = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "inspection_layer");

    private static final boolean HAS_FIRSTPERSON_MOD = ModList.get().isLoaded("firstperson");

    /**
     * Registers all PAL animation layer factories and sound keyframe callbacks on client setup.
     */
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(DODGE_LAYER, 2100, HnSPlayerDodgeController::new);
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION_LAYER, 2000, HnSPlayerActionController::new);
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(DEFENSE_LAYER, 1750, HnSPlayerDefenseController::new);
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ATTACK_LAYER, 1500, HnSPlayerAttackController::new);
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(POSE_ACTION_LAYER, 1250, HnSPlayerPoseActionController::new);
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(POSE_LAYER, 1000, HnSPlayerPoseController::new);
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(FIRST_PERSON_POSE_LAYER, 1050, HnSPlayerFirstPersonPoseController::new);
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(INSPECTION_LAYER, 2500, HnSPlayerInspectController::new);

            CustomKeyFrameEvents.SOUND_KEYFRAME_EVENT.register((animationTick, controller, soundData, animationData) -> {
                if (!(controller instanceof PlayerAnimationController pController)) return EventResult.PASS;

                var player = pController.getPlayer();
                String soundId = soundData.getSound();

                if (soundId != null && !soundId.isEmpty()) {
                    boolean isFp = (controller instanceof HnSPlayerFirstPersonPoseController);
                    if (controller instanceof HnSPlayerAttackController attackController && attackController.currentAnim != null && attackController.currentAnim.getPath().endsWith("_fp")) {
                        isFp = true;
                    } else if (controller instanceof HnSPlayerPoseController poseController && poseController.currentPoseAnim != null && poseController.currentPoseAnim.getPath().endsWith("_fp")) {
                        isFp = true;
                    }

                    if (isFp) {
                        LocalPlayer clientPlayer = Minecraft.getInstance().player;
                        if (clientPlayer != null && player.getUUID().equals(clientPlayer.getUUID())) {
                            try {
                                ResourceLocation loc = ResourceLocation.parse(soundId);
                                SoundEvent soundEvent = BuiltInRegistries.SOUND_EVENT.get(loc);
                                if (soundEvent != null) {
                                    clientPlayer.playSound(soundEvent, 1.0f, 1.0f);
                                }
                            } catch (Exception e) {}
                        }
                    } else {
                        PacketDistributor.sendToServer(new C2S_PacketPlayAnimationSound(soundId));
                    }
                }
                return EventResult.PASS;
            });

            /* 
            Removed to avoid duplicity (now handled by AnimationTimelineCache.java :D)
            
            CustomKeyFrameEvents.CUSTOM_INSTRUCTION_KEYFRAME_EVENT.register((animationTick, controller, instructionData, animationData) -> {
                if (!(controller instanceof PlayerAnimationController pController)) return EventResult.PASS;

                String instruction = instructionData.getInstructions();
                if ("attack_window_start".equals(instruction)) {
                    net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager.onAttackWindowStart(pController.getPlayer());
                } else if ("attack_window_end".equals(instruction)) {
                    net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager.onAttackWindowEnd(pController.getPlayer());
                }

                return EventResult.PASS;
            });
            */
        });
    }

    public static void playInspectionAnimation(Player player, @Nullable String animationId) {
        if (!(player instanceof AbstractClientPlayer clientPlayer)) {
            return;
        }
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(clientPlayer, INSPECTION_LAYER);
        if (!(layer instanceof HnSPlayerInspectController controller)) {
            return;
        }
        if (animationId == null || animationId.isBlank()) {
            controller.stopInspection();
            return;
        }
        ResourceLocation animLoc = animationId.contains(":")
                ? ResourceLocation.parse(animationId)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animationId);
        Animation animation = PlayerAnimResources.getAnimation(animLoc);
        if (animation == null) {
            controller.stopInspection();
            return;
        }
        stripVisualRootMotion(animation);
        controller.currentAnim = animLoc;
        controller.playInspectionAnimation(animation);
    }

    public static void stopInspectionAnimation(Player player) {
        if (!(player instanceof AbstractClientPlayer clientPlayer)) {
            return;
        }
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(clientPlayer, INSPECTION_LAYER);
        if (layer instanceof HnSPlayerInspectController controller) {
            controller.stopInspection();
        }
    }

    /**
     * Plays a player animation on the default automatically resolved layer.
     */
    public static void playAnimation(LevelAccessor world, Player player, String animationId, float speed, boolean shouldMirror) {
        playAnimation(world, player, animationId, speed, shouldMirror, null);
    }

    /**
     * Plays a player animation on the specified or automatically resolved layer across client or server.
     */
    public static void playAnimation(LevelAccessor world, Player player, String animationId, float speed, boolean shouldMirror, @Nullable ResourceLocation explicitLayer) {
        playAnimation(world, player, animationId, null, speed, shouldMirror, explicitLayer);
    }

    /**
     * Plays a player animation on the specified or automatically resolved layer across client or server,
     * optionally pairing a dedicated first-person animation variant on {@link #FIRST_PERSON_POSE_LAYER}.
     */
    public static void playAnimation(LevelAccessor world, Player player, String animationId, @Nullable String firstPersonAnimationId, float speed, boolean shouldMirror, @Nullable ResourceLocation explicitLayer) {
        try {
            if (world.isClientSide()) {
                playClientAnimation(player, animationId, firstPersonAnimationId, speed, shouldMirror, explicitLayer);
            } else {
                playServerAnimation(world, player, animationId, speed, shouldMirror);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error playing animation: {}", e.getMessage(), e);
        }
    }

    /**
     * Cancels active animations on the specified layer (or all layers when null) across client or server.
     */
    public static void cancelAnimation(LevelAccessor world, Entity entity, @Nullable ResourceLocation layerId) {
        try {
            if (world.isClientSide()) {
                cancelClientAnimation(entity, layerId);
            } else {
                cancelServerAnimation(world, entity, layerId);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error canceling animation: {}", e.getMessage(), e);
        }
    }

    /**
     * Strips the root_motion bone from a loaded PAL Animation so that physical root motion never causes double visual translation.
     */
    public static void stripVisualRootMotion(@Nullable Animation animation) {
        if (animation == null) {
            return;
        }
        animation.boneAnimations().remove(RootMotionHelper.ROOT_MOTION_BONE);
        animation.bones().remove(RootMotionHelper.ROOT_MOTION_BONE);
        animation.parents().values().removeIf(RootMotionHelper.ROOT_MOTION_BONE::equals);
        animation.parents().remove(RootMotionHelper.ROOT_MOTION_BONE);
    }

    /**
     * Configures and triggers the animation on the appropriate client PAL controller layer.
     */
    private static void playClientAnimation(Player player, String animationId, @Nullable String firstPersonAnimationId, float speed, boolean shouldMirror, @Nullable ResourceLocation explicitLayer) {
        if (!(player instanceof AbstractClientPlayer clientPlayer)) return;

        boolean hasFirstPersonVariant = firstPersonAnimationId != null && !firstPersonAnimationId.isBlank();
        boolean isDefenseAnim;
        boolean isRoll;
        boolean isDodge;
        boolean isPoseActionAnim;
        boolean isAttackAnim;
        boolean isBash;
        boolean isActionAnim;
        ResourceLocation targetLayer;

        if (explicitLayer != null) {
            targetLayer = explicitLayer;
            isDefenseAnim = DEFENSE_LAYER.equals(explicitLayer);
            isDodge = DODGE_LAYER.equals(explicitLayer);
            isPoseActionAnim = POSE_ACTION_LAYER.equals(explicitLayer);
            isAttackAnim = ATTACK_LAYER.equals(explicitLayer);
            isActionAnim = ACTION_LAYER.equals(explicitLayer);
            isBash = false;
        } else {
            isDefenseAnim = animationId.contains("parry");
            isRoll = animationId.contains("roll");
            isDodge = isRoll;

            isPoseActionAnim = animationId.contains("ult_activate") || animationId.contains("ultimate_activate") || animationId.contains("ult_deactivate") || animationId.contains("ultimate_deactivate");
            isAttackAnim = animationId.contains("hnsattack") || animationId.contains("punch");
            isBash = animationId.contains("bash") && !isAttackAnim;
            isActionAnim = animationId.contains("action") || isBash || animationId.contains("charge");
            targetLayer = isDodge ? DODGE_LAYER : (isActionAnim ? ACTION_LAYER : (isDefenseAnim ? DEFENSE_LAYER : (isPoseActionAnim ? POSE_ACTION_LAYER : ATTACK_LAYER)));
        }

        String resolvedAnimationId = animationId;
        boolean routeFirstPersonThroughPoseLayer = hasFirstPersonVariant && (isActionAnim || isPoseActionAnim || isDodge || animationId.contains("charge"));
        if (hasFirstPersonVariant && !routeFirstPersonThroughPoseLayer && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            resolvedAnimationId = firstPersonAnimationId;
        }

        clearScriptedFirstPersonOverrideIfOwnedBy(clientPlayer, targetLayer);

        if (isDodge) {
            cancelLayerSafe(clientPlayer, ATTACK_LAYER);
            cancelLayerSafe(clientPlayer, POSE_LAYER);
        } else if (isActionAnim) {
            cancelLayerSafe(clientPlayer, ATTACK_LAYER);
            cancelLayerSafe(clientPlayer, POSE_ACTION_LAYER);
            if (!animationId.contains("charge") && !routeFirstPersonThroughPoseLayer) {
                cancelLayerSafe(clientPlayer, FIRST_PERSON_POSE_LAYER);
            }
            cancelLayerSafe(clientPlayer, POSE_LAYER);
            cancelLayerSafe(clientPlayer, DODGE_LAYER);
            if (!isBash) cancelLayerSafe(clientPlayer, DEFENSE_LAYER);
            if (isBash) clientPlayer.setSprinting(false);
        } else if (isDefenseAnim) {
            cancelLayerSafe(clientPlayer, ATTACK_LAYER);
            cancelLayerSafe(clientPlayer, POSE_ACTION_LAYER);
            cancelLayerSafe(clientPlayer, FIRST_PERSON_POSE_LAYER);
            clientPlayer.setSprinting(false);
        } else if (isAttackAnim) {
            cancelLayerSafe(clientPlayer, DEFENSE_LAYER);
            cancelLayerSafe(clientPlayer, ACTION_LAYER);
            if (!CombatHelper.isPerformingDodge(clientPlayer)) {
                cancelLayerSafe(clientPlayer, DODGE_LAYER);
            }
            cancelLayerSafe(clientPlayer, POSE_ACTION_LAYER);
        }

        if (routeFirstPersonThroughPoseLayer) {
            ClientCombatState combatState = ComboManager.getState(clientPlayer);
            if (combatState != null) {
                combatState.scriptedFirstPersonOverride = firstPersonAnimationId;
                combatState.scriptedFirstPersonSourceLayer = targetLayer;
            }
        }

        var animationLayer = PlayerAnimationAccess.getPlayerAnimationLayer(clientPlayer, targetLayer);

        if (!(animationLayer instanceof PlayerAnimationController controller)) return;

        if (controller instanceof HnSPlayerAttackController animCtrl) {
            animCtrl.mirrorModifier.enabled = isAttackAnim && shouldMirror;
            float finalSpeed = (isAttackAnim && speed > 0.05f) ? speed : 1.0f;
            animCtrl.speedModifier.setDynamicSpeed(finalSpeed);
        } else if (controller instanceof HnSPlayerActionController actionCtrl) {
            actionCtrl.speedModifier.setDynamicSpeed(1.0f);
            actionCtrl.mirrorModifier.enabled = shouldMirror;
        } else if (controller instanceof HnSPlayerPoseActionController poseActCtrl) {
            poseActCtrl.speedModifier.setDynamicSpeed(1.0f);
        } else if (controller instanceof HnSPlayerDodgeController dodgeCtrl) {
            dodgeCtrl.mirrorModifier.enabled = false;
        }

        ResourceLocation animLoc = resolvedAnimationId.contains(":")
                ? ResourceLocation.parse(resolvedAnimationId)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, resolvedAnimationId);

        stripVisualRootMotion(PlayerAnimResources.getAnimation(animLoc));

        ItemStack secondary = SynergyHelper.getEffectiveSecondaryWeapon(player);
        boolean isBareHandedPunch = isAttackAnim && player.getMainHandItem().isEmpty() && secondary.isEmpty();
        boolean isWeaponLeftArm = ItemHelper.getHandedness(player.getMainHandItem()).equals(WeaponHandedness.TWO_HANDED)
                || ItemHelper.canOffhandAttack(secondary)
                || ItemHelper.isMeleeWeapon(secondary);

        boolean showRight = !player.getMainHandItem().isEmpty();
        boolean showLeft = isWeaponLeftArm;

        if (isBareHandedPunch) {
            showRight = shouldMirror;
            showLeft = !shouldMirror;
        } else if (isAttackAnim && player.getMainHandItem().isEmpty()) {
            showRight = true;
        }

        controller.setFirstPersonConfiguration(new FirstPersonConfiguration()
                .setShowArmor(false).setShowRightArm(showRight).setShowLeftArm(showLeft));

        AbstractFadeModifier fade = createTransitionFade(animationId, isAttackAnim, speed);
        FirstPersonMode firstPersonMode = determineFirstPersonMode(isActionAnim, isDefenseAnim, animationId.contains("charge") || routeFirstPersonThroughPoseLayer, isDodge);

        controller.setFirstPersonMode(firstPersonMode);
        controller.replaceAnimationWithFade(fade, animLoc);
    }

    private static AbstractFadeModifier createTransitionFade(String animationId, boolean isAttackAnim, float speed) {
        if (isAttackAnim) {
            float effectiveSpeed = speed > 0.05f ? speed : 1.0f;
            return ShortestPathFadeModifier.fadeIn(CombatHelper.resolveAttackFadeInTicks(effectiveSpeed), EasingType.EASE_OUT_QUAD);
        }
        int fadeLen = animationId.contains("sheathe") ? 5 : 3;
        return ShortestPathFadeModifier.fadeIn(fadeLen, EasingType.EASE_IN_CUBIC);
    }

    private static void clearScriptedFirstPersonOverrideIfOwnedBy(Player player, @Nullable ResourceLocation layerId) {
        if (layerId == null) {
            return;
        }
        ClientCombatState combatState = ComboManager.getState(player);
        if (combatState != null && layerId.equals(combatState.scriptedFirstPersonSourceLayer)) {
            combatState.scriptedFirstPersonOverride = null;
            combatState.scriptedFirstPersonSourceLayer = null;
        }
    }

    /**
     * Cancels active animations on the client player for the specified layer or all layers when null.
     */
    public static void cancelClientAnimation(Entity entity, @Nullable ResourceLocation layerId) {
        if (!(entity instanceof AbstractClientPlayer clientPlayer)) return;

        if (layerId == null) {
            cancelLayerSafe(clientPlayer, DODGE_LAYER);
            cancelLayerSafe(clientPlayer, ACTION_LAYER);
            cancelLayerSafe(clientPlayer, DEFENSE_LAYER);
            cancelLayerSafe(clientPlayer, POSE_ACTION_LAYER);
            cancelLayerSafe(clientPlayer, FIRST_PERSON_POSE_LAYER);
            cancelLayerSafe(clientPlayer, ATTACK_LAYER);
        } else {
            cancelLayerSafe(clientPlayer, layerId);
        }
    }

    /**
     * Safely resets and fades out a specific animation layer on a client player.
     */
    private static void cancelLayerSafe(AbstractClientPlayer player, ResourceLocation layerId) {
        clearScriptedFirstPersonOverrideIfOwnedBy(player, layerId);
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, layerId);
        if (layer instanceof HnSPlayerBaseController baseController) {
            baseController.prepareForCancel(5);
            if (baseController.shouldStopImmediatelyOnCancel()) {
                baseController.stopAndResetFirstPerson();
                return;
            }
            AbstractFadeModifier fade = ShortestPathFadeModifier.fadeIn(5, EasingType.EASE_IN_OUT_QUAD);
            ResourceLocation idleLoc = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "idle");
            baseController.replaceAnimationWithFade(fade, idleLoc);
        } else if (layer instanceof PlayerAnimationController controller) {
            AbstractFadeModifier fade = ShortestPathFadeModifier.fadeIn(5, EasingType.EASE_IN_OUT_QUAD);
            ResourceLocation idleLoc = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "idle");
            controller.replaceAnimationWithFade(fade, idleLoc);
        }
    }

    /**
     * Broadcasts an animation playback packet from the server to all players tracking the entity.
     */
    private static void playServerAnimation(LevelAccessor world, Entity entity, String animationName, float speed, boolean shouldMirror) {
        if (!world.isClientSide() && entity instanceof Player) {
            PacketDistributor.sendToPlayersTrackingEntity(entity,
                    new S2C_PacketPlayAnimationAtPlayer(animationName, entity.getId(), speed, shouldMirror));
        }
    }

    /**
     * Broadcasts an animation cancellation packet from the server to all players tracking the entity.
     */
    private static void cancelServerAnimation(LevelAccessor world, Entity entity, @Nullable ResourceLocation layerId) {
        if (!world.isClientSide() && entity instanceof Player) {
            PacketDistributor.sendToPlayersTrackingEntity(entity,
                    new C2S_PacketServerCancelAnimation(layerId));
        }
    }

    /**
     * Determines the appropriate PAL FirstPersonMode for the given animation category and mod compatibility state.
     */
    private static FirstPersonMode determineFirstPersonMode(boolean isAction, boolean isDefense, boolean isCharge, boolean isDodge) {
        if (isDodge || isCharge) {
            return FirstPersonMode.NONE;
        }
        if (!isAction && !isDefense) {
            return HAS_FIRSTPERSON_MOD ? FirstPersonMode.DISABLED : FirstPersonMode.THIRD_PERSON_MODEL;
        }
        return isAction ? FirstPersonMode.DISABLED : (HAS_FIRSTPERSON_MOD ? FirstPersonMode.DISABLED : FirstPersonMode.THIRD_PERSON_MODEL);
    }
}