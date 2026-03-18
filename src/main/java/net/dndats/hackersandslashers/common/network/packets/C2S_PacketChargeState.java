package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketChargeState(boolean isCharging) implements CustomPacketPayload {

    public static final Type<C2S_PacketChargeState> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "charge_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketChargeState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL,
            C2S_PacketChargeState::isCharging,
            C2S_PacketChargeState::new
    );

    public static void handleData(final C2S_PacketChargeState message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer serverPlayer) {
                    serverPlayer.getPersistentData().putBoolean("hns_is_charging", message.isCharging());

                    if (!message.isCharging()) {
                        float finalEnergy = EnergyHelper.getCurrentEnergy(serverPlayer);
                        PacketDistributor.sendToPlayer(serverPlayer, new C2S_PacketEnergySync(finalEnergy));
                    }
                }
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}