package net.dndats.hackersandslashers.client.utils;

import net.dndats.hackersandslashers.mixin.invoker.AttackInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ClientUtils {
    
    public static Player getClientPlayer() {
        return Minecraft.getInstance().player;
    }

    public static net.minecraft.client.Options getOptions() {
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

    public static Object getPlayerAnimationLayer(Player player, net.minecraft.resources.ResourceLocation layer) {
        return com.zigythebird.playeranim.api.PlayerAnimationAccess.getPlayerAnimationLayer((net.minecraft.client.player.AbstractClientPlayer) player, layer);
    }
    
    public static void renderPlayer(net.minecraft.client.renderer.entity.player.PlayerRenderer renderer, Player player, float yRot, float partialTick, com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource bufferSource, int packedLight) {
        renderer.render((net.minecraft.client.player.AbstractClientPlayer) player, yRot, partialTick, poseStack, bufferSource, packedLight);
    }
}
