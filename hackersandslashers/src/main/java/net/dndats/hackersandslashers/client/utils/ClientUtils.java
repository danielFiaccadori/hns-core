package net.dndats.hackersandslashers.client.utils;

import net.dndats.hackersandslashers.mixin.invoker.AttackInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import com.mojang.blaze3d.vertex.PoseStack;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import net.minecraft.client.Options;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;

@OnlyIn(Dist.CLIENT)
public class ClientUtils {
    
    public static Player getClientPlayer() {
        return Minecraft.getInstance().player;
    }

    public static Options getOptions() {
        return Minecraft.getInstance().options;
    }

    public static boolean hasScreen() {
        return Minecraft.getInstance().screen != null;
    }

    public static void invokeStartAttack() {
        ((AttackInvoker) Minecraft.getInstance()).invokeStartAttack();
    }

    public static float getForwardImpulse() {
        return Minecraft.getInstance().player.input.forwardImpulse;
    }

    public static float getLeftImpulse() {
        return Minecraft.getInstance().player.input.leftImpulse;
    }

    public static Object getPlayerAnimationLayer(Player player, ResourceLocation layer) {
        return PlayerAnimationAccess.getPlayerAnimationLayer((AbstractClientPlayer) player, layer);
    }
    
    public static void renderPlayer(PlayerRenderer renderer, Player player, float yRot, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        renderer.render((AbstractClientPlayer) player, yRot, partialTick, poseStack, bufferSource, packedLight);
    }
}
