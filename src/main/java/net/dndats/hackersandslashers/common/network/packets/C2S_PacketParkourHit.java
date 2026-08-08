package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketParkourHit(int entityId, double pushX, double pushY, double pushZ) implements CustomPacketPayload {

    public static final Type<C2S_PacketParkourHit> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "parkour_hit"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketParkourHit> STREAM_CODEC = StreamCodec
            .of((RegistryFriendlyByteBuf buffer, C2S_PacketParkourHit packet) -> {
                buffer.writeInt(packet.entityId());
                buffer.writeDouble(packet.pushX());
                buffer.writeDouble(packet.pushY());
                buffer.writeDouble(packet.pushZ());
            }, (RegistryFriendlyByteBuf buffer) -> {
                int entityId = buffer.readInt();
                double px = buffer.readDouble();
                double py = buffer.readDouble();
                double pz = buffer.readDouble();
                return new C2S_PacketParkourHit(entityId, px, py, pz);
            });

    public static void handleData(final C2S_PacketParkourHit message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                var player = context.player();
                if (player != null && player.level() != null) {
                    Entity targetEntity = player.level().getEntity(message.entityId());
                    if (targetEntity instanceof LivingEntity livingTarget) {
                        // Ensure they are close enough to avoid abuse
                        if (player.distanceToSqr(livingTarget) < 25.0) {
                            livingTarget.setDeltaMovement(
                                    livingTarget.getDeltaMovement().add(message.pushX(), message.pushY(), message.pushZ())
                            );
                            livingTarget.hasImpulse = true;
                            livingTarget.hurtMarked = true;
                            // Optionally play a sound or particle
                        }
                    }
                }
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
