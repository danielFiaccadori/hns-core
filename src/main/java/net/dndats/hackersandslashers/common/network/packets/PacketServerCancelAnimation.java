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
public record PacketServerCancelAnimation() implements CustomPacketPayload {

    public static final Type<PacketServerCancelAnimation> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "cancel_server_animation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PacketServerCancelAnimation> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, PacketServerCancelAnimation message) -> {
            }, (RegistryFriendlyByteBuf buffer) -> new PacketServerCancelAnimation());

    public static void handleData(final PacketServerCancelAnimation message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                if (!context.player().level().isClientSide()) {
                    PlayerAnimator.cancelAnimation(context.player().level(), context.player());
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
                PacketServerCancelAnimation.TYPE,
                PacketServerCancelAnimation.STREAM_CODEC,
                PacketServerCancelAnimation::handleData
        );
    }

    @Override
    public @NotNull Type<PacketServerCancelAnimation> type() {
        return TYPE;
    }

}
