package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.api.assets.VisualEffects;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.assets.particles.critical.type.instance.CritGeneric;
import net.dndats.hackersandslashers.assets.particles.critical.type.providers.CritGenericProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record S2C_PacketSpawnCritParticle(int entityId) implements CustomPacketPayload {

    public static final Type<S2C_PacketSpawnCritParticle> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "spawn_entity_crit_particle"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSpawnCritParticle> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, S2C_PacketSpawnCritParticle message) -> {
                        buffer.writeInt(message.entityId());
                    },
                    (RegistryFriendlyByteBuf buffer) -> new S2C_PacketSpawnCritParticle(buffer.readInt())
            );

    public static void handleData(final S2C_PacketSpawnCritParticle message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClient(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error while trying to process S2C_PacketSpawnCritParticle: " + e.getMessage()));
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClient(S2C_PacketSpawnCritParticle message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (entity != null) {

            VisualEffects.spawnParticles(
                    entity,
                    (thisLevel, ent) -> new CritGeneric(
                            thisLevel,
                            ent.getX(), ent.getY(), ent.getZ(),
                            0, 0, 0,
                            CritGenericProvider.SPRITE_SET,
                            ent
                    )
            );
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
