package net.dndats.hackersandslashers.common.network.packets;
import net.dndats.hackersandslashers.config.ClientConfig;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record S2C_PacketSpawnAttackParticle(int entityId, int damageAmount, boolean isCritical, double dirX, double dirY, double dirZ, boolean hasExactHitPos, double hitX, double hitY, double hitZ) implements CustomPacketPayload {

    public static final Type<S2C_PacketSpawnAttackParticle> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "spawn_attack_particle"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSpawnAttackParticle> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, S2C_PacketSpawnAttackParticle message) -> {
                        buffer.writeInt(message.entityId());
                        buffer.writeInt(message.damageAmount());
                        buffer.writeBoolean(message.isCritical());
                        buffer.writeDouble(message.dirX());
                        buffer.writeDouble(message.dirY());
                        buffer.writeDouble(message.dirZ());
                        buffer.writeBoolean(message.hasExactHitPos());
                        buffer.writeDouble(message.hitX());
                        buffer.writeDouble(message.hitY());
                        buffer.writeDouble(message.hitZ());
                    },
                    (RegistryFriendlyByteBuf buffer) -> new S2C_PacketSpawnAttackParticle(buffer.readInt(),
                            buffer.readInt(), buffer.readBoolean(),  buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
                            buffer.readBoolean(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble())
            );

    public static void handleData(final S2C_PacketSpawnAttackParticle message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> net.dndats.hackersandslashers.client.network.ClientPayloadHandler.handle(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error while trying to process S2C_PacketSpawnCritParticle: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
