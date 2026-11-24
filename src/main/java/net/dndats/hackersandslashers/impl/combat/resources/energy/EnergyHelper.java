package net.dndats.hackersandslashers.impl.combat.resources.energy;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketChargeState;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketEnergySync;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition.RegenerationConfig;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;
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
                float currentEnergy = getCurrentEnergy(player);
                float maxEnergy = getMaxEnergy();
                float limit = maxEnergy * (limitPercentage / 100f);

                if (currentEnergy > limit && totalConsumed < 8.0f) {
                    float toConsume = Math.min(amount, currentEnergy - limit);
                    toConsume = Math.min(toConsume, 8.0f - totalConsumed);

                    player.getPersistentData().putFloat(consumedKey, totalConsumed + toConsume);

                    if (tryConsume(player, toConsume) && player.level().isClientSide()) {
                        // Track how much was consumed during this charge (useful for power attack scaling)
                        ClientCombatState state = ComboManager.getState(player);
                        if (state != null) {
                            state.energyConsumedDuringCharge += toConsume;
                        }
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

    public static float getMaxEnergy() {
        CombatResourceDefinition def = CombatResourceRegistry.getDatapackDefinition(VanillaResourceProviders.ENERGY_ID);
        return def != null ? (float) Math.max(0.0, def.getMax()) : 10.0f;
    }

    public static boolean isEnergyEnabled() {
        CombatResourceDefinition def = CombatResourceRegistry.getDatapackDefinition(VanillaResourceProviders.ENERGY_ID);
        return def == null || def.isEnabled();
    }

    public static int getRegenDelayTicks() {
        CombatResourceDefinition def = CombatResourceRegistry.getDatapackDefinition(VanillaResourceProviders.ENERGY_ID);
        if (def != null && def.getRegeneration() != null && def.getRegeneration().delayAfterUseTicks() > 0) {
            return def.getRegeneration().delayAfterUseTicks();
        }
        return REGEN_DELAY_TICKS;
    }

    public static float calculateRegenPerTick(Player player) {
        if (player == null || !player.isAlive() || !isEnergyEnabled()) {
            return 0;
        }
        // When Energy is redirected to an external mod's resource pool, let that mod own its regeneration loop.
        var resolved = CombatResourceRegistry.resolveTarget(VanillaResourceProviders.ENERGY_ID);
        if (resolved != null && resolved.redirected()) {
            return 0;
        }

        CombatResourceDefinition def = CombatResourceRegistry.getDatapackDefinition(VanillaResourceProviders.ENERGY_ID);
        RegenerationConfig regen = def != null ? def.getRegeneration() : null;

        boolean pauseDefend = regen == null || regen.pauseWhileDefending();
        if (pauseDefend && PlayerHelper.isParrying(player)) {
            return 0;
        }
        boolean pauseCharge = regen == null || regen.pauseWhileCharging();
        if (pauseCharge && player.getPersistentData().getBoolean("hns_is_charging")) {
            return 0;
        }
        if (regen != null && !regen.pauseOnEffects().isEmpty()) {
            for (ResourceLocation effectId : regen.pauseOnEffects()) {
                Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT.getHolder(effectId).orElse(null);
                if (holder != null && player.hasEffect(holder)) {
                    return 0;
                }
            }
        } else if (player.hasEffect(ModMobEffects.STAGGER)) {
            return 0;
        }

        long lastUsage = player.getPersistentData().getLong(LAST_ENERGY_USAGE_KEY);
        long now = player.level().getGameTime();

        // Fix for world/dimension changes where time might jump backwards
        if (lastUsage > now) {
            lastUsage = now;
            player.getPersistentData().putLong(LAST_ENERGY_USAGE_KEY, now);
        }

        int delayTicks = regen != null ? regen.delayAfterUseTicks() : REGEN_DELAY_TICKS;
        if (now - lastUsage < delayTicks) {
            return 0;
        }

        int minFood = regen != null ? regen.minFoodLevel() : 7;
        if (player.getFoodData().getFoodLevel() < minFood) {
            return 0;
        }

        int rechargeTicks = resolveRechargeTicks(player, regen);
        float amount = regen != null && regen.amount() > 0.0 ? (float) regen.amount() : 1.0f;
        if (player.tickCount % rechargeTicks == 0) {
            return amount;
        }
        return 0f;
    }

    private static int resolveRechargeTicks(Player player, RegenerationConfig regen) {
        if (regen != null && regen.intervalAttribute() != null) {
            Holder<Attribute> holder = BuiltInRegistries.ATTRIBUTE.getHolder(regen.intervalAttribute()).orElse(null);
            if (holder != null) {
                AttributeInstance attr = player.getAttribute(holder);
                if (attr != null && attr.getValue() > 0.0) {
                    return Math.max(1, (int) Math.round(attr.getValue()));
                }
            }
            return Math.max(1, regen.defaultIntervalTicks());
        }
        int rechargeTicks = (int) player.getAttributeValue(ModAttributes.ENERGY_RECHARGE);
        return rechargeTicks <= 0 ? 20 : rechargeTicks;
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
        var resolved = CombatResourceRegistry.resolveTarget(VanillaResourceProviders.ENERGY_ID);
        if (resolved == null) {
            return;
        }
        if (resolved.redirected()) {
            resolved.provider().restore(player, amount * resolved.scale());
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
        var resolved = CombatResourceRegistry.resolveTarget(VanillaResourceProviders.ENERGY_ID);
        if (resolved == null) {
            return;
        }
        if (resolved.redirected()) {
            double targetCurrent = resolved.provider().getCurrent(player);
            resolved.provider().tryConsume(player, Math.min(targetCurrent, amount * resolved.scale()), false);
            return;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            float currentEnergy = getRawCurrentEnergy(player);
            float newEnergy = Math.max(0.0f, currentEnergy - amount);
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

    /**
     * Reads raw local HnS Energy storage bypassing redirect rules (used internally by {@link VanillaResourceProviders}).
     */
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

    /**
     * Attempts to consume raw local HnS Energy storage bypassing redirect rules.
     */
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
        } else {
            if (!simulate && player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
                PacketDistributor.sendToPlayer(serverPlayer, new C2S_PacketEnergySync(currentServerEnergy));
            }
            return false;
        }
    }

    /**
     * Restores raw local HnS Energy storage bypassing redirect rules.
     */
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

    /**
     * Sets raw local HnS Energy storage directly bypassing redirect rules.
     */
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
