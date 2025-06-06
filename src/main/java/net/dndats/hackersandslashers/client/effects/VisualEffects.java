package net.dndats.hackersandslashers.client.effects;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.world.entity.Entity;

import java.util.function.BiFunction;

public class VisualEffects {

    /**
     * These methods are responsible to call particle effects easier.
     */

    public static <T extends TextureSheetParticle> void spawnParticles(
            Entity entity,
            BiFunction<ClientLevel, Entity, T> particleFactory
    ) {
        if (entity == null || !entity.level().isClientSide()) return;
        ClientLevel level = (ClientLevel) entity.level();

        T particle = particleFactory.apply(level, entity);

        Minecraft.getInstance().particleEngine.add(particle);
    }

}
