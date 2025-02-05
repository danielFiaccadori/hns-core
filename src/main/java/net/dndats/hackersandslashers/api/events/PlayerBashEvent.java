package net.dndats.hackersandslashers.api.events;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public class PlayerBashEvent extends PlayerEvent implements ICancellableEvent {

    private final Entity target;
    private double knockbackPower;

    public PlayerBashEvent(Player player, Entity target, double knockbackPower) {
        super(player);
        this.target = target;
        this.knockbackPower = knockbackPower;
    }

    public Entity getTarget() {
        return target;
    }

    public double getKnockbackPower() {
        return knockbackPower;
    }

    public void setKnockbackPower(int knockbackPower) {
        this.knockbackPower = knockbackPower;
    }

}
