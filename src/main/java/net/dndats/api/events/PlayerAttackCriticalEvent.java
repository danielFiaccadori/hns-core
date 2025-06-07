package net.dndats.api.events;

import net.dndats.api.assets.AbstractCriticalHit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import javax.annotation.Nullable;

public class PlayerAttackCriticalEvent extends PlayerEvent implements ICancellableEvent {

    private float amount;
    private final float multiplier;
    private final LivingEntity target;
    private final float originalAmount;
    private final @Nullable Entity directEntity;
    private final AbstractCriticalHit criticalLogic;

    public PlayerAttackCriticalEvent(Player source, LivingEntity target, float amount, float multiplier, float originalAmount, @Nullable Entity directEntity, AbstractCriticalHit condition) {
        super(source);
        this.amount = amount;
        this.multiplier = multiplier;
        this.target = target;
        this.originalAmount = originalAmount;
        this.directEntity = directEntity;
        this.criticalLogic = condition;
    }

    public PlayerAttackCriticalEvent(Player source, LivingEntity target, float amount, float multiplier, float originalAmount, AbstractCriticalHit condition) {
        super(source);
        this.amount = amount;
        this.multiplier = multiplier;
        this.target = target;
        this.originalAmount = originalAmount;
        this.directEntity = null;
        this.criticalLogic = condition;
    }

    public LivingEntity getTarget() {
        return target;
    }

    public boolean isRanged() {
        return directEntity != null;
    }

    @Nullable
    public Entity getDirectEntity() {
        return directEntity;
    }


    public AbstractCriticalHit getCriticalLogic() {
        return criticalLogic;
    }

    public float getOriginalAmount() {
        return originalAmount;
    }

    public void setAmount(float amount) {
        this.amount = amount;
    }

    public float getMultiplier() {
        return multiplier;
    }

    public float getAmount() {
        return amount;
    }

}
