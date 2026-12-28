package net.dndats.hackersandslashers.impl.combat.resources.energy;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketChargeState;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketEnergySync;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

public class EnergyHelper {

    private static final String LAST_ENERGY_USAGE_KEY = "hns_last_energy_usage";
    private static final int REGEN_DELAY_TICKS = 40;
    private static final int MIN_REGEN_FOOD_LEVEL = 7;

    public static void consumeEnergyGradually(Player player, boolean condition, float amount, int intervalTicks) {
        consumeEnergyGradually(player, condition, amount, intervalTicks, 0f);
    }

    public static void consumeEnergyGradually(Player player, boolean condition, float amount, int intervalTicks, float limitPercentage) {
        String tickKey = "hns_gradual_drain_tick";
        String consumedKey = "hns_gradual_drain_consumed";
        if (!condition) {
            player.getPersistentData().putInt(tickKey, 0);
            player.getPersistentData().putFloat(consumedKey, 0f);
            return;
        }

        int currentTicks = player.getPersistentData().getInt(tickKey) + 1;
        float totalConsumed = player.getPersistentData().getFloat(consumedKey);

        if (currentTicks >= intervalTicks) {
            currentTicks = 0;
            float currentEnergy = getCurrentEnergy(player);
            float limit = getMaxEnergy() * (limitPercentage / 100f);

            if (currentEnergy > limit && totalConsumed < 8.0f) {
                float toConsume = Math.min(Math.min(amount, currentEnergy - limit), 8.0f - totalConsumed);
                player.getPersistentData().putFloat(consumedKey, totalConsumed + toConsume);

                if (tryConsume(player, toConsume) && player.level().isClientSide()) {
                    ClientCombatState state = ComboManager.getState(player);
                    if (state != null) {
                        state.energyConsumedDuringCharge += toConsume;
                    }
                }
            }
        }
        player.getPersistentData().putInt(tickKey, currentTicks);
    }

    public static float getMaxEnergy() {
        ICombatResourceProvider provider = CombatResourceRegistry.resolveProvider(VanillaResourceProviders.ENERGY_ID);
        return provider != null ? (float) Math.max(0.0, provider.getMax(null)) : 10.0f;
    }

    public static boolean isEnergyEnabled() {
        return CombatResourceRegistry.isResourceActive(VanillaResourceProviders.ENERGY_ID);
    }

    public static int getRegenDelayTicks() {
        return REGEN_DELAY_TICKS;
    }

    public static float calculateRegenPerTick(Player player) {
        if (player == null || !player.isAlive() || !isEnergyEnabled()) {
            return 0f;
        }
        if (PlayerHelper.isParrying(player)
                || player.getPersistentData().getBoolean("hns_is_charging")
                || player.hasEffect(ModMobEffects.STAGGER)) {
            return 0f;
        }

        long lastUsage = player.getPersistentData().getLong(LAST_ENERGY_USAGE_KEY);
        long now = player.level().getGameTime();
        // Clamp against world/dimension time jumps backwards
        if (lastUsage > now) {
            lastUsage = now;
            player.getPersistentData().putLong(LAST_ENERGY_USAGE_KEY, now);
        }
        if (now - lastUsage < REGEN_DELAY_TICKS || player.getFoodData().getFoodLevel() < MIN_REGEN_FOOD_LEVEL) {
            return 0f;
        }

        int rechargeTicks = (int) player.getAttributeValue(ModAttributes.ENERGY_RECHARGE);
        int interval = rechargeTicks <= 0 ? 20 : rechargeTicks;
        return (player.tickCount % interval == 0) ? 1.0f : 0f;
    }

    public static boolean tryConsume(Player player, float amount) {
        if (player == null) {
            return false;
        }
        if (player.isCreative()) {
            return true;
        }
        return CombatResourceHelper.tryConsume(player, VanillaResourceProviders.ENERGY_ID.toString(), amount, false);
    }

    public static void restoreAdditionalEnergy(Player player, float amount, boolean sync) {
        if (player == null || player.level().isClientSide() || amount <= 0.0f) {
            return;
        }
        restoreRaw(player, amount, sync);
    }

    public static void restoreAdditionalEnergy(Player player, float amount) {
        restoreAdditionalEnergy(player, amount, true);
    }

    public static void setContinuousDrainState(Player player, boolean isDraining) {
        if (player.level().isClientSide()) {
            PacketDistributor.sendToServer(new C2S_PacketChargeState(isDraining));
        }
    }

    public static void consumeAdditionalEnergy(Player player, float amount) {
        if (player == null || player.level().isClientSide() || amount <= 0.0f) {
            return;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            float newEnergy = Math.max(0.0f, getRawCurrentEnergy(player) - amount);
            markEnergyUsage(player);
            player.setData(ModDataAttachments.CURRENT_ENERGY, newEnergy);
            if (serverPlayer.connection != null) {
                PacketDistributor.sendToPlayer(serverPlayer, new C2S_PacketEnergySync(newEnergy));
            }
        }
    }

    public static float getCurrentEnergy(Player player) {
        return (float) CombatResourceHelper.getCurrent(player, VanillaResourceProviders.ENERGY_ID.toString());
    }

    public static float getRawCurrentEnergy(Player player) {
        if (player == null) {
            return 0.0f;
        }
        float maxEnergy = getMaxEnergy();
        if (player.level() != null && player.level().isClientSide()) {
            return Math.min(maxEnergy, EnergyManager.getCurrentEnergy());
        }
        return Math.min(maxEnergy, Math.max(0.0f, player.getData(ModDataAttachments.CURRENT_ENERGY)));
    }

    public static boolean tryConsumeRaw(Player player, float amount, boolean simulate) {
        if (player == null) {
            return false;
        }
        if (player.isCreative() || amount <= 0.0f) {
            return true;
        }
        if (player.level() != null && player.level().isClientSide()) {
            if (EnergyManager.getCurrentEnergy() >= amount) {
                if (!simulate) {
                    EnergyManager.consumeEnergy(amount);
                    markEnergyUsage(player);
                }
                return true;
            }
            if (!simulate) {
                EnergyManager.triggerBlink();
            }
            return false;
        }

        float currentServerEnergy = getRawCurrentEnergy(player);
        if (currentServerEnergy >= amount) {
            if (!simulate) {
                float newEnergy = Math.max(0.0f, currentServerEnergy - amount);
                player.setData(ModDataAttachments.CURRENT_ENERGY, newEnergy);
                markEnergyUsage(player);
                if (player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
                    PacketDistributor.sendToPlayer(serverPlayer, new C2S_PacketEnergySync(newEnergy));
                }
            }
            return true;
        }
        if (!simulate && player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            PacketDistributor.sendToPlayer(serverPlayer, new C2S_PacketEnergySync(currentServerEnergy));
        }
        return false;
    }

    public static float restoreRaw(Player player, float amount, boolean sync) {
        if (player == null || amount <= 0.0f) {
            return 0.0f;
        }
        float maxEnergy = getMaxEnergy();
        if (player.level() != null && player.level().isClientSide()) {
            float before = EnergyManager.getCurrentEnergy();
            float after = Math.min(maxEnergy, before + amount);
            EnergyManager.setClientEnergy(after);
            return Math.max(0.0f, after - before);
        }
        float before = getRawCurrentEnergy(player);
        float after = Math.min(maxEnergy, before + amount);
        player.setData(ModDataAttachments.CURRENT_ENERGY, after);
        if (sync && player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            PacketDistributor.sendToPlayer(serverPlayer, new C2S_PacketEnergySync(after));
        }
        return Math.max(0.0f, after - before);
    }

    public static void setRaw(Player player, float value, boolean sync) {
        if (player == null) {
            return;
        }
        float clamped = Math.max(0.0f, Math.min(getMaxEnergy(), value));
        if (player.level() != null && player.level().isClientSide()) {
            EnergyManager.setClientEnergy(clamped);
            return;
        }
        player.setData(ModDataAttachments.CURRENT_ENERGY, clamped);
        if (sync && player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            PacketDistributor.sendToPlayer(serverPlayer, new C2S_PacketEnergySync(clamped));
        }
    }

    private static void markEnergyUsage(Player player) {
        if (player.level() != null) {
            player.getPersistentData().putLong(LAST_ENERGY_USAGE_KEY, player.level().getGameTime());
        }
    }
}
