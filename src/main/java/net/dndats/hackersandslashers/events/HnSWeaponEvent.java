package net.dndats.hackersandslashers.events;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Base event for all Hackers and Slashers weapon actions.
 */
public abstract class HnSWeaponEvent extends PlayerEvent implements ICancellableEvent {
    private final ItemStack weapon;

    public HnSWeaponEvent(Player player, ItemStack weapon) {
        super(player);
        this.weapon = weapon;
    }

    public ItemStack getWeapon() {
        return weapon;
    }
}
