package net.dndats.hackersandslashers.impl.combat.resources;

import net.dndats.hackersandslashers.common.data.CustomResourcesData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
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

/**
 * Pure server-side tick manager driving passive regeneration and decay for all data-driven
 * {@link DataDrivenResourceProvider} pools defined via {@code resource { ... }}.
 */
public final class ResourceTickManager {

    private ResourceTickManager() {
    }

    /**
     * Advances regeneration and decay timers for all custom data-driven resources on {@code player}.
     *
     * @param player Server-side acting player.
     */
    public static void tickCustomResources(Player player) {
        if (player == null || player.level() == null || player.level().isClientSide() || !player.isAlive()) {
            return;
        }

        CustomResourcesData data = player.getData(ModDataAttachments.CUSTOM_RESOURCES);
        boolean modified = false;
        long now = player.level().getGameTime();

        for (DataDrivenResourceProvider provider : CombatResourceRegistry.getDataDrivenProviders()) {
            if (!provider.isEnabled()) {
                continue;
            }
            CombatResourceDefinition def = provider.getDefinition();
            if (def.getMirrorOf() != null && !def.getMirrorOf().isBlank()) {
                continue;
            }
            ResourceLocation id = provider.getId();

            if (!data.hasValue(id)) {
                data.setValue(id, (float) def.getInitial());
                modified = true;
            }

            float current = data.getValue(id, (float) def.getInitial());
            float max = (float) def.getMax();
            long lastUsage = data.getLastUsageGameTime(id);
            if (lastUsage > now) {
                lastUsage = now;
                data.markUsage(id, now);
            }
            long idleTicks = now - lastUsage;

            // 1. Decay toward 0 after inactivity
            if (def.getDecayPerSecond() > 0.0 && current > 0.0f && idleTicks >= def.getDecayDelayTicks()) {
                float decayPerTick = (float) (def.getDecayPerSecond() / 20.0);
                float next = Math.max(0.0f, current - decayPerTick);
                if (Math.abs(next - current) > 1.0e-5f) {
                    data.setValue(id, next);
                    current = next;
                    modified = true;
                }
            }

            // 2. Passive regeneration
            RegenerationConfig regen = def.getRegeneration();
            if (regen != null && regen.amount() > 0.0 && current < max) {
                if (canRegenerate(player, regen, idleTicks)) {
                    int intervalTicks = resolveRegenInterval(player, regen);
                    if (player.tickCount % intervalTicks == 0) {
                        float next = (float) Math.min(max, current + regen.amount());
                        if (Math.abs(next - current) > 1.0e-5f) {
                            data.setValue(id, next);
                            modified = true;
                        }
                    }
                }
            }
        }

        if (modified && player instanceof ServerPlayer serverPlayer) {
            CombatResourceHelper.syncCustomResourcesToClient(serverPlayer, data);
        }
    }

    private static boolean canRegenerate(Player player, RegenerationConfig regen, long idleTicks) {
        if (idleTicks < regen.delayAfterUseTicks()) {
            return false;
        }
        if (regen.minFoodLevel() > 0 && player.getFoodData().getFoodLevel() < regen.minFoodLevel()) {
            return false;
        }
        if (regen.pauseWhileDefending() && PlayerHelper.isParrying(player)) {
            return false;
        }
        if (regen.pauseWhileCharging() && player.getPersistentData().getBoolean("hns_is_charging")) {
            return false;
        }
        for (ResourceLocation effectId : regen.pauseOnEffects()) {
            Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT.getHolder(effectId).orElse(null);
            if (holder != null && player.hasEffect(holder)) {
                return false;
            }
        }
        return true;
    }

    private static int resolveRegenInterval(Player player, RegenerationConfig regen) {
        if (regen.intervalAttribute() != null) {
            Holder<Attribute> attrHolder = BuiltInRegistries.ATTRIBUTE.getHolder(regen.intervalAttribute()).orElse(null);
            if (attrHolder != null) {
                AttributeInstance inst = player.getAttribute(attrHolder);
                if (inst != null && inst.getValue() > 0.0) {
                    return Math.max(1, (int) Math.round(inst.getValue()));
                }
            }
        }
        return Math.max(1, regen.defaultIntervalTicks());
    }
}
