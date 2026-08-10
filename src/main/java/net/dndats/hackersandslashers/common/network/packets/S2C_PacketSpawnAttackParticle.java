package net.dndats.hackersandslashers.common.network.packets;
import net.dndats.hackersandslashers.config.ClientConfig;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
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
            context.enqueueWork(() -> handleClient(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error while trying to process S2C_PacketSpawnCritParticle: " + e.getMessage()));
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClient(S2C_PacketSpawnAttackParticle message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        if (ClientConfig.ENABLE_ATTACK_PARTICLES.get()) {
            ParticleOptions particleOptions = message.isCritical() ? ModParticles.ATTACK_SPARK_CRIT_GENERIC.get() : ModParticles.ATTACK_SPARK.get();

            Entity entity = level.getEntity(message.entityId());
            if (entity != null) {

                double dX = message.dirX();
                double dY = message.dirY();
                double dZ = message.dirZ();

                if (entity instanceof LivingEntity) {
                    for (int i = 0; i < Math.clamp(message.damageAmount(), 3, 8); i++) {
                        double spawnX = message.hasExactHitPos() ? message.hitX() : entity.getX();
                        double spawnY = message.hasExactHitPos() ? message.hitY() : entity.getY() + entity.getBbHeight() / 2 + 0.25;
                        double spawnZ = message.hasExactHitPos() ? message.hitZ() : entity.getZ();
                        
                        level.addParticle(
                                particleOptions,
                                spawnX,
                                spawnY,
                                spawnZ,
                                dX, dY, dZ
                        );
                    }
                } else if (entity instanceof Projectile projectile) {
                    for (int i = 0; i < 15; i++) {
                        level.addParticle(
                                particleOptions,
                                projectile.getX(), projectile.getY(), projectile.getZ(),
                                dX, dY, dZ
                        );
                    }
                }
            }
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
