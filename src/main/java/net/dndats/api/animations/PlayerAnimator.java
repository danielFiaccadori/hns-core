package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.RawAnimation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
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

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        HackersAndSlashers.LOGGER.info("Registering animation factory");
        event.enqueueWork(() -> {
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                    ANIMATION_LAYER_ID,
                    1500,
                    player ->
                            new PlayerAnimationController(player, (controller, state, setter) ->
                                    PlayState.STOP)
            );
        });
    }

    public static void playAnimation(Player player, String animationId) {
        PlayerAnimationController controller =
                (PlayerAnimationController) PlayerAnimationAccess
                        .getPlayerAnimationLayer((AbstractClientPlayer) player, ANIMATION_LAYER_ID);

        if (controller != null) {
            ResourceLocation animLoc;
            if (animationId.contains(":")) {
                animLoc = ResourceLocation.tryParse(animationId);
            } else {
                animLoc = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animationId);
            }

            if (animLoc != null) {
                controller.setFirstPersonMode(getFirstPersonAlternatives());
                controller.triggerAnimation(animLoc);
            } else {
                HackersAndSlashers.LOGGER.error("Invalid animation id: {}", animationId);
            }
        }
    }

    public static void cancelAnimation(LevelAccessor world, Entity entity) {
        try {
          PlayerAnimationController controller =
                (PlayerAnimationController) PlayerAnimationAccess
                        .getPlayerAnimationLayer((AbstractClientPlayer) entity, ANIMATION_LAYER_ID);

        if (controller != null) {
            ResourceLocation animLoc;
            String animationId = "idle";
            animLoc = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animationId);
            var fade = AbstractFadeModifier.standardFadeIn(6, EasingType.EASE_IN_OUT_QUAD);

            controller.setFirstPersonMode(getFirstPersonAlternatives());
            controller.replaceAnimationWithFade(fade, animLoc);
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
