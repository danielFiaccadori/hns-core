package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.keyframe.event.CustomKeyFrameEvents;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.event.EventResult;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayAnimationAtPlayer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class PlayerAnimator {

    public static final ResourceLocation ATTACK_LAYER =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "attack_layer");

    public static final ResourceLocation DEFENSE_LAYER =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "defense_layer");

    public static final ResourceLocation ACTION_LAYER =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "action_layer");

    public static final ResourceLocation POSE_LAYER =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "pose_layer");

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                    ACTION_LAYER, 2000, HnSPlayerActionController::new
            );

            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                    DEFENSE_LAYER, 1750, HnSPlayerDefenseController::new
            );

            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                    ATTACK_LAYER, 1500, HnSPlayerAttackController::new
            );

            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                    POSE_LAYER, 1000, HnSPlayerPoseController::new
            );

            CustomKeyFrameEvents.SOUND_KEYFRAME_EVENT.register((animationTick, controller, soundData, animationData) -> {
                if (controller instanceof PlayerAnimationController pController) {
                    var player = pController.getPlayer();
                    String soundId = soundData.getSound();

                    if (soundId != null && !soundId.isEmpty()) {
                        ResourceLocation soundLoc = ResourceLocation.parse(soundId);

                        player.level().playLocalSound(
                                player.getX(), player.getY(), player.getZ(),
                                SoundEvent.createVariableRangeEvent(soundLoc),
                                SoundSource.PLAYERS,
                                1.0f,
                                1.0f,
                                false
                        );
                    }
                }
                return EventResult.PASS;
            });
        });
    }

    public static void playAnimation(LevelAccessor world, Player player, String animationId, float speed, boolean shouldMirror) {
        try {
            if (world.isClientSide()) {
                playClientAnimation(player, animationId, speed, shouldMirror);
            } else {
                playServerAnimation(player.level(), player, animationId, speed, shouldMirror);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error in PlayerAnimator::playAnimation: {}", e.getMessage(), e);
        }
    }

    // Aux methods to play animations on server/client

    public static void playClientAnimation(Player player, String animationId, float speed, boolean shouldMirror) {
        boolean isDefenseAnim = animationId.contains("parry") || animationId.contains("bash");

        boolean isRoll = animationId.contains("roll");
        boolean isDash = animationId.contains("dash");
        boolean isCharge = animationId.contains("charge");

        boolean isActionAnim = isRoll || isDash || isCharge;

        boolean isAttackAnim = animationId.contains("hnsattack") || animationId.contains("punch");

        if (isActionAnim) {
            cancelLayer(player, ATTACK_LAYER);

            if (!isDash) {
                cancelLayer(player, DEFENSE_LAYER);
            }
        }
        else if (isDefenseAnim) {
            cancelLayer(player, ATTACK_LAYER);
        }
        else if (isAttackAnim) {
            cancelLayer(player, DEFENSE_LAYER);
            cancelLayer(player, ACTION_LAYER);
        }

        ResourceLocation targetLayer;
        if (isActionAnim) {
            targetLayer = ACTION_LAYER;
        } else if (isDefenseAnim) {
            targetLayer = DEFENSE_LAYER;
        } else {
            targetLayer = ATTACK_LAYER;
        }

        var animationLayer = PlayerAnimationAccess.getPlayerAnimationLayer((AbstractClientPlayer) player, targetLayer);

        if (!(animationLayer instanceof PlayerAnimationController controller)) {
            return;
        }

        ResourceLocation animLoc = animationId.contains(":")
                ? ResourceLocation.tryParse(animationId)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animationId);

        if (controller instanceof HnSPlayerAttackController animCtrl) {
            animCtrl.mirrorModifier.enabled = isAttackAnim && shouldMirror;
            float finalSpeed = 1.0f;

            if (isAttackAnim) {
                finalSpeed = speed;
                if (finalSpeed <= 0.05f) finalSpeed = 1.0f;
            }

            animCtrl.speedModifier.setDynamicSpeed(finalSpeed);
        } else if (controller instanceof HnSPlayerActionController actionCtrl) {
            actionCtrl.speedModifier.setDynamicSpeed(1.0f);
            actionCtrl.mirrorModifier.enabled = false;
        }

        if (animLoc != null) {
            controller.setFirstPersonConfiguration(
                    new FirstPersonConfiguration()
                            .setShowArmor(false)
                            .setShowRightArm(animationId.contains("unarmed_punch"))
                            .setShowLeftArm(animationId.contains("unarmed_punch"))
            );

            AbstractFadeModifier fade;
            FirstPersonMode firstPersonMode;

            fade = AbstractFadeModifier.standardFadeIn(2, EasingType.EASE_IN_OUT_QUAD);
            
            if (isActionAnim || isDefenseAnim) {
                if (isCharge) {
                    firstPersonMode = isActionAnim ? FirstPersonMode.THIRD_PERSON_MODEL : getFirstPersonAlternatives();
                } else {
                    firstPersonMode = isActionAnim ? FirstPersonMode.DISABLED : getFirstPersonAlternatives();
                }
            } else {
                firstPersonMode = getFirstPersonAlternatives();
            }

            controller.setFirstPersonMode(firstPersonMode);
            controller.replaceAnimationWithFade(fade, animLoc);
        }
    }

    private static void playServerAnimation(LevelAccessor world, Entity entity, String animationName, float speed, boolean shouldMirror) {
        if (!world.isClientSide() && entity instanceof Player) {
            PacketDistributor.sendToPlayersTrackingEntity(entity,
                    new S2C_PacketPlayAnimationAtPlayer(animationName, entity.getId(), speed, shouldMirror));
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
            HackersAndSlashers.LOGGER.error("Error in PlayerAnimator::cancelAnimation: {}", e.getMessage(), e);
        }
    }

    // Aux methods to cancel animations on server/client

    private static void cancelLayer(Player player, ResourceLocation layerId) {
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer((AbstractClientPlayer) player, layerId);
        if (layer instanceof PlayerAnimationController controller) {

            var fade = AbstractFadeModifier.standardFadeIn(5, EasingType.EASE_IN_OUT_QUAD);
            ResourceLocation idleLoc = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "idle");
            controller.replaceAnimationWithFade(fade, idleLoc);
        }
    }

    public static void cancelClientAnimation(Entity entity, @Nullable ResourceLocation layerId) {
        try {
            if (!(entity instanceof AbstractClientPlayer clientPlayer)) return;

            if (layerId == null) {
                ResourceLocation[] layersToCancel = {ACTION_LAYER, DEFENSE_LAYER, ATTACK_LAYER};

                for (ResourceLocation thisLayerId : layersToCancel) {
                    cancelLayer(clientPlayer, thisLayerId);
                }
            } else {
                cancelLayer(clientPlayer, layerId);
            }

        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error in PlayerAnimator::cancelAnimation: {}", e.getMessage(), e);
        }
    }


    private static void cancelServerAnimation(LevelAccessor world, Entity entity, @Nullable ResourceLocation layerId ) {
        if (!world.isClientSide() && entity instanceof Player) {
            PacketDistributor.sendToPlayersTrackingEntity(entity,
                    new C2S_PacketServerCancelAnimation(layerId));
        }
    }

    // Used to specify if a first person changing mod is installed
    private static FirstPersonMode getFirstPersonAlternatives() {
        if (ModList.get().isLoaded("firstperson")) {
            return FirstPersonMode.DISABLED;
        } else {
            return FirstPersonMode.THIRD_PERSON_MODEL;
        }
    }

}
