package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.assets.AbstractCriticalHit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

import javax.annotation.Nullable;

public class LivingAttackCriticalEvent extends LivingEvent implements ICancellableEvent {

    private float amount;
    private float multiplier;
    private final LivingEntity target;
    private final float originalAmount;
    private final @Nullable Entity directEntity;
    private final AbstractCriticalHit criticalLogic;

    public LivingAttackCriticalEvent(LivingEntity source, LivingEntity target, float amount, float multiplier, float originalAmount, @Nullable Entity directEntity, AbstractCriticalHit condition) {
        super(source);
        this.amount = amount;
        this.multiplier = multiplier;
        this.target = target;
        this.originalAmount = originalAmount;
        this.directEntity = directEntity;
        this.criticalLogic = condition;
    }

    public LivingAttackCriticalEvent(LivingEntity source, LivingEntity target, float amount, float multiplier, float originalAmount, AbstractCriticalHit condition) {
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

    public void setMultiplier(float multiplier) {
        this.multiplier = multiplier;
    }

    public float getMultiplier() {
        return multiplier;
    }

    public float getAmount() {
        return amount;
    }

}
