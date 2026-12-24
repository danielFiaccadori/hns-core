package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import net.minecraft.network.codec.ByteBufCodecs;

public record C2S_PacketStartPowerAttack(float remainingCost) implements CustomPacketPayload {

    public static final Type<C2S_PacketStartPowerAttack> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "start_power_attack"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketStartPowerAttack> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT, C2S_PacketStartPowerAttack::remainingCost,
                    C2S_PacketStartPowerAttack::new
            );

    public static void handleData(final C2S_PacketStartPowerAttack message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            if (message.remainingCost() > 0) {
                EnergyHelper.consumeAdditionalEnergy(player, message.remainingCost());
            }
        });
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
