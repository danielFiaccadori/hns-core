package net.dndats.hackersandslashers.impl.combat.resources;

import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.minecraft.world.entity.LivingEntity;

public final class ResourceTickManager {

    private ResourceTickManager() {
    }

    public static void tickResources(LivingEntity entity) {
        if (entity == null || entity.level() == null || entity.level().isClientSide() || !entity.isAlive()) {
            return;
        }
        for (ICombatResourceProvider provider : CombatResourceRegistry.getAllProviders().values()) {
            if (provider.isEnabled()) {
                provider.regenerateResource(entity);
            }
        }
    }
}
