package net.dndats.hackersandslashers.impl.combat.mechanics.stealth;

import net.dndats.hackersandslashers.client.effects.MarkedTargetsManager;
import net.dndats.hackersandslashers.client.rendering.StealthModeBufferSource;
import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.effect.MobEffects;
import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.common.setup.ModTags;

@OnlyIn(Dist.CLIENT)
public class StealthPvp {

    private static HashMap<UUID, Set<UUID>> shadowFormTimeout = new HashMap<>();

    private static final float SHADOW_FORM_ALPHA = 0.05f;
    private static final float TRANSITION_SPEED = 0.30f;

    private static boolean isRenderingShadowForm = false;

    // Manages shadow form

    public static void renderShadowForm(RenderPlayerEvent.Pre event) {
        if (isRenderingShadowForm) return;

        Player player = event.getEntity();
        boolean isLocalPlayer = player == ClientUtils.getClientPlayer();

        if (isLocalPlayer) {
            boolean hasAbsolute = player.getActiveEffects().stream().anyMatch(e -> e.getEffect().is(ModTags.Effects.ABSOLUTE_STEALTH));
            if (!hasAbsolute) {
                // Vanilla invisibility local player shouldn't use the full-body shadow form replacement
                return;
            }
        }

        float currentAlpha = StealthClientManager.getShadowFormIntensity(player.getUUID());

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
                ClientUtils.renderPlayer(renderer, player, player.getYRot(), partialTick, poseStack, shadowBuffer, packedLight);
            } finally {
                isRenderingShadowForm = false;
            }
        }
    }

    public static void updateShadowFormStatus(ClientTickEvent.Pre event) {
        Player observerPlayer = ClientUtils.getClientPlayer();
        if (observerPlayer == null) {
            return;
        } else {
            observerPlayer.level();
        }

        for (Player player : observerPlayer.level().players()) {
            boolean isLocalPlayer = player.getUUID().equals(observerPlayer.getUUID());
            boolean shouldBeInStealth;

            if (isLocalPlayer) {
                shouldBeInStealth = player.getActiveEffects().stream().anyMatch(e -> e.getEffect().is(ModTags.Effects.ABSOLUTE_STEALTH)) || player.hasEffect(MobEffects.INVISIBILITY);
            } else {
                shouldBeInStealth = isPvpStealth(player, observerPlayer);
            }

            float targetAlpha;
            if (shouldBeInStealth) {
                targetAlpha = isLocalPlayer ? 0.3f : SHADOW_FORM_ALPHA;
            } else {
                targetAlpha = 1.0f;
            }

            float currentAlpha = StealthClientManager.getShadowFormIntensity(player.getUUID());

            float newAlpha = Mth.lerp(TRANSITION_SPEED, currentAlpha, targetAlpha);

            if (Mth.abs(targetAlpha - newAlpha) < 0.005f) {
                newAlpha = targetAlpha;
            }

            if (observerPlayer.isAlive()) {
                StealthClientManager.updateShadowFormIntensity(player.getUUID(), newAlpha);
            }

            if (currentAlpha == 0) {
                StealthClientManager.clearId(player.getUUID());
            }
        }
    }

    // Both helpers

    private static boolean isPvpStealth(Player player, Player observerPlayer) {
        return player.isCrouching()
                && (!StealthHelper.isOnFov(observerPlayer, player, 180) || StealthHelper.isOnBush(player)) // ← can't stealth while on pure FoV
                && !isOnShadowFormTimeoutForObserver(observerPlayer, player)                                    // ← if is timeout, can't stealth again while in LoS
                && !player.isCurrentlyGlowing()                                                                 // ← can't stealth while glowing
                && !MarkedTargetsManager.isMarked(player)                                                       // ← can't stealth while marked
                && canUsePvpStealth(observerPlayer, player);                                                    // ← can stealth if all canUsePvpStealth conditions are attended
    }

    private static boolean canUsePvpStealth(Player localPlayer, Player targetPlayer) {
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

    // Calculates the binary alert levels

    public static void updatePvpAlertLevel() {
        Player observerPlayer = ClientUtils.getClientPlayer();
        if (observerPlayer == null) return;

        for (Player hidingPlayer : observerPlayer.level().players()) {
            if (hidingPlayer == observerPlayer) continue;

            if (StealthHelper.isOnFov(hidingPlayer, observerPlayer, 180) && canUsePvpStealth(observerPlayer, hidingPlayer)) {
                StealthClientManager.setTargetPvpVisibility(calculatePvpAlertLevel(hidingPlayer));
                break;
            } else {
                StealthClientManager.setTargetPvpVisibility(0);
            }

        }
    }

    private static int calculatePvpAlertLevel(Player player) {
        if (player.isInvisible()) {
            return 50;
        } else {
            return 90;
        }
    }

    // Shadow form timeout methods

    public static Set<UUID> getTimeoutsForObserver(Player observer) {
        return shadowFormTimeout.get(observer.getUUID());
    }

    public static void putOnShadowFormTimeoutForObserver(Player observer, Player player) {
        Set<UUID> timeoutsForObserver = shadowFormTimeout.computeIfAbsent(observer.getUUID(), k -> new HashSet<>());
        timeoutsForObserver.add(player.getUUID());
    }

    public static void removeShadowFormTimeout(Player observer, UUID player) {
        Set<UUID> timeoutsForObserver = shadowFormTimeout.get(observer.getUUID());
        if (timeoutsForObserver != null) {
            timeoutsForObserver.remove(player);

            if (timeoutsForObserver.isEmpty()) {
                shadowFormTimeout.remove(observer.getUUID());
            }
        }
    }
    public static boolean isOnShadowFormTimeoutForObserver(Player observer, Player player) {
        Set<UUID> timeoutsForObserver = shadowFormTimeout.get(observer.getUUID());
        if (timeoutsForObserver == null) {
            return false;
        }
        return timeoutsForObserver.contains(player.getUUID());
    }

}
