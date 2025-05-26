package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.assets.particles.critical.type.instance.CritGeneric;
import net.dndats.hackersandslashers.assets.particles.critical.type.providers.CritGenericProvider;
import net.dndats.hackersandslashers.client.effects.VisualEffects;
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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, bus = EventBusSubscriber.Bus.MOD)
public record PacketSpawnAttackParticle(int entityId, int damageAmount, boolean isCritical) implements CustomPacketPayload {

    public static final Type<PacketSpawnAttackParticle> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "spawn_attack_particle"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PacketSpawnAttackParticle> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, PacketSpawnAttackParticle message) -> {
                        buffer.writeInt(message.entityId());
                        buffer.writeInt(message.damageAmount());
                        buffer.writeBoolean(message.isCritical());
                    },
                    (RegistryFriendlyByteBuf buffer) -> new PacketSpawnAttackParticle(buffer.readInt(), buffer.readInt(), buffer.readBoolean())
            );

    public static void handleData(final PacketSpawnAttackParticle message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClient(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error while trying to process PacketSpawnCritParticle: " + e.getMessage()));
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClient(PacketSpawnAttackParticle message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        ParticleOptions particleOptions = message.isCritical ? ModParticles.ATTACK_SPARK_CRIT_GENERIC.get() : ModParticles.ATTACK_SPARK.get();

        Entity entity = level.getEntity(message.entityId());
        if (entity != null) {

            if (entity instanceof LivingEntity) {
                for (int i = 0; i < message.damageAmount(); i++) {
                    level.addParticle(
                            particleOptions,
                            entity.getX(),
                            entity.getY() + entity.getBbHeight() / 2 + 0.25,
                            entity.getZ(),
                            (level.random.nextDouble() - 0.5) * 0.5,
                            (level.random.nextDouble() - 0.5) * 0.5,
                            (level.random.nextDouble() - 0.5) * 0.5
                    );
                }
            } else if (entity instanceof Projectile projectile) {
                for (int i = 0; i < message.damageAmount(); i++) {
                    level.addParticle(
                            particleOptions,
                            projectile.getX(), projectile.getY(), projectile.getZ(),
                            (level.random.nextDouble() - 0.5) * 0.5,
                            (level.random.nextDouble() - 0.5) * 0.5,
                            (level.random.nextDouble() - 0.5) * 0.5
                    );
                }
            }
        }
    }

    @SubscribeEvent
    public static void register(FMLCommonSetupEvent event) {
        net.dndats.hackersandslashers.common.network.NetworkHandler.addNetworkMessage(
                TYPE,
                STREAM_CODEC,
                PacketSpawnAttackParticle::handleData
        );
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
