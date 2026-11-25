package net.dndats.hackersandslashers.assets;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

public abstract class AbstractCriticalHit {

    public abstract boolean canBeApplied(Entity source, LivingEntity target);

    public float getAdditionalModifiers(LivingIncomingDamageEvent event) {
        return 0;
    }

    public void applyOnHitFunction(LivingIncomingDamageEvent event) {

    }

    public abstract boolean isActive();

}
