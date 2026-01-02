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
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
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

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class PlayerAnimator {

    public static final ResourceLocation ANIMATION_LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "main_layer");

    public static final ResourceLocation ACTION_LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "action_layer");

    public static final ResourceLocation POSE_LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "pose_layer");

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                    ACTION_LAYER_ID, 2000, HnSPlayerActionController::new
            );

            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                    ANIMATION_LAYER_ID, 1500, HnSPlayerAnimationController::new
            );

            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                    POSE_LAYER_ID, 1000, HnSPlayerPoseController::new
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

    public static void playAnimation(LevelAccessor world, Player player, String animationId, float speed) {
        try {
            if (world.isClientSide()) {
                playClientAnimation(player, animationId, speed);
            } else {
                playServerAnimation(player.level(), player, animationId);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error in PlayerAnimator::playAnimation: {}", e.getMessage(), e);
        }
    }

    // Aux methods to play animations on server/client

    public static void playClientAnimation(Player player, String animationId, float speed) {

        if (animationId.contains("parry")) {
            var mainLayer = PlayerAnimationAccess.getPlayerAnimationLayer((AbstractClientPlayer) player, ANIMATION_LAYER_ID);
            if (mainLayer instanceof PlayerAnimationController mainController) {
                var fade = AbstractFadeModifier.standardFadeIn(2, EasingType.LINEAR);
                ResourceLocation idleLoc = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "idle");
                mainController.replaceAnimationWithFade(fade, idleLoc);
            }
        }

        else if (animationId.contains("hnsattack") || animationId.contains("punch")) {
            var actionLayer = PlayerAnimationAccess.getPlayerAnimationLayer((AbstractClientPlayer) player, ACTION_LAYER_ID);

            if (actionLayer instanceof PlayerAnimationController actionController) {
                var fade = AbstractFadeModifier.standardFadeIn(2, EasingType.LINEAR);
                ResourceLocation idleLoc = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "idle");
                actionController.replaceAnimationWithFade(fade, idleLoc);
            }
        }

        boolean isActionAnim = animationId.contains("roll") || animationId.contains("dash") || animationId.contains("bash") || animationId.contains("parry");
        ResourceLocation targetLayer = isActionAnim ? ACTION_LAYER_ID : ANIMATION_LAYER_ID;

        var animationLayer = PlayerAnimationAccess.getPlayerAnimationLayer((AbstractClientPlayer) player, targetLayer);

        if (!(animationLayer instanceof PlayerAnimationController controller)) {
            return;
        }

        ResourceLocation animLoc = animationId.contains(":")
                ? ResourceLocation.tryParse(animationId)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animationId);

        boolean isAttackAnimation = animLoc != null && animLoc.getPath().startsWith("hnsattack");
        boolean wasLeftHanded = PlayerHelper.wasLastAttackLeftHanded(player);

        if (controller instanceof HnSPlayerAnimationController animCtrl) {
            animCtrl.mirrorModifier.enabled = isAttackAnimation && wasLeftHanded;

            float finalSpeed = (speed > 0) ? speed :
                    (animationId.contains("hnsattack") && !animationId.contains("punch")
                            ? PlayerHelper.calculateAnimSpeed(player) : 1.0f);

            animCtrl.speedModifier.setDynamicSpeed(finalSpeed);

        } else if (controller instanceof HnSPlayerActionController actionCtrl) {
            actionCtrl.mirrorModifier.enabled = isAttackAnimation && wasLeftHanded;

            float finalSpeed = (speed > 0) ? speed : 1.0f;
            actionCtrl.speedModifier.setDynamicSpeed(finalSpeed);
        }

        if (animLoc != null) {
            controller.setFirstPersonConfiguration(
                    new FirstPersonConfiguration()
                            .setShowArmor(false)
                            .setShowRightArm(animationId.contains("hnsattack_unarmed_punch"))
                            .setShowLeftArm(animationId.contains("hnsattack_unarmed_punch"))
            );

            AbstractFadeModifier fade;
            FirstPersonMode firstPersonMode;

            if (isActionAnim) {
                fade = AbstractFadeModifier.standardFadeIn(1, EasingType.LINEAR);
                firstPersonMode = animationId.contains("roll") ? FirstPersonMode.DISABLED : getFirstPersonAlternatives();
            } else {
                fade = AbstractFadeModifier.standardFadeIn(2, EasingType.EASE_IN_OUT_QUAD);
                firstPersonMode = getFirstPersonAlternatives();
            }

            controller.setFirstPersonMode(firstPersonMode);
            controller.replaceAnimationWithFade(fade, animLoc);
        }
    }

    private static float calculateSpeed(Player player, String animationId, float speed) {
        if (speed > 0) return speed;
        if (animationId.contains("hnsattack") && !animationId.contains("punch")) {
            return PlayerHelper.calculateAnimSpeed(player);
        }
        return 1.0f;
    }


    private static void playServerAnimation(LevelAccessor world, Entity entity, String animationName) {
        if (!world.isClientSide() && entity instanceof Player player) {
            PacketDistributor.sendToPlayersTrackingEntity(entity,
                    new S2C_PacketPlayAnimationAtPlayer(animationName, entity.getId(), PlayerHelper.calculateAnimSpeed(player)));
        }
    }

    public static void cancelAnimation(LevelAccessor world, Entity entity) {
        try {
            if (world.isClientSide()) {
                cancelClientAnimation(entity);
            } else {
                cancelServerAnimation(world, entity);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error in PlayerAnimator::cancelAnimation: {}", e.getMessage(), e);
        }
    }

    // Aux methods to cancel animations on server/client

    public static void cancelClientAnimation(Entity entity) {
        try {
            if (!(entity instanceof AbstractClientPlayer clientPlayer)) return;

            ResourceLocation[] layersToCancel = { ANIMATION_LAYER_ID, ACTION_LAYER_ID };

            for (ResourceLocation layerId : layersToCancel) {
                var animationLayer = PlayerAnimationAccess.getPlayerAnimationLayer(clientPlayer, layerId);

                if (animationLayer instanceof PlayerAnimationController controller) {

                    ResourceLocation animLoc = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "idle");

                    var fade = AbstractFadeModifier.standardFadeIn(2, EasingType.EASE_IN_OUT_QUAD);

                    controller.setFirstPersonMode(getFirstPersonAlternatives());

                    controller.replaceAnimationWithFade(fade, animLoc);
                }
            }

        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error in PlayerAnimator::cancelAnimation: {}", e.getMessage(), e);
        }
    }


    private static void cancelServerAnimation(LevelAccessor world, Entity entity) {
        if (!world.isClientSide() && entity instanceof Player) {
            PacketDistributor.sendToPlayersTrackingEntity(entity,
                    new C2S_PacketServerCancelAnimation());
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
