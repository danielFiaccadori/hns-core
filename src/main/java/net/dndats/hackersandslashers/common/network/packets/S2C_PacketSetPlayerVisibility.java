package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.viewport.ClientStealthOMeterEasing;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.data.VisibilityLevelData;
import net.dndats.hackersandslashers.common.network.NetworkHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, bus = EventBusSubscriber.Bus.MOD)
public record S2C_PacketSetPlayerVisibility(VisibilityLevelData data) implements CustomPacketPayload {

    public static final Type<S2C_PacketSetPlayerVisibility> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_visibility_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSetPlayerVisibility> STREAM_CODEC = StreamCodec
            .of((RegistryFriendlyByteBuf buffer, S2C_PacketSetPlayerVisibility packet) ->
                    buffer.writeNbt(packet.data().serializeNBT(buffer.registryAccess())), (RegistryFriendlyByteBuf buffer) -> {
                        S2C_PacketSetPlayerVisibility message = new S2C_PacketSetPlayerVisibility(new VisibilityLevelData());
                        message.data().deserializeNBT(buffer.registryAccess(), Objects.requireNonNull(buffer.readNbt()));
                        return message;
            });

    public static void handleData(final S2C_PacketSetPlayerVisibility message, final IPayloadContext context) {
        if (context.flow().isClientbound() && message.data() != null) {
            context.enqueueWork(() -> {
                context.player().getData(ModDataAttachments.VISIBILITY_LEVEL).deserializeNBT(context.player().registryAccess(),
                    message.data().serializeNBT(context.player().registryAccess()));
                context.player().setData(ModDataAttachments.VISIBILITY_LEVEL, message.data());

                // Setups the easing effect
                ClientStealthOMeterEasing.setTargetVisibility(message.data().getVisibilityLevel());
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });
        }
    }

    @SubscribeEvent
    public static void registerMessage(FMLCommonSetupEvent event) {
        NetworkHandler.addNetworkMessage(
                S2C_PacketSetPlayerVisibility.TYPE,
                S2C_PacketSetPlayerVisibility.STREAM_CODEC,
                S2C_PacketSetPlayerVisibility::handleData
        );
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

}
