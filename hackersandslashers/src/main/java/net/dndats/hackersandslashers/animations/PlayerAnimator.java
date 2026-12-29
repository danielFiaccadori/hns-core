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
import net.dndats.hackersandslashers.compat.CompatLoader;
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
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;

@OnlyIn(Dist.CLIENT)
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

    public static boolean isRenderingFirstPersonAnimation(AbstractClientPlayer player) {
        return usesFirstPersonModel(player, ATTACK_LAYER) || usesFirstPersonModel(player, DEFENSE_LAYER)
                || usesFirstPersonModel(player, FIRST_PERSON_POSE_LAYER) || usesFirstPersonModel(player, POSE_ACTION_LAYER);
    }

    private static boolean usesFirstPersonModel(AbstractClientPlayer player, ResourceLocation id) {
        return PlayerAnimationAccess.getPlayerAnimationLayer(player, id) instanceof HnSPlayerBaseController layer
                && layer.isActive() && layer.getFirstPersonMode() == FirstPersonMode.THIRD_PERSON_MODEL;
    }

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

    public static void playAnimation(LevelAccessor world, Player player, String animationId, float speed, boolean shouldMirror) {
        playAnimation(world, player, animationId, speed, shouldMirror, null);
    }

    public static void playAnimation(LevelAccessor world, Player player, String animationId, float speed, boolean shouldMirror, @Nullable ResourceLocation explicitLayer) {
        playAnimation(world, player, animationId, null, speed, shouldMirror, explicitLayer);
    }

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

    public static void stripVisualRootMotion(@Nullable Animation animation) {
        if (animation == null) {
            return;
        }
        animation.boneAnimations().remove(RootMotionHelper.ROOT_MOTION_BONE);
        animation.bones().remove(RootMotionHelper.ROOT_MOTION_BONE);
        animation.parents().values().removeIf(RootMotionHelper.ROOT_MOTION_BONE::equals);
        animation.parents().remove(RootMotionHelper.ROOT_MOTION_BONE);
    }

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
        } else if (isAttackAnim && !showLeft && player.getMainArm() == HumanoidArm.LEFT
                && ItemHelper.isMeleeWeapon(player.getMainHandItem()) && controller instanceof HnSPlayerAttackController attack) {
            // PAL mirrors the animation, but the first-person arm mask is in screen space.
            attack.mirrorModifier.enabled = !shouldMirror;
            showRight = false;
            showLeft = true;
        }

        controller.setFirstPersonConfiguration(new FirstPersonConfiguration()
                .setShowArmor(false).setShowRightArm(showRight).setShowLeftArm(showLeft));

        boolean movingTwoHanded = isAttackAnim && CompatLoader.isEmfEnabled()
                && clientPlayer.walkAnimation.speed(1.0F) > 0.01F
                && ItemHelper.getHandedness(player.getMainHandItem()) == WeaponHandedness.TWO_HANDED;
        AbstractFadeModifier fade = createTransitionFade(animationId, isAttackAnim, speed, movingTwoHanded);
        FirstPersonMode firstPersonMode = determineFirstPersonMode(isActionAnim, isDefenseAnim, animationId.contains("charge") || routeFirstPersonThroughPoseLayer, isDodge);

        controller.setFirstPersonMode(firstPersonMode);
        controller.replaceAnimationWithFade(fade, animLoc);
    }

    private static AbstractFadeModifier createTransitionFade(String animationId, boolean isAttackAnim, float speed,
                                                            boolean movingTwoHanded) {
        if (isAttackAnim) {
            float effectiveSpeed = speed > 0.05f ? speed : 1.0f;
            int ticks = CombatHelper.resolveAttackFadeInTicks(effectiveSpeed);
            // PAL advances the fade at attack speed. At 2x a two-tick fade
            // would pull both hands out of the EMF stride in a single tick.
            if (movingTwoHanded && effectiveSpeed > 1.0F) {
                int strideFade = Math.clamp((int) Math.ceil(2 * effectiveSpeed), ticks, 6);
                return ShortestPathFadeModifier.fadeIn(strideFade, EasingType.EASE_IN_OUT_QUAD);
            }
            return ShortestPathFadeModifier.fadeIn(ticks, EasingType.EASE_OUT_QUAD);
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

    private static void cancelLayerSafe(AbstractClientPlayer player, ResourceLocation layerId) {
        clearScriptedFirstPersonOverrideIfOwnedBy(player, layerId);
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, layerId);
        if (layer instanceof HnSPlayerBaseController baseController) {
            // A server cancellation can arrive during the local recovery.
            // Starting a second fade would snapshot the empty idle clip.
            if (baseController.isCancelling && baseController.currentAnim == null
                    && baseController.fadeOutTicks > 0 && baseController.isActive()) return;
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

    private static void playServerAnimation(LevelAccessor world, Entity entity, String animationName, float speed, boolean shouldMirror) {
        if (!world.isClientSide() && entity instanceof Player) {
            PacketDistributor.sendToPlayersTrackingEntity(entity,
                    new S2C_PacketPlayAnimationAtPlayer(animationName, entity.getId(), speed, shouldMirror));
        }
    }

    private static void cancelServerAnimation(LevelAccessor world, Entity entity, @Nullable ResourceLocation layerId) {
        if (!world.isClientSide() && entity instanceof Player) {
            PacketDistributor.sendToPlayersTrackingEntity(entity,
                    new C2S_PacketServerCancelAnimation(layerId));
        }
    }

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
