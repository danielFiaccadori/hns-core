package net.dndats.hackersandslashers.compat.events;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public class HealingDoneEvent extends PlayerEvent {

    private Float healingAmount;
    private final LivingEntity target;

    public HealingDoneEvent(Float healingAmount, Player source, LivingEntity target) {
        super(source);
        this.healingAmount = healingAmount;
        this.target = target;
    }

    public Float getHealingAmount() {
        return healingAmount;
    }

    public void setHealingAmount(Float healingAmount) {
        this.healingAmount = healingAmount;
    }

    public LivingEntity getTargetEntity() {
        return target;
    }

}
