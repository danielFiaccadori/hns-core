package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.viewport.DamageIndicatorRenderer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record S2C_PacketSpawnDamageNumber(float damage, boolean isCrit, double x, double y, double z) implements CustomPacketPayload {

    public static final Type<S2C_PacketSpawnDamageNumber> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "spawn_damage_number"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSpawnDamageNumber> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, S2C_PacketSpawnDamageNumber message) -> {
                        buffer.writeFloat(message.damage());
                        buffer.writeBoolean(message.isCrit());
                        buffer.writeDouble(message.x());
                        buffer.writeDouble(message.y());
                        buffer.writeDouble(message.z());
                    },
                    (RegistryFriendlyByteBuf buffer) -> new S2C_PacketSpawnDamageNumber(buffer.readFloat(), buffer.readBoolean(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble())
            );

    public static void handleData(final S2C_PacketSpawnDamageNumber message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClient(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error while trying to process S2C_PacketSpawnDamageNumber: " + e.getMessage()));
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClient(S2C_PacketSpawnDamageNumber message) {
        DamageIndicatorRenderer.addIndicator(
                message.damage,
                message.isCrit,
                new Vec3(message.x, message.y, message.z)
        );
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
