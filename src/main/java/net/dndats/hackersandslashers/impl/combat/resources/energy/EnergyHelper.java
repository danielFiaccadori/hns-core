package net.dndats.hackersandslashers.impl.combat.resources.energy;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketChargeState;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketEnergySync;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;

public class EnergyHelper {

    private static final String LAST_ENERGY_USAGE_KEY = "hns_last_energy_usage";
    private static final int REGEN_DELAY_TICKS = 40;

    public static void consumeEnergyGradually(Player player, boolean condition, float amount, int intervalTicks) {
        consumeEnergyGradually(player, condition, amount, intervalTicks, 0f);
    }

    public static void consumeEnergyGradually(Player player, boolean condition, float amount, int intervalTicks, float limitPercentage) {
        String tickKey = "hns_gradual_drain_tick";
        String consumedKey = "hns_gradual_drain_consumed";
        if (condition) {
            int currentTicks = player.getPersistentData().getInt(tickKey);
            float totalConsumed = player.getPersistentData().getFloat(consumedKey);
            currentTicks++;

            if (currentTicks >= intervalTicks) {
                currentTicks = 0;
                float currentEnergy = player.level().isClientSide() ? EnergyManager.getCurrentEnergy() : player.getData(ModDataAttachments.CURRENT_ENERGY);
                float maxEnergy = 10.0f;
                float limit = maxEnergy * (limitPercentage / 100f);

                if (currentEnergy > limit && totalConsumed < 8.0f) {
                    float toConsume = Math.min(amount, currentEnergy - limit);
                    toConsume = Math.min(toConsume, 8.0f - totalConsumed);
                    
                    player.getPersistentData().putFloat(consumedKey, totalConsumed + toConsume);
                    
                    if (player.level().isClientSide()) {
                        handleClientSide(player, toConsume);
                        // Track how much was consumed during this charge (useful for power attack scaling)
                        ClientCombatState state = ComboManager.getState(player);
                        if (state != null) {
                            state.energyConsumedDuringCharge += toConsume;
                        }
                    } else {
                        handleServerSide((ServerPlayer) player, toConsume);
                    }
                }
            }
            player.getPersistentData().putInt(tickKey, currentTicks);
        } else {
            // Reset the counter when the condition is false
            player.getPersistentData().putInt(tickKey, 0);
            player.getPersistentData().putFloat(consumedKey, 0f);
        }
    }

    public static float calculateRegenPerTick(Player player) {
        if (player == null || !player.isAlive()) return 0;

        if (PlayerHelper.isParrying(player) || player.hasEffect(ModMobEffects.STAGGER)) {
            return 0;
        }

        long lastUsage = player.getPersistentData().getLong(LAST_ENERGY_USAGE_KEY);
        long now = player.level().getGameTime();

        // Fix for world/dimension changes where time might jump backwards
        if (lastUsage > now) {
            lastUsage = now;
            player.getPersistentData().putLong(LAST_ENERGY_USAGE_KEY, now);
        }

        if (now - lastUsage < REGEN_DELAY_TICKS) {
            return 0;
        }

        float foodLevel = player.getFoodData().getFoodLevel();
        if (foodLevel <= 6) return 0;

        int rechargeTicks = (int) player.getAttributeValue(ModAttributes.ENERGY_RECHARGE);
        if (rechargeTicks <= 0) rechargeTicks = 20;

        if (player.tickCount % rechargeTicks == 0) {
            return 1.0f;
        }
        return 0f;
    }

    public static boolean tryConsume(Player player, float amount) {
        if (player.isCreative()) return true;

        if (player.level().isClientSide()) {
            return handleClientSide(player, amount);
        } else {
            return handleServerSide((ServerPlayer) player, amount);
        }
    }

    public static void restoreAdditionalEnergy(Player player, float amount, boolean sync) {
        if (player.level().isClientSide()) return;

        if (player instanceof ServerPlayer serverPlayer) {
            float currentEnergy = player.getData(ModDataAttachments.CURRENT_ENERGY);
            float maxEnergy = 10.0f;
            float newEnergy = Math.min(maxEnergy, currentEnergy + amount);
            player.setData(ModDataAttachments.CURRENT_ENERGY, newEnergy);
            
            if (sync) {
                PacketDistributor.sendToPlayer(serverPlayer, new C2S_PacketEnergySync(newEnergy));
            }
        }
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
        if (player.level().isClientSide()) return;
        if (player instanceof ServerPlayer serverPlayer) {
            float currentEnergy = player.getData(ModDataAttachments.CURRENT_ENERGY);
            float newEnergy = Math.max(0, currentEnergy - amount);

            markEnergyUsage(player);

            player.setData(ModDataAttachments.CURRENT_ENERGY, newEnergy);
            PacketDistributor.sendToPlayer(serverPlayer, new C2S_PacketEnergySync(newEnergy));
        }
    }

    public static float getCurrentEnergy(Player player) {
        if (player.level().isClientSide()) {
            return EnergyManager.getCurrentEnergy();
        }
        if (player instanceof ServerPlayer serverPlayer) {
            return serverPlayer.getData(ModDataAttachments.CURRENT_ENERGY);
        }
        return 0;
    }

    private static boolean handleClientSide(Player player, float amount) {
        if (EnergyManager.getCurrentEnergy() >= amount) {
            EnergyManager.consumeEnergy(amount);
            markEnergyUsage(player);
            return true;
        } else {
            EnergyManager.triggerBlink();
            return false;
        }
    }

    private static boolean handleServerSide(ServerPlayer player, float amount) {
        float currentServerEnergy = player.getData(ModDataAttachments.CURRENT_ENERGY);

        if (currentServerEnergy >= amount) {
            float newEnergy = currentServerEnergy - amount;
            player.setData(ModDataAttachments.CURRENT_ENERGY, newEnergy);

            markEnergyUsage(player);

            PacketDistributor.sendToPlayer(player, new C2S_PacketEnergySync(newEnergy));
            return true;
        } else {
            PacketDistributor.sendToPlayer(player, new C2S_PacketEnergySync(currentServerEnergy));
            return false;
        }
    }

    private static void markEnergyUsage(Player player) {
        player.getPersistentData().putLong(LAST_ENERGY_USAGE_KEY, player.level().getGameTime());
    }
}
