package net.dndats.hnscript.api.resources;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

public interface ICombatResourceProvider {

    ResourceLocation getId();

    default List<String> getAliases() {
        return List.of();
    }

    default boolean isEnabled() {
        return true;
    }

    double getCurrent(LivingEntity entity);

    double getMax(LivingEntity entity);

    boolean tryConsume(LivingEntity entity, double amount, boolean simulate);

    double restore(LivingEntity entity, double amount);

    void set(LivingEntity entity, double value);
}
