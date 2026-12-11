package net.dndats.hackersandslashers.impl.combat.events.providers;

import net.dndats.hackersandslashers.impl.combat.events.CombatEventSourceProvider;
import net.dndats.hackersandslashers.impl.combat.events.ResolvedEventSource;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager.ActiveAbilityInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Provides currently active timed abilities and ultimates managed by {@link AbilityManager}.
 */
public final class ActiveAbilitySourceProvider implements CombatEventSourceProvider {

    @Override
    public int priority() {
        return 200;
    }

    @Override
    public void collectSources(@Nullable Player player, @Nullable ItemStack weapon, List<ResolvedEventSource> out) {
        if (player == null) {
            return;
        }
        for (ActiveAbilityInstance instance : AbilityManager.getActiveAbilities(player)) {
            if (instance.getAbility() == null) {
                continue;
            }
            String activeKey = (instance.isUltimate() ? "ultimate_" : "ability_") + instance.getId();
            out.add(new ResolvedEventSource(activeKey, instance.getAbility(), instance.getParamOverrides(), false));
        }
    }
}
