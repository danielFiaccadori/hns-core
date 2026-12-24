package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.PlayerComboData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

public record C2S_PacketPlayerComboData(PlayerComboData data) implements CustomPacketPayload {

    public static final Type<C2S_PacketPlayerComboData> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_combo_data_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketPlayerComboData> STREAM_CODEC = StreamCodec
            .of((RegistryFriendlyByteBuf buffer, C2S_PacketPlayerComboData packet) -> {
                buffer.writeNbt(packet.data().serializeNBT(buffer.registryAccess()));
            }, (RegistryFriendlyByteBuf buffer) -> {
                PlayerComboData data = new PlayerComboData();
                data.deserializeNBT(buffer.registryAccess(), Objects.requireNonNull(buffer.readNbt()));
                return new C2S_PacketPlayerComboData(data);
            });

    public static void handleData(final C2S_PacketPlayerComboData message, final IPayloadContext context) {
        if (context.flow().isServerbound() && message.data() != null) {
            context.enqueueWork(() -> {
                context.player().getData(ModDataAttachments.PLAYER_COMBO_DATA).deserializeNBT(context.player().registryAccess(),
                        message.data().serializeNBT(context.player().registryAccess()));
                context.player().setData(ModDataAttachments.PLAYER_COMBO_DATA, message.data());
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });
        }
        if (context.flow().isClientbound() && message.data() != null) {
            context.enqueueWork(() -> handleClientData(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClientData(C2S_PacketPlayerComboData message) {
        Player player = Minecraft.getInstance().player;
        if (player != null) {
            var comboData = player.getData(ModDataAttachments.PLAYER_COMBO_DATA);
            comboData.deserializeNBT(player.registryAccess(), message.data().serializeNBT(player.registryAccess()));
            player.setData(ModDataAttachments.PLAYER_COMBO_DATA, comboData);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

}
