package net.dndats.api.helper;

import net.dndats.api.animations.C2S_PacketServerCancelAnimation;
import net.dndats.api.animations.C2S_PacketServerPlayAnimation;
import net.dndats.api.animations.PlayerAnimator;
import net.dndats.hackersandslashers.datapacks.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverride;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;

@OnlyIn(Dist.CLIENT)
public class AnimationHelper {

    public static void playAnimation(Player player, String animationKey, float speed, boolean shouldMirror) {
        PlayerAnimator.playAnimation(player.level(), player, animationKey, speed, shouldMirror);
        PacketDistributor.sendToServer(new C2S_PacketServerPlayAnimation(animationKey, speed, shouldMirror));
        PlayerHelper.alignPlayerAxis(player);
    }

    public static void cancelAnimation(Player player, @Nullable ResourceLocation layerId) {
        PlayerAnimator.cancelAnimation(player.level(), player, layerId);
        PacketDistributor.sendToServer(new C2S_PacketServerCancelAnimation(layerId));
    }

}