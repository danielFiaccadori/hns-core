package net.dndats.api.animations;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.easing.EasingType;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.WeaponHandedness;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Objects;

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
                .getPlayerAnimationLayer(player, PlayerAnimator.POSE_LAYER_ID);

        if (poseLayer == null) return;

        poseLayer.setFirstPersonConfiguration(
                new FirstPersonConfiguration()
                        .setShowArmor(false)
        );

        ItemStack mainHand = player.getMainHandItem();

        boolean isTwoHanded = ItemHelper.getHandedness(mainHand).equals(WeaponHandedness.TWO_HANDED);

        ResourceLocation defaultIdleAnim = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "idle");

        if (isTwoHanded) {
            defaultIdleAnim = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "hns_sword_idle");
        }

        var fade = AbstractFadeModifier.standardFadeIn(5, EasingType.EASE_IN_OUT_QUAD);

        poseLayer.replaceAnimationWithFade(fade, defaultIdleAnim);
    }
}
