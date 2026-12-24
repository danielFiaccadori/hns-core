package net.dndats.hackersandslashers.events;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class HnSWeaponUltimateAttackEvent extends HnSWeaponEvent {
    public HnSWeaponUltimateAttackEvent(Player player, ItemStack weapon) {
        super(player, weapon);
    }
}
