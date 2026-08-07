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
public class ClientPoseHandler {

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

        if (customIdle != null && customIdle.idleAnimation != null && !customIdle.idleAnimation.isEmpty()) {
            animPath = customIdle.idleAnimation;
            targetAnim = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animPath);
        } else {
            boolean isTwoHanded = ItemHelper.getHandedness(mainHand).equals(WeaponHandedness.TWO_HANDED);
            if (isTwoHanded) {
                animPath = "hns_greatsword_idle";
                targetAnim = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animPath);
            }
        }

        // ONE_HANDED + andando/correndo: desativa a pose customizada para que
        // o balanço natural dos braços do vanilla prevaleça.
        // TWO_HANDED mantém o idle ativo (o TwoHandedBobbingModifier injeta o bob).
        boolean isMoving = PlayerHelper.isWalkingOrRunning(player);
        boolean isOneHanded = ItemHelper.getHandedness(mainHand) == WeaponHandedness.ONE_HANDED;
        boolean isUsingItem = player.isUsingItem();

        if ((isUsingItem || (isOneHanded && isMoving)) && !animPath.equals("idle")) {
            animPath = "idle";
            targetAnim = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animPath);
        }

        boolean isCharging = actionLayer != null && actionLayer.isActive();
        boolean isAttackAnimActive = attackLayer != null && attackLayer.isActive();
        boolean isCombatActive = false;

        if (player == Minecraft.getInstance().player) {
            isCombatActive = isAttackAnimActive || ComboManager.getState(player).attackSlowdownTicks > 0 || ComboManager.isChargingPowerAttack(player);
        } else {
            RemoteAttackManager.RemoteTrail info = RemoteAttackManager.getTrail(player.getId());
            if (info != null || isAttackAnimActive) {
                isCombatActive = true;
            }
        }

        int fadeTicks = 5;

        if (isCombatActive) {
            poseLayer.wasAttacking = true;

            if (poseLayer.currentPoseAnim != null) {
                poseLayer.currentPoseAnim = null;
                // We don't restart the animation here. Let the attack layer visually override it.
            }
            return;
        }

        if (poseLayer.wasAttacking) {
            poseLayer.currentPoseAnim = null;
            poseLayer.wasAttacking = false;
            fadeTicks = 5; // Smooth fade into the start of the idle (sheathe)
        }

        boolean isDefaultIdle = animPath.equals("idle");
        poseLayer.combatModifier.enabled = !isDefaultIdle;

        if (targetAnim.equals(poseLayer.currentPoseAnim)) {
            return;
        }

        poseLayer.currentPoseAnim = targetAnim;

//        float attackSpeed = ItemHelper.getAttackSpeed(mainHand, player);
//        float normalizedSpeed = Mth.clamp(attackSpeed / 2.0f, 0.1f, 2.0f);

        poseLayer.speedModifier.setDynamicSpeed(0.8F);

        var fade = AbstractFadeModifier.standardFadeIn(fadeTicks, EasingType.EASE_IN_OUT_QUAD);
        poseLayer.replaceAnimationWithFade(fade, targetAnim);
    }
}
