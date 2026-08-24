package net.dndats.api.animations;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.easing.EasingType;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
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
            sanitizeOrphanedLayers(player);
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
            if (customIdle != null && customIdle.stances != null && customIdle.stances.onIdle != null) {
                var stances = customIdle.stances;
                
                ClientCombatState state = ComboManager.getState(player);
                boolean isGrappling = state != null && state.grappledEntity != null;
                
                if (isGrappling && stances.getOnGrappleHold(player) != null) {
                    animPath = stances.getOnGrappleHold(player);
                } else if (isCrouching) {
                    animPath = stances.getOnSneak(player);
                } else if (isSprinting) {
                    animPath = stances.getOnSprint(player);
                } else if (isMoving) {
                    animPath = stances.getOnWalk(player);
                } else {
                    animPath = stances.getOnIdle(player);
                }
                
                targetAnim = animPath.contains(":") ? ResourceLocation.parse(animPath) : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animPath);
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
    }

    // ─── Watchdog: Cleanup Orphaned Layers ─────────────────────────────────────
    //
    // Safety net that runs every tick. Detects layers that are still isActive()
    // but have no real animation (currentAnim == null — set by cancelLayerSafe).
    // During the idle.json fade-out period (~7 ticks), the controller stays active
    // and its modifiers/FirstPersonConfig persist. This method ensures those
    // properties are cleaned up even if the cancel was interrupted by a new input.

    private static void sanitizeOrphanedLayers(AbstractClientPlayer player) {
        // ACTION_LAYER: Should only be active during bash, charge, or ground slam
        var actionLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ACTION_LAYER);
        if (actionLayer instanceof HnSPlayerActionController actCtrl) {
            if (actCtrl.isActive() && actCtrl.currentAnim == null) {
                actCtrl.setFirstPersonConfiguration(new FirstPersonConfiguration().setShowArmor(false));
                actCtrl.setFirstPersonMode(FirstPersonMode.NONE);
            }
        }

        // DEFENSE_LAYER: Should only be active while parrying
        var defenseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.DEFENSE_LAYER);
        if (defenseLayer instanceof HnSPlayerDefenseController defCtrl) {
            if (defCtrl.isActive() && defCtrl.currentAnim == null) {
                defCtrl.setFirstPersonConfiguration(new FirstPersonConfiguration().setShowArmor(false));
                defCtrl.setFirstPersonMode(FirstPersonMode.NONE);
            }
        }

        // ATTACK_LAYER: Should only be active during attack cooldown
        var attackLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);
        if (attackLayer instanceof HnSPlayerAttackController atkCtrl) {
            if (player == Minecraft.getInstance().player) {
                ClientCombatState state = ComboManager.getState(player);
                boolean hasNoActiveAttack = state.currentMoveId == null && state.attackSlowdownTicks <= 0;
                if (atkCtrl.isActive() && hasNoActiveAttack && PlayerHelper.isWalkingOrRunning(player)) {
                    atkCtrl.setFirstPersonConfiguration(new FirstPersonConfiguration().setShowArmor(false));
                    atkCtrl.setFirstPersonMode(FirstPersonMode.NONE);
                }
            }
        }

        // PARKOUR_LAYER: Should only be active during dodge/roll/dash
        var parkourLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.PARKOUR_LAYER);
        if (parkourLayer instanceof HnSPlayerParkourController pkCtrl) {
            if (pkCtrl.isActive() && pkCtrl.currentAnim == null) {
                pkCtrl.setFirstPersonConfiguration(new FirstPersonConfiguration().setShowArmor(false));
                pkCtrl.setFirstPersonMode(FirstPersonMode.NONE);
            }
        }
    }
}
