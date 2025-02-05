package net.dndats.hackersandslashers.api.events;

import net.dndats.hackersandslashers.api.interfaces.ICriticalLogic;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

import javax.annotation.Nullable;

public class DealCriticalHitEvent extends LivingEvent implements ICancellableEvent {

    private final float amount;
    private final float multiplier;
    private float originalAmount;
    private final @Nullable Entity directEntity;
    private final ICriticalLogic criticalLogic;

    public DealCriticalHitEvent(LivingEntity entity, float amount, float multiplier, float originalAmount, @Nullable Entity directEntity, ICriticalLogic condition) {
        super(entity);
        this.amount = amount;
        this.multiplier = multiplier;
        this.originalAmount = originalAmount;
        this.directEntity = directEntity;
        this.criticalLogic = condition;
    }

    public DealCriticalHitEvent(LivingEntity entity, float amount, float multiplier, float originalAmount, ICriticalLogic condition) {
        super(entity);
        this.amount = amount;
        this.multiplier = multiplier;
        this.originalAmount = originalAmount;
        this.directEntity = null;
        this.criticalLogic = condition;
    }

    public boolean isRanged() {
        return directEntity != null;
    }

    @Nullable
    public Entity getDirectEntity() {
        return directEntity;
    }


    public ICriticalLogic getCriticalLogic() {
        return criticalLogic;
    }

    public float getOriginalAmount() {
        return originalAmount;
    }

    public void setOriginalAmount(float originalAmount) {
        this.originalAmount = originalAmount;
    }

    public float getMultiplier() {
        return multiplier;
    }

    public float getAmount() {
        return amount;
    }

}
