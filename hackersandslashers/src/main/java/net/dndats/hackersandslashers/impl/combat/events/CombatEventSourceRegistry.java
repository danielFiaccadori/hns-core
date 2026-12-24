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

public final class CombatEventSourceRegistry {

    private static final List<CombatEventSourceProvider> PROVIDERS = new CopyOnWriteArrayList<>();
    private static final AtomicBoolean DEFAULTS_INITIALIZED = new AtomicBoolean(false);

    private CombatEventSourceRegistry() {
    }

    public static void ensureDefaultsRegistered() {
        if (DEFAULTS_INITIALIZED.compareAndSet(false, true)) {
            DefaultCombatEventSources.registerAll();
        }
    }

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

    public static void unregister(CombatEventSourceProvider provider) {
        if (provider != null) {
            PROVIDERS.remove(provider);
        }
    }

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
