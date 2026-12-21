package net.dndats.hackersandslashers.impl.combat.events.providers;

import net.dndats.hackersandslashers.impl.combat.events.CombatEventSourceProvider;
import net.dndats.hackersandslashers.impl.combat.events.ResolvedEventSource;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Provides equipped player augments as generic {@link ScriptableObject} event sources.
 */
public final class AugmentSourceProvider implements CombatEventSourceProvider {

    @Override
    public int priority() {
        return 300;
    }

    @Override
    public void collectSources(@Nullable Player player, @Nullable ItemStack weapon, List<ResolvedEventSource> out) {
        if (player == null) {
            return;
        }
        for (Map.Entry<Integer, ScriptableObject> entry : RuneManager.getEquippedAugmentSlots(player).entrySet()) {
            ScriptableObject augment = entry.getValue();
            if (augment == null) {
                continue;
            }
            if (augment instanceof RuneDefinition runeDef && runeDef.augmentType() != null && !runeDef.augmentType().allowsEvents()) {
                continue;
            }
            String augmentId = augment.getId() != null ? augment.getId().toString() : "unknown";
            String sourceKey = "augment_slot_" + entry.getKey() + "_" + augmentId;
            out.add(new ResolvedEventSource(sourceKey, augment, null, false));
        }
    }
}
