package net.dndats.hackersandslashers.impl.combat.events;

import net.dndats.hackersandslashers.impl.combat.events.providers.DefaultCombatEventSources;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Central registry for polymorphic {@link CombatEventSourceProvider} contributors.
 * External systems and addons can register additional event source providers at bootstrap time
 * without modifying any dispatcher logic.
 */
public final class CombatEventSourceRegistry {

    private static final List<CombatEventSourceProvider> PROVIDERS = new CopyOnWriteArrayList<>();
    private static final AtomicBoolean DEFAULTS_INITIALIZED = new AtomicBoolean(false);

    private CombatEventSourceRegistry() {
    }

    /**
     * Registers all built-in HnS combat event source providers once in an idempotent manner.
     */
    public static void ensureDefaultsRegistered() {
        if (DEFAULTS_INITIALIZED.compareAndSet(false, true)) {
            DefaultCombatEventSources.registerAll();
        }
    }

    /**
     * Registers a {@link CombatEventSourceProvider} into the dispatch pipeline, sorted by priority.
     */
    public static void register(CombatEventSourceProvider provider) {
        if (provider == null) {
            return;
        }
        ensureDefaultsRegistered();
        for (CombatEventSourceProvider existing : PROVIDERS) {
            if (existing.getClass().equals(provider.getClass())) {
                return;
            }
        }
        List<CombatEventSourceProvider> updated = new ArrayList<>(PROVIDERS);
        updated.add(provider);
        updated.sort(Comparator.comparingInt(CombatEventSourceProvider::priority));
        PROVIDERS.clear();
        PROVIDERS.addAll(updated);
    }

    /**
     * Unregisters a provider instance (primarily useful for isolated unit testing).
     */
    public static void unregister(CombatEventSourceProvider provider) {
        if (provider != null) {
            PROVIDERS.remove(provider);
        }
    }

    /**
     * Collects all active {@link ResolvedEventSource} instances across registered providers.
     */
    public static List<ResolvedEventSource> collectAllSources(@Nullable Player player, @Nullable ItemStack weapon) {
        ensureDefaultsRegistered();
        if (player == null) {
            return List.of();
        }
        List<ResolvedEventSource> out = new ArrayList<>();
        for (CombatEventSourceProvider provider : PROVIDERS) {
            provider.collectSources(player, weapon, out);
        }
        return out;
    }

    /**
     * Collects only weapon-bound {@link ResolvedEventSource} instances (used for secondary/off-hand dispatches).
     */
    public static List<ResolvedEventSource> collectWeaponBoundSources(@Nullable Player player, @Nullable ItemStack weapon) {
        ensureDefaultsRegistered();
        if (player == null || weapon == null || weapon.isEmpty()) {
            return List.of();
        }
        List<ResolvedEventSource> out = new ArrayList<>();
        for (CombatEventSourceProvider provider : PROVIDERS) {
            if (provider.isWeaponBound()) {
                provider.collectSources(player, weapon, out);
            }
        }
        return out;
    }
}
