package net.dndats.api.animations;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.easing.EasingType;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.RemoteAttackManager;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class DynamicAnimationHandler {

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (mc.level == null) return;

        for (AbstractClientPlayer player : mc.level.players()) {
            updatePlayerPose(player);
        }
    }

    public static void updatePlayerPose(AbstractClientPlayer player) {
        var poseLayer = (HnSPlayerPoseController) PlayerAnimationAccess
                .getPlayerAnimationLayer(player, PlayerAnimator.POSE_LAYER);

        var attackLayer = (HnSPlayerAttackController) PlayerAnimationAccess
                .getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);

        var actionLayer = PlayerAnimationAccess
                .getPlayerAnimationLayer(player, PlayerAnimator.ACTION_LAYER);

        if (poseLayer == null || attackLayer == null) return;

        poseLayer.setFirstPersonConfiguration(
                new FirstPersonConfiguration()
                        .setShowArmor(false)
        );

        ItemStack mainHand = player.getMainHandItem();

        String animPath = "idle";
        ResourceLocation targetAnim = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animPath);

        WeaponStatOverride customIdle = ItemHelper.resolvePresetStats(mainHand);

        boolean isMoving = PlayerHelper.isWalkingOrRunning(player);
        boolean isCrouching = player.isCrouching();
        boolean isUsingItem = player.isUsingItem();
        
        boolean isDefending = false;
        var defenseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.DEFENSE_LAYER);
        if (defenseLayer instanceof HnSPlayerDefenseController defCtrl) {
            isDefending = defCtrl.isActive() && defCtrl.currentAnim != null && !defCtrl.currentAnim.getPath().equals("idle");
        }
        
        boolean isAction = false;
        if (actionLayer instanceof HnSPlayerActionController actCtrl) {
            if (actCtrl.isActive() && actCtrl.currentAnim != null) {
                String path = actCtrl.currentAnim.getPath();
                isAction = !path.equals("idle") && !path.contains("dash") && !path.contains("roll");
            }
        }
        
        // Force disable sprint state visually if performing these actions
        boolean isSprinting = player.isSprinting() && !isDefending && !isAction && !isUsingItem;

        if (isUsingItem) {
            animPath = "idle";
            targetAnim = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animPath);
        } else {
            if (customIdle != null && customIdle.idleAnimation != null && !customIdle.idleAnimation.isEmpty()) {
                ResourceLocation poseId = customIdle.idleAnimation.contains(":") 
                        ? ResourceLocation.parse(customIdle.idleAnimation)
                        : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, customIdle.idleAnimation);
                        
                net.dndats.hackersandslashers.datapacks.models.PoseDefinition poseDef = 
                        net.dndats.hackersandslashers.datapacks.loaders.PoseDefinitionLoader.INSTANCE.getPose(poseId);

                if (poseDef != null) {
                    if (isCrouching) {
                        animPath = poseDef.getSneakingPose();
                    } else if (isSprinting) {
                        animPath = poseDef.getSprintingPose();
                    } else if (isMoving) {
                        animPath = poseDef.getWalkingPose();
                    } else {
                        animPath = poseDef.getIdlePose();
                    }
                    targetAnim = animPath.contains(":") ? ResourceLocation.parse(animPath) : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animPath);
                } else {
                    animPath = customIdle.idleAnimation;
                    targetAnim = animPath.contains(":") ? ResourceLocation.parse(animPath) : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animPath);
                }
            } else {
                boolean isTwoHanded = ItemHelper.getHandedness(mainHand).equals(WeaponHandedness.TWO_HANDED);
                if (isTwoHanded) {
                    animPath = "hns_greatsword_idle";
                    targetAnim = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animPath);
                }
            }
        }

        // Se o jogador estiver agachado e atacar, ou estiver agachado e usar parry/block,
        // voltamos a pose para "idle" para não conflitar com a animação da layer superior.
        if (isCrouching && ((attackLayer != null && attackLayer.isActive()) || isDefending || isUsingItem)) {
            animPath = "idle";
            targetAnim = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animPath);
        }

        // Sempre mantemos a pose layer (Mod Idle) rodando por baixo das animações de ataque.
        // O PlayerAnimator cuida de sobrescrever os ossos automaticamente quando a ATTACK_LAYER está ativa,
        // garantindo um fade perfeito da animação de ataque direto para o Mod Idle (sem passar pelo vanilla).
        int fadeTicks = 5;
        
        boolean isDefaultIdle = animPath.equals("idle");
        poseLayer.combatModifier.enabled = !isDefaultIdle;

        if (animPath.contains("idle") && !isDefaultIdle) {
            float attackSpeed = ItemHelper.getAttackSpeed(mainHand, player);
            poseLayer.speedModifier.setDynamicSpeed(attackSpeed);
        } else {
            poseLayer.speedModifier.setDynamicSpeed(1.0F);
        }

        boolean itemChanged = !ItemStack.isSameItem(poseLayer.lastMainHandItem, mainHand);

        if (!itemChanged && targetAnim.equals(poseLayer.currentPoseAnim)) {
            return;
        }

        poseLayer.lastMainHandItem = mainHand.copy();
        poseLayer.currentPoseAnim = targetAnim;

        var fade = AbstractFadeModifier.standardFadeIn(fadeTicks, EasingType.EASE_IN_OUT_QUAD);
        poseLayer.replaceAnimationWithFade(fade, targetAnim);

        var parkourLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.PARKOUR_LAYER);
        if (parkourLayer instanceof HnSPlayerParkourController parkourCtrl) {
            float targetSpeed = 1.0f;
            if (!player.onGround()) {
                net.minecraft.world.level.Level level = player.level();
                net.minecraft.core.BlockPos pos = player.blockPosition();
                boolean blockBelow = false;
                for (int i = 1; i <= 2; i++) {
                    net.minecraft.core.BlockPos p = pos.below(i);
                    if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                        blockBelow = true;
                        break;
                    }
                }
                if (!blockBelow) {
                    targetSpeed = 0.05f; // Pause/slow down when high up
                }
                parkourCtrl.setDynamicSpeed(targetSpeed, false);
            } else {
                parkourCtrl.setDynamicSpeed(1.0f, true);
            }
        }
    }
}
