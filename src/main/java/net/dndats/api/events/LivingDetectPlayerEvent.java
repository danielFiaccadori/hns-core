package net.dndats.api.events;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public class LivingDetectPlayerEvent extends LivingEvent implements ICancellableEvent {

    private final Player target;

    public LivingDetectPlayerEvent(LivingEntity source, Player target) {
        super(source);
        this.target = target;
    }

    public Entity getTarget() {
        return target;
    }

}
