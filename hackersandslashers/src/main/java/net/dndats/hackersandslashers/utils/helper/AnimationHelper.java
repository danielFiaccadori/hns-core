package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.animations.C2S_PacketServerCancelAnimation;
import net.dndats.hackersandslashers.animations.C2S_PacketServerPlayAnimation;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;

@OnlyIn(Dist.CLIENT)
public class AnimationHelper {

    public static void playAnimation(Player player, String animationKey, float speed, boolean shouldMirror) {
        playAnimation(player, animationKey, speed, shouldMirror, null);
    }

    public static void playAnimation(Player player, String animationKey, float speed, boolean shouldMirror, @Nullable ResourceLocation explicitLayer) {
        playAnimation(player, animationKey, animationKey, speed, shouldMirror, explicitLayer);
    }

    public static void playAnimation(Player player, String clientAnimationKey, String serverAnimationKey, float speed, boolean shouldMirror) {
        playAnimation(player, clientAnimationKey, serverAnimationKey, speed, shouldMirror, null);
    }

    public static void playAnimation(Player player, String clientAnimationKey, String serverAnimationKey, float speed, boolean shouldMirror, @Nullable ResourceLocation explicitLayer) {
        playAnimation(player, clientAnimationKey, null, serverAnimationKey, speed, shouldMirror, explicitLayer);
    }

    public static void playAnimation(Player player, String clientAnimationKey, @Nullable String firstPersonAnimationKey, String serverAnimationKey, float speed, boolean shouldMirror, @Nullable ResourceLocation explicitLayer) {
        PlayerAnimator.playAnimation(player.level(), player, clientAnimationKey, firstPersonAnimationKey, speed, shouldMirror, explicitLayer);
        if (serverAnimationKey != null) {
            PacketDistributor.sendToServer(new C2S_PacketServerPlayAnimation(serverAnimationKey, speed, shouldMirror));
        }
        PlayerHelper.alignPlayerAxis(player);
    }

    public static void cancelAnimation(Player player, @Nullable ResourceLocation layerId) {
        PlayerAnimator.cancelAnimation(player.level(), player, layerId);
        PacketDistributor.sendToServer(new C2S_PacketServerCancelAnimation(layerId));
    }

}