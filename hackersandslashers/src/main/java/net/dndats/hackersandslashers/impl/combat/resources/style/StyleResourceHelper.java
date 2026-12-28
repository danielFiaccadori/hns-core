package net.dndats.hackersandslashers.impl.combat.resources.style;

import net.dndats.hackersandslashers.common.network.packets.S2C_PacketStyleSync;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

public final class StyleResourceHelper {

    public static final boolean IS_ULTIMATE_SYSTEM_ENABLED = true;

    private static final int DECAY_DELAY_TICKS = 200; // 10 seconds at 20 TPS
    private static final int DECAY_RATE_TICKS = 10;   // 2 points per second

    private static byte clientStylePoints = 0;
    private static long lastStyleGainTime = 0;
    private static boolean isAnimatingBounce = false;

    private StyleResourceHelper() {
    }

    public static byte getStylePoints(Player player) {
        return getRawStylePoints(player);
    }

    public static void setStylePoints(Player player, byte points) {
        setRawStylePoints(player, points);
    }

    public static byte getRawStylePoints(Player player) {
        if (!IS_ULTIMATE_SYSTEM_ENABLED || player == null) {
            return 0;
        }
        if (player.level() != null && player.level().isClientSide()) {
            return clientStylePoints;
        }
        return player.getData(ModDataAttachments.STYLE_POINTS);
    }

    public static void setRawStylePoints(Player player, byte points) {
        if (!IS_ULTIMATE_SYSTEM_ENABLED || player == null) {
            points = 0;
        }
        byte clamped = (byte) Math.clamp(points, 0, getMaxStylePoints());

        if (player.level() != null && !player.level().isClientSide()) {
            player.setData(ModDataAttachments.STYLE_POINTS, clamped);
            if (player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
                PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketStyleSync(clamped));
            }
        } else {
            setClientStylePoints(clamped);
        }
    }

    public static void setClientStylePoints(byte points) {
        clientStylePoints = points;
    }

    public static int getMaxStylePoints() {
        ICombatResourceProvider provider = CombatResourceRegistry.resolveProvider(VanillaResourceProviders.STYLE_ID);
        return provider != null ? (int) Math.min(Byte.MAX_VALUE, Math.round(provider.getMax(null))) : 100;
    }

    public static void addStylePoints(Player player, byte amount) {
        if (player == null || (player.level() != null && player.level().isClientSide())) {
            return;
        }
        if (AbilityManager.isUltimateActive(player) || PlayerHelper.isMounted(player)) {
            return;
        }
        onCombatEngaged(player);

        byte currentStyle = getStylePoints(player);
        byte newStyle = (byte) Math.min(getMaxStylePoints(), currentStyle + amount);
        if (newStyle != currentStyle) {
            setStylePoints(player, newStyle);
        }
    }

    public static void onCombatEngaged(Player player) {
        if (player != null && player.level() != null && !player.level().isClientSide()) {
            player.setData(ModDataAttachments.STYLE_COMBAT_TIMER, 0);
        }
    }

    public static void tickStyleDecay(Player player) {
        if (player == null || player.level() == null || player.level().isClientSide()) {
            return;
        }
        if (AbilityManager.isUltimateActive(player) || !CombatResourceRegistry.isResourceActive(VanillaResourceProviders.STYLE_ID)) {
            return;
        }

        int timer = player.getData(ModDataAttachments.STYLE_COMBAT_TIMER);
        byte currentStyle = getStylePoints(player);

        if (currentStyle <= 0) {
            if (timer > 0) {
                player.setData(ModDataAttachments.STYLE_COMBAT_TIMER, 0);
            }
            return;
        }

        timer++;
        if (timer >= DECAY_DELAY_TICKS && (timer - DECAY_DELAY_TICKS) % DECAY_RATE_TICKS == 0) {
            setStylePoints(player, (byte) Math.max(0, currentStyle - 1));
        }
        player.setData(ModDataAttachments.STYLE_COMBAT_TIMER, timer);
    }

    public static void resetStyle(Player player) {
        if (player != null && getStylePoints(player) > 0) {
            setStylePoints(player, (byte) 0);
        }
    }

    public static void syncStyleToClient(Player player) {
        if (player == null || (player.level() != null && player.level().isClientSide())) {
            return;
        }
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketStyleSync(getRawStylePoints(player)));
        }
    }

    public static void triggerBounceAnimation() {
        lastStyleGainTime = System.currentTimeMillis();
        isAnimatingBounce = true;
    }

    public static long getLastStyleGainTime() {
        return lastStyleGainTime;
    }

    public static boolean isAnimatingBounce() {
        if (!isAnimatingBounce) {
            return false;
        }
        if (System.currentTimeMillis() - lastStyleGainTime > 300) {
            isAnimatingBounce = false;
            return false;
        }
        return true;
    }

    public static void stopBounceAnimation() {
        isAnimatingBounce = false;
    }
}
