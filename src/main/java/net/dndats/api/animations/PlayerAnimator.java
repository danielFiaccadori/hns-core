package net.dndats.api.animations;

import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.api.layered.modifier.AdjustmentModifier;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.core.util.Easing;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayAnimationAtPlayer;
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

import java.util.Objects;
import java.util.Optional;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class PlayerAnimator {

    /**
     * Setups the player animator
     * @param event The event registerer.
     */

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        HackersAndSlashers.LOGGER.info("Registering animation factory");
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_animations"),
                100,
                PlayerAnimator::registerPlayerAnimation);
    }

    private static IAnimation registerPlayerAnimation(AbstractClientPlayer player) {
        ModifierLayer<IAnimation> animationLayer = new ModifierLayer<>();

        AdjustmentModifier adjustmentModifier = new AdjustmentModifier((partName) -> {
            float rotationX = 0;
            float rotationY = 0;
            float rotationZ = 0;

            float pitchRadians = (float) Math.toRadians(player.getXRot() / 2F);

            switch (partName) {
                case "torso" -> {
                    rotationX = (pitchRadians * 0.75F);
                }
                case "body" -> {
                    rotationX = -(pitchRadians * 0.5F);
                }
                case "rightArm", "leftArm" -> {
                    rotationX = pitchRadians;
                }
                default -> {
                    return Optional.empty();
                }
            }

            return Optional.of(new AdjustmentModifier.PartModifier(
                    new Vec3f(rotationX, rotationY, rotationZ),
                    new Vec3f(0, 0, 0),
                    new Vec3f(0, 0, 0)
            ));
        });

        animationLayer.addModifierLast(adjustmentModifier);

        return animationLayer;
    }

    /**
     * This method, when called, plays an animation at the entity passed as parameter.
     * It takes a nullable event, so it can be called at client side.
     * @param world The world/level the animation will be played.
     * @param entity The target entity.
     * @param animationName The animation to be played.
     */

    public static void playAnimation(LevelAccessor world, Entity entity, String animationName, boolean displayHands, boolean displayItems) {
        try {
            if (world.isClientSide()) {
                playClientAnimation(entity, animationName, displayHands, displayItems);
            } else {
                playServerAnimation(world, entity, animationName);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error in PlayerAnimator::playAnimation: {}", e.getMessage(), e);
        }
    }

    // For server side animations with display hands/items
    public static void playAnimation(LevelAccessor world, Entity entity, String animationName) {
        try {
            if (!world.isClientSide()) {
                playServerAnimation(world, entity, animationName);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error in PlayerAnimator::playAnimation: {}", e.getMessage(), e);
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

    private static void cancelServerAnimation(LevelAccessor world, Entity entity) {
        if (!world.isClientSide() && entity instanceof Player) {
            PacketDistributor.sendToPlayersTrackingEntity(entity,
                    new C2S_PacketServerCancelAnimation());
        }
    }

    public static void cancelClientAnimation(Entity entity) {
        if (entity instanceof AbstractClientPlayer) {
            Object associatedData = PlayerAnimationAccess.getPlayerAssociatedData((AbstractClientPlayer) entity)
                    .get(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_animations"));
            if (associatedData instanceof ModifierLayer<?> modifierLayer) {
                @SuppressWarnings("unchecked")
                var animation = (ModifierLayer<IAnimation>) modifierLayer;
                var fade = AbstractFadeModifier.standardFadeIn(6, Ease.INOUTQUAD);
                animation.replaceAnimationWithFade(fade, null, true);
            }
        }
    }

    private static void playClientAnimation(Entity entity, String animationName, boolean displayHands, boolean displayItems) {
        if (entity instanceof AbstractClientPlayer player) {
            ResourceLocation animToPlayLoc = Objects.requireNonNull(ResourceLocation.tryParse(animationName));
            ResourceLocation layerLoc = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_animations");

            Object associatedData = PlayerAnimationAccess.getPlayerAssociatedData(player)
                    .get(layerLoc);

            if (associatedData instanceof ModifierLayer<?> modifierLayer) {
                @SuppressWarnings("unchecked")
                var animation = (ModifierLayer<IAnimation>) modifierLayer;
                if (!animation.isActive()) {
                    animation.replaceAnimationWithFade(
                            AbstractFadeModifier.functionalFadeIn(20, (modelName, type, value) -> value),
                                    Objects.requireNonNull(PlayerAnimationRegistry.getAnimation(animToPlayLoc))
                                    .playAnimation()
                                    .setFirstPersonMode(getFirstPersonAlternatives())
                                    .setFirstPersonConfiguration(new FirstPersonConfiguration()
                                            .setShowRightArm(displayHands)
                                            .setShowLeftArm(displayHands)
                                            .setShowRightItem(displayItems)
                                            .setShowLeftItem(displayItems)
                                    )
                    );
                }
            }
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

    private static void playServerAnimation(LevelAccessor world, Entity entity, String animationName) {
        if (!world.isClientSide() && entity instanceof Player) {
            PacketDistributor.sendToPlayersTrackingEntity(entity,
                    new S2C_PacketPlayAnimationAtPlayer(animationName, entity.getId(), false));
        }
    }

}
