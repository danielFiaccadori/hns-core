package net.dndats.hackersandslashers.api.events;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public class HealingDoneEvent extends PlayerEvent {

    private Float healingAmount;
    private final LivingEntity targetEntity;

    public HealingDoneEvent(Float healingAmount, Player player, LivingEntity targetEntity) {
        super(player);
        this.healingAmount = healingAmount;
        this.targetEntity = targetEntity;
    }

    public Float getHealingAmount() {
        return healingAmount;
    }

    public void setHealingAmount(Float healingAmount) {
        this.healingAmount = healingAmount;
    }

    public LivingEntity getTargetEntity() {
        return targetEntity;
    }

}
