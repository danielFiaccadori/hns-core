package net.dndats.api.animations;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.easing.EasingType;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.WeaponHandedness;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverride;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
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

        updatePlayerPose(mc.player);
    }

    public static void updatePlayerPose(AbstractClientPlayer player) {
        var poseLayer = (HnSPlayerPoseController) PlayerAnimationAccess
                .getPlayerAnimationLayer(player, PlayerAnimator.POSE_LAYER);

        var attackLayer = (HnSPlayerAttackController) PlayerAnimationAccess
                .getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);

        if (poseLayer == null || attackLayer == null) return;
        if (attackLayer.isActive()) return;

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

        boolean isDefaultIdle = animPath.equals("idle");
        poseLayer.combatModifier.enabled = !isDefaultIdle;

        var fade = AbstractFadeModifier.standardFadeIn(5, EasingType.EASE_IN_OUT_QUAD);
        poseLayer.replaceAnimationWithFade(fade, targetAnim);
    }
}
