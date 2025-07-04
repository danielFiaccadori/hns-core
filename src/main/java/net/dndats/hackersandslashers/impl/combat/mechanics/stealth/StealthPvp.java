package net.dndats.hackersandslashers.impl.combat.mechanics.stealth;

import net.dndats.hackersandslashers.client.effects.MarkedTargetsManager;
import net.dndats.hackersandslashers.client.rendering.StealthModeBufferSource;
import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

@OnlyIn(Dist.CLIENT)
public class StealthPvp {

    private static final float SHADOW_FORM_ALPHA = 0.05f;
    private static final float TRANSITION_SPEED = 0.30f;

    private static boolean isRenderingShadowForm = false;

    public static void renderShadowForm(RenderPlayerEvent.Pre event) {
        if (isRenderingShadowForm) return;

        Player player = event.getEntity();

        float currentAlpha = StealthClientManager.getAlpha(player.getUUID());

        if (currentAlpha < 1.0f) {
            event.setCanceled(true);

            var renderer = event.getRenderer();
            var poseStack = event.getPoseStack();
            var multiBufferSource = event.getMultiBufferSource();
            int packedLight = event.getPackedLight();
            float partialTick = event.getPartialTick();

            MultiBufferSource shadowBuffer = new StealthModeBufferSource(multiBufferSource, currentAlpha);

            try {
                isRenderingShadowForm = true;
                renderer.render((AbstractClientPlayer) player, player.getYRot(), partialTick, poseStack, shadowBuffer, packedLight);
            } finally {
                isRenderingShadowForm = false;
            }
        }
    }

    public static void updateShadowFormStatus(ClientTickEvent.Pre event) {
        LocalPlayer observerPlayer = Minecraft.getInstance().player;
        if (observerPlayer == null) {
            return;
        } else {
            observerPlayer.level();
        }

        for (Player player : observerPlayer.level().players()) {
            if (player.getUUID().equals(observerPlayer.getUUID())) {
                continue;
            }

            boolean shouldBeInStealth = isPvpStealth(player, observerPlayer);

            float targetAlpha = shouldBeInStealth ? SHADOW_FORM_ALPHA : 1.0f;

            float currentAlpha = StealthClientManager.getAlpha(player.getUUID());

            float newAlpha = Mth.lerp(TRANSITION_SPEED, currentAlpha, targetAlpha);

            if (Mth.abs(targetAlpha - newAlpha) < 0.005f) {
                newAlpha = targetAlpha;
            }

            if (observerPlayer.isAlive()) {
                StealthClientManager.update(player.getUUID(), newAlpha);
            }

            if (currentAlpha == 0) {
                StealthClientManager.clearId(player.getUUID());
            }
        }
    }

    private static boolean isPvpStealth(Player player, LocalPlayer observerPlayer) {
        return player.isCrouching()
                && (!StealthHelper.isOnFov(observerPlayer, player, 180) || StealthHelper.isOnBush(player))
                && !MarkedTargetsManager.isMarked(player)
                && canUsePvpStealth(observerPlayer, player);
    }

    private static boolean canUsePvpStealth(LocalPlayer localPlayer, Player targetPlayer) {
        if (MarkedTargetsManager.isMarked(targetPlayer)) {
            return true;
        }

        if (targetPlayer.isSpectator() || localPlayer.isSpectator()) {
            return false;
        }
        if (targetPlayer.isCreative() || localPlayer.isCreative()) {
            return false;
        }
        if (targetPlayer.isAlliedTo(localPlayer)) {
            return false;
        }


        return true;
    }

    public static void calculatePvpAlertLevel() {
        LocalPlayer localPlayer = Minecraft.getInstance().player;
        if (localPlayer == null) return;

        for (Player otherPlayer : localPlayer.level().players()) {
            if (otherPlayer == localPlayer) continue;

            if (StealthHelper.isOnFov(otherPlayer, localPlayer, 180) && canUsePvpStealth(localPlayer, otherPlayer)) {
                if(localPlayer.isInvisible() || localPlayer.hasEffect(MobEffects.INVISIBILITY)) {
                    StealthClientManager.setTargetPvpVisibility(50);
                } else {
                    StealthClientManager.setTargetPvpVisibility(90);
                }
                break;
            } else {
                StealthClientManager.setTargetPvpVisibility(0);
            }

        }
    }


}
