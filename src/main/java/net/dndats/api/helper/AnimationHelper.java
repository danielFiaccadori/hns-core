package net.dndats.api.helper;

import net.dndats.api.animations.C2S_PacketServerCancelAnimation;
import net.dndats.api.animations.C2S_PacketServerPlayAnimation;
import net.dndats.api.animations.PlayerAnimator;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

@OnlyIn(Dist.CLIENT)
public class AnimationHelper {

    public static void playAnimation(Player player, String animationKey) {
        PlayerAnimator.playAnimation(player.level(), player, animationKey);
        PacketDistributor.sendToServer(new C2S_PacketServerPlayAnimation(animationKey));
        PlayerHelper.alignPlayerAxis(player);
    }

    public static void cancelAnimation(Player player) {
        PlayerAnimator.cancelAnimation(player.level(), player);
        PacketDistributor.sendToServer(new C2S_PacketServerCancelAnimation());
    }

}