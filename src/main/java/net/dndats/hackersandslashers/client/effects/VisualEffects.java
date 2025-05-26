package net.dndats.hackersandslashers.client.effects;

import net.dndats.hackersandslashers.assets.particles.EntityAttachedSheetParticle;
import net.dndats.hackersandslashers.common.network.packets.PacketSpawnAttackParticle;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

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
