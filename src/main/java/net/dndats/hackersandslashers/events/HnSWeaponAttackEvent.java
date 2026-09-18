package net.dndats.hackersandslashers.events;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Fired when a player executes a normal weapon attack (swing).
 */
public class HnSWeaponAttackEvent extends HnSWeaponEvent {
    public HnSWeaponAttackEvent(Player player, ItemStack weapon) {
        super(player, weapon);
    }
}
