package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketEnergySync(float energyValue) implements CustomPacketPayload {

    public static final Type<C2S_PacketEnergySync> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "energy_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketEnergySync> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT,
            C2S_PacketEnergySync::energyValue,
            C2S_PacketEnergySync::new
    );

    public static void handleData(final C2S_PacketEnergySync message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClientData(message))
                    .exceptionally(e -> {
                        context.connection().disconnect(Component.literal(e.getMessage()));
                        return null;
                    });
        }

        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                Player player = context.player();
                if (player != null) {
                    player.setData(ModDataAttachments.CURRENT_ENERGY, message.energyValue());
                }
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClientData(C2S_PacketEnergySync message) {
        EnergyManager.setClientEnergy(message.energyValue());

        Player player = Minecraft.getInstance().player;
        if (player != null) {
            player.setData(ModDataAttachments.CURRENT_ENERGY, message.energyValue());
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
