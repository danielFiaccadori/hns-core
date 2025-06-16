package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.viewport.CameraShake;
import net.dndats.hackersandslashers.common.network.NetworkHandler;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, bus = EventBusSubscriber.Bus.MOD)
public record S2C_PacketUpdateDebuggerData(int mobId, List<Integer> targetIds) implements CustomPacketPayload {

    public static final Type<S2C_PacketUpdateDebuggerData> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "s2c_sync_debugger_data"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketUpdateDebuggerData> STREAM_CODEC =
            StreamCodec.of(
                    (buf, packet) -> {
                        buf.writeVarInt(packet.mobId());
                        buf.writeCollection(packet.targetIds(), FriendlyByteBuf::writeVarInt);
                    },
                    (buf) -> {
                        int mobId = buf.readVarInt();
                        List<Integer> targetIds = buf.readList(FriendlyByteBuf::readVarInt);
                        return new S2C_PacketUpdateDebuggerData(mobId, targetIds);
                    }
            );

    public static void handleData(final S2C_PacketUpdateDebuggerData message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClientData(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });

        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClientData(S2C_PacketUpdateDebuggerData message) {
        if (HackersAndSlashersClient.config != null && HackersAndSlashersClient.config.enable_critical_burst) {
            DebugManager.updateMobTargets(message.mobId(), message.targetIds());
        }
    }

    @SubscribeEvent
    public static void registerMessage(FMLCommonSetupEvent event) {
        NetworkHandler.addNetworkMessage(
                S2C_PacketUpdateDebuggerData.TYPE,
                S2C_PacketUpdateDebuggerData.STREAM_CODEC,
                S2C_PacketUpdateDebuggerData::handleData
        );
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

}
