package net.dndats.hackersandslashers.impl.combat.events;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public interface CombatEventSourceProvider {

    default int priority() {
        return 100;
    }

    default boolean isWeaponBound() {
        return false;
    }

    void collectSources(@Nullable Player player, @Nullable ItemStack weapon, List<ResolvedEventSource> out);
}
