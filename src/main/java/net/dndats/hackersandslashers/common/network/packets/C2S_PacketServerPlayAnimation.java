package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.animations.PlayerAnimator;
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

@EventBusSubscriber(modid = HackersAndSlashers.MODID, bus = EventBusSubscriber.Bus.MOD)
public record C2S_PacketServerPlayAnimation(String animationName) implements CustomPacketPayload {

    public static final Type<C2S_PacketServerPlayAnimation> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_server_animation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketServerPlayAnimation> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, C2S_PacketServerPlayAnimation message) ->
                    buffer.writeUtf(message.animationName()), (RegistryFriendlyByteBuf buffer) -> new C2S_PacketServerPlayAnimation(buffer.readUtf()));


    public static void handleData(final C2S_PacketServerPlayAnimation message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                if (!context.player().level().isClientSide()) {
                    PlayerAnimator.playAnimation(context.player().level(), context.player(), message.animationName());
                }
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });

        }
    }

    @SubscribeEvent
    public static void registerMessage(FMLCommonSetupEvent event) {
        NetworkHandler.addNetworkMessage(
                C2S_PacketServerPlayAnimation.TYPE,
                C2S_PacketServerPlayAnimation.STREAM_CODEC,
                C2S_PacketServerPlayAnimation::handleData
        );
    }

    @Override
    public @NotNull Type<C2S_PacketServerPlayAnimation> type() {
        return TYPE;
    }


}
