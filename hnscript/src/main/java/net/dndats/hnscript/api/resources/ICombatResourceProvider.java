package net.dndats.hnscript.api.resources;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/**
 * Polymorphic contract for any custom resource pool exposed to HnScript
 * (via datapack {@code resource { ... }} definitions, {@code @HnsResource}, or {@code HnsScriptingRegisterEvent}).
 */
public interface ICombatResourceProvider {

    /**
     * Returns the canonical unique identifier of this resource (e.g. {@code hackersandslashers:energy}).
     */
    ResourceLocation getId();

    /**
     * Returns optional short aliases resolved cleanly inside scripts (e.g. {@code ["energy", "stamina"]}).
     */
    default List<String> getAliases() {
        return List.of();
    }

    /**
     * Indicates whether this resource is currently active and available for consumption.
     */
    default boolean isEnabled() {
        return true;
    }

    /**
     * Reads the current amount of this resource available on {@code entity}.
     */
    double getCurrent(LivingEntity entity);

    /**
     * Reads the maximum capacity of this resource for {@code entity}.
     */
    double getMax(LivingEntity entity);

    /**
     * Attempts to consume {@code amount} units from {@code entity}.
     */
    boolean tryConsume(LivingEntity entity, double amount, boolean simulate);

    /**
     * Restores up to {@code amount} units to {@code entity}, returning the actual delta restored.
     */
    double restore(LivingEntity entity, double amount);

    /**
     * Sets the resource level directly to {@code value} (clamped cleanly to valid bounds).
     */
    void set(LivingEntity entity, double value);
}
