package net.dndats.hackersandslashers.events;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Fired when a player executes a grapple attack (swing).
 */
public class HnSWeaponGrappleAttackEvent extends HnSWeaponEvent {
    public HnSWeaponGrappleAttackEvent(Player player, ItemStack weapon) {
        super(player, weapon);
    }
}
