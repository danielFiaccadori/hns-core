package net.dndats.hackersandslashers.impl.combat.resources.style;

import net.dndats.hackersandslashers.common.network.packets.S2C_PacketStyleSync;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Stateless helper managing the built-in {@code hackersandslashers:style} resource lifecycle:
 * storage, combat gain, data-driven decay, reset rules, and HUD bounce animation timing.
 */
public final class StyleResourceHelper {

    public static final boolean IS_ULTIMATE_SYSTEM_ENABLED = true;

    private static final int DEFAULT_DECAY_DELAY_TICKS = 200; // 10 seconds
    private static final int DEFAULT_DECAY_RATE_TICKS = 10;   // Decay every half second

    private static byte clientStylePoints = 0;
    private static long lastStyleGainTime = 0;
    private static boolean isAnimatingBounce = false;

    private StyleResourceHelper() {
    }

    /**
     * Reads current Style Points, following active {@code redirectTo} rules on {@code hackersandslashers:style}.
     */
    public static byte getStylePoints(Player player) {
        if (!IS_ULTIMATE_SYSTEM_ENABLED || player == null) {
            return 0;
        }
        CombatResourceDefinition def = CombatResourceRegistry.getDatapackDefinition(VanillaResourceProviders.STYLE_ID);
        if (def != null && !def.isEnabled()) {
            return 0;
        }
        var resolved = CombatResourceRegistry.resolveTarget(VanillaResourceProviders.STYLE_ID);
        if (resolved != null && resolved.redirected()) {
            return (byte) Math.max(0, Math.min(Byte.MAX_VALUE,
                    Math.round(resolved.provider().getCurrent(player) / resolved.scale())));
        }
        return getRawStylePoints(player);
    }

    /**
     * Sets Style Points, following active {@code redirectTo} rules on {@code hackersandslashers:style}.
     */
    public static void setStylePoints(Player player, byte points) {
        if (!IS_ULTIMATE_SYSTEM_ENABLED || player == null) {
            return;
        }
        var resolved = CombatResourceRegistry.resolveTarget(VanillaResourceProviders.STYLE_ID);
        if (resolved != null && resolved.redirected()) {
            resolved.provider().set(player, Math.max(0.0, points * resolved.scale()));
            return;
        }
        setRawStylePoints(player, points);
    }

    /**
     * Reads raw local HnS Style storage bypassing redirect rules (used by {@link VanillaResourceProviders}).
     */
    public static byte getRawStylePoints(Player player) {
        if (!IS_ULTIMATE_SYSTEM_ENABLED || player == null) {
            return 0;
        }
        if (player.level() != null && player.level().isClientSide()) {
            return clientStylePoints;
        }
        return player.getData(ModDataAttachments.STYLE_POINTS);
    }

    /**
     * Writes raw local HnS Style storage bypassing redirect rules (used by {@link VanillaResourceProviders}).
     */
    public static void setRawStylePoints(Player player, byte points) {
        if (!IS_ULTIMATE_SYSTEM_ENABLED || player == null) {
            points = 0;
        }
        byte clamped = (byte) Math.max(0, Math.min(getMaxStylePoints(), points));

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
        CombatResourceDefinition def = CombatResourceRegistry.getDatapackDefinition(VanillaResourceProviders.STYLE_ID);
        return def != null ? (int) Math.min(Byte.MAX_VALUE, Math.round(def.getMax())) : 100;
    }

    /**
     * Awards Style Points during combat unless an ultimate is active or the player is mounted.
     */
    public static void addStylePoints(Player player, byte amount) {
        if (player == null || (player.level() != null && player.level().isClientSide())) {
            return;
        }
        if (AbilityManager.isUltimateActive(player) || PlayerHelper.isMounted(player)) {
            return;
        }
        onCombatEngaged(player);

        byte currentStyle = getStylePoints(player);
        int maxStyle = getMaxStylePoints();
        byte newStyle = (byte) Math.min(maxStyle, currentStyle + amount);
        if (newStyle != currentStyle) {
            setStylePoints(player, newStyle);
        }
    }

    public static void onCombatEngaged(Player player) {
        if (player != null && player.level() != null && !player.level().isClientSide()) {
            player.setData(ModDataAttachments.STYLE_COMBAT_TIMER, 0);
        }
    }

    /**
     * Advances idle Style decay using timings configured by {@code style.hns}.
     */
    public static void tickStyleDecay(Player player) {
        if (player == null || player.level() == null || player.level().isClientSide()) {
            return;
        }
        if (AbilityManager.isUltimateActive(player)) {
            return;
        }

        CombatResourceDefinition def = CombatResourceRegistry.getDatapackDefinition(VanillaResourceProviders.STYLE_ID);
        if (def != null && !def.isEnabled()) {
            return;
        }
        var resolved = CombatResourceRegistry.resolveTarget(VanillaResourceProviders.STYLE_ID);
        if (resolved != null && resolved.redirected()) {
            return;
        }

        int delayTicks = (def != null && def.getDecayDelayTicks() > 0)
                ? def.getDecayDelayTicks()
                : DEFAULT_DECAY_DELAY_TICKS;
        int decayRateTicks = DEFAULT_DECAY_RATE_TICKS;
        if (def != null && def.getDecayPerSecond() > 0.0) {
            decayRateTicks = Math.max(1, (int) Math.round(20.0 / def.getDecayPerSecond()));
        }

        int timer = player.getData(ModDataAttachments.STYLE_COMBAT_TIMER);
        byte currentStyle = getStylePoints(player);

        if (currentStyle > 0) {
            timer++;
            if (timer >= delayTicks && (timer - delayTicks) % decayRateTicks == 0) {
                setStylePoints(player, (byte) Math.max(0, currentStyle - 1));
            }
            player.setData(ModDataAttachments.STYLE_COMBAT_TIMER, timer);
        } else if (timer > 0) {
            player.setData(ModDataAttachments.STYLE_COMBAT_TIMER, 0);
        }
    }

    /**
     * Resets accumulated Style Points to zero.
     */
    public static void resetStyle(Player player) {
        if (player != null && getStylePoints(player) > 0) {
            setStylePoints(player, (byte) 0);
        }
    }

    /**
     * Synchronizes the player's current authoritative server Style Points to their client.
     */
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
