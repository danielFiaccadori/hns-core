package net.dndats.hackersandslashers.events;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Fired when a player executes a power attack (swing).
 */
public class HnSWeaponPowerAttackEvent extends HnSWeaponEvent {
    public HnSWeaponPowerAttackEvent(Player player, ItemStack weapon) {
        super(player, weapon);
    }
}
