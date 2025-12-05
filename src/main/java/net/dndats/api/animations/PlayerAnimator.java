package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.SpeedModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.easing.EasingType;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayAnimationAtPlayer;
import net.dndats.hackersandslashers.datapacks.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
        HackersAndSlashers.LOGGER.info("Registering attack factory");
        event.enqueueWork(() -> PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                ANIMATION_LAYER_ID,
                1500,
                HnSPlayerAnimationController::new
        ));
    }

    public static void playAnimation(LevelAccessor world, Player player, String animationId) {
        try {
            if (world.isClientSide()) {
                playClientAnimation(player, animationId);
            } else {
                playServerAnimation(player.level(), player, animationId);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error in PlayerAnimator::playAnimation: {}", e.getMessage(), e);
        }
    }

    // Aux methods to play animations on server/client

    public static void playClientAnimation(Player player, String animationId) {
        HnSPlayerAnimationController controller =
                (HnSPlayerAnimationController) PlayerAnimationAccess
                        .getPlayerAnimationLayer((AbstractClientPlayer) player, ANIMATION_LAYER_ID);

        if (controller == null) return;

        ResourceLocation animLoc = animationId.contains(":")
                ? ResourceLocation.tryParse(animationId)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animationId);

        boolean isAttackAnimation = animLoc != null && animLoc.getPath().startsWith("hnsattack");

        controller.mirrorModifier.enabled =
                isAttackAnimation && PlayerHelper.wasLastAttackLeftHanded(player);

        if (animLoc != null) {
            controller.setFirstPersonConfiguration(
                    new FirstPersonConfiguration()
                            .setShowRightArm(animationId.contains("hnsattack_unarmed_punch"))
                            .setShowLeftArm(animationId.contains("hnsattack_unarmed_punch"))
            );

            var fade = AbstractFadeModifier.standardFadeIn(0, EasingType.EASE_IN_OUT_QUAD);

            float finalAnimSpeed;

            if (animationId.contains("hnsattack") && !animationId.contains("punch")) {
                ItemStack weapon = PlayerHelper.getLastAttackItem(player);
                ResourceLocation weaponId = BuiltInRegistries.ITEM.getKey(weapon.getItem());
                WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(weaponId);

                float haste = 1;

                if (override != null && override.comboData != null && !override.comboData.combos.isEmpty()) {
                    WeaponComboStep step = PlayerHelper.lastComboStep(player);
                    haste = step.haste;
                }

                float attackSpeed = ItemHelper.getAttackSpeed(weapon, player);
                float normalizedSpeed = attackSpeed / 2.0f;
                float hasteFactor = (float)Math.sqrt(haste);

                finalAnimSpeed = normalizedSpeed * hasteFactor;
                finalAnimSpeed = Mth.clamp(finalAnimSpeed, 0.75f, 2.5f);
            } else {
                finalAnimSpeed = 1;
            }

            controller.speedModifier.setDynamicSpeed(finalAnimSpeed);
            controller.setFirstPersonMode(getFirstPersonAlternatives());
            controller.replaceAnimationWithFade(fade, animLoc);
        }
    }


    private static void playServerAnimation(LevelAccessor world, Entity entity, String animationName) {
        if (!world.isClientSide() && entity instanceof Player) {
            PacketDistributor.sendToPlayersTrackingEntity(entity,
                    new S2C_PacketPlayAnimationAtPlayer(animationName, entity.getId()));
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
          PlayerAnimationController controller =
                (PlayerAnimationController) PlayerAnimationAccess
                        .getPlayerAnimationLayer((AbstractClientPlayer) entity, ANIMATION_LAYER_ID);

        if (controller != null) {
            ResourceLocation animLoc;
            String animationId = "idle";
            animLoc = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animationId);
            var fade = AbstractFadeModifier.standardFadeIn(10, EasingType.EASE_IN_OUT_QUAD);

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
