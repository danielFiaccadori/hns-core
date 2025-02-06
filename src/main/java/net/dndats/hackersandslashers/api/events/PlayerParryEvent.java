package net.dndats.hackersandslashers.api.events;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public class PlayerParryEvent extends PlayerEvent implements ICancellableEvent {

    private float mitigatedDamage;
    private Entity damagingEntity;
    private float damageReductionPercent;

    public PlayerParryEvent(Player player, float mitigatedDamage, Entity damagingEntity, float damageReductionPercent) {
        super(player);
        this.mitigatedDamage = mitigatedDamage;
        this.damagingEntity = damagingEntity;
        this.damageReductionPercent = damageReductionPercent;
    }

    public void setDamagingEntity(Entity damagingEntity) {
        this.damagingEntity = damagingEntity;
    }

    public float getDamageReductionPercent() {
        return damageReductionPercent;
    }

    public void setDamageReductionPercent(float damageReductionPercent) {
        this.damageReductionPercent = damageReductionPercent;
    }

    public float getMitigatedDamage() {
        return mitigatedDamage;
    }

    public void setMitigatedDamage(float mitigatedDamage) {
        this.mitigatedDamage = mitigatedDamage;
    }

    public Entity getDamagingEntity() {
        return damagingEntity;
    }

    public void setDamageSource(LivingEntity damageSource) {
        this.damagingEntity = damageSource;
    }

}
