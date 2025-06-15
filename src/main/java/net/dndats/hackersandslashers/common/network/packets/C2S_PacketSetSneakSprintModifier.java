package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import org.jetbrains.annotations.NotNull;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, bus = EventBusSubscriber.Bus.MOD)
public record C2S_PacketSetSneakSprintModifier(boolean apply) implements CustomPacketPayload {

    public static final Type<C2S_PacketSetSneakSprintModifier> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "set_sneak_sprint_modifier"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketSetSneakSprintModifier> STREAM_CODEC =
            StreamCodec.of(
                    (buf, packet) -> buf.writeBoolean(packet.apply),
                    buf -> new C2S_PacketSetSneakSprintModifier(buf.readBoolean())
            );

    public static void handleData(C2S_PacketSetSneakSprintModifier message, IPayloadContext context) {
        if (!context.flow().isServerbound()) return;

        context.enqueueWork(() -> {
            Player player = context.player();

            if (message.apply) {
                player.setSprinting(false);
                PlayerHelper.addSneakSprintModifier(player);
            } else {
                PlayerHelper.removeSneakSprintModifier(player);
            }
        });
    }

    @SubscribeEvent
    public static void registerMessage(FMLCommonSetupEvent event) {
        net.dndats.hackersandslashers.common.network.NetworkHandler.addNetworkMessage(
                TYPE,
                STREAM_CODEC,
                C2S_PacketSetSneakSprintModifier::handleData
        );
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
