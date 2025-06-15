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
public record S2C_PacketServerCancelAnimation() implements CustomPacketPayload {

    public static final Type<S2C_PacketServerCancelAnimation> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "cancel_server_animation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketServerCancelAnimation> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, S2C_PacketServerCancelAnimation message) -> {
            }, (RegistryFriendlyByteBuf buffer) -> new S2C_PacketServerCancelAnimation());

    public static void handleData(final S2C_PacketServerCancelAnimation message, final IPayloadContext context) {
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
                S2C_PacketServerCancelAnimation.TYPE,
                S2C_PacketServerCancelAnimation.STREAM_CODEC,
                S2C_PacketServerCancelAnimation::handleData
        );
    }

    @Override
    public @NotNull Type<S2C_PacketServerCancelAnimation> type() {
        return TYPE;
    }

}
