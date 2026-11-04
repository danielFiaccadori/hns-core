package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Contextual data container passed to action execution callbacks.
 */
public record CombatContext(Player player, Entity target, ItemStack weapon, WeaponComboStep step) {

    public CombatContext(Player player, Entity target) {
        this(player, target, player != null ? player.getMainHandItem() : ItemStack.EMPTY, null);
    }

    /**
     * Resolves the world level from the acting player or target entity.
     *
     * @return The active Level, or null if neither entity is available.
     */
    public Level level() {
        if (this.player != null) {
            return this.player.level();
        }
        if (this.target != null) {
            return this.target.level();
        }
        return null;
    }
}
