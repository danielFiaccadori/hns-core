package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.api.assets.SoundEffects;
import net.dndats.hackersandslashers.common.data.IsBashingData;
import net.dndats.hackersandslashers.common.network.NetworkHandler;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.TickScheduler;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, bus = EventBusSubscriber.Bus.MOD)
public record C2S_PacketTriggerPlayerBash(IsBashingData data, int duration) implements CustomPacketPayload {

    public static final Type<C2S_PacketTriggerPlayerBash> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_bash_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketTriggerPlayerBash> STREAM_CODEC = StreamCodec
            .of((RegistryFriendlyByteBuf buffer, C2S_PacketTriggerPlayerBash packet) -> {
                buffer.writeNbt(packet.data().serializeNBT(buffer.registryAccess()));
                buffer.writeInt(packet.duration());
            }, (RegistryFriendlyByteBuf buffer) -> {
                IsBashingData data = new IsBashingData();
                data.deserializeNBT(buffer.registryAccess(), Objects.requireNonNull(buffer.readNbt()));
                int duration = buffer.readInt();
                return new C2S_PacketTriggerPlayerBash(data, duration);
            });

    public static void handleData(final C2S_PacketTriggerPlayerBash message, final IPayloadContext context) {
        if (context.flow().isServerbound() && message.data() != null) {
            context.enqueueWork(() -> {
                context.player().getData(ModDataAttachments.IS_BASHING ).deserializeNBT(context.player().registryAccess(),
                        message.data().serializeNBT(context.player().registryAccess()));
                context.player().setData(ModDataAttachments.IS_BASHING, message.data());
                if (message.data.isBashing()) {
                    SoundEffects.playBashSwingSound(context.player());
                    TickScheduler.schedule(() -> {
                        PlayerHelper.removeSpeedModifier(context.player());
                        Objects.requireNonNull(context.player().setData(ModDataAttachments.IS_BASHING, message.data())).setBashing(false);
                        context.player().getData(ModDataAttachments.IS_BASHING).syncData(context.player());
                    }, message.duration());
                }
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
    private static void handleClientData(C2S_PacketTriggerPlayerBash message) {
        Player player = Minecraft.getInstance().player;
        if (player != null) {
            var bashingData = player.getData(ModDataAttachments.IS_BASHING);
            bashingData.deserializeNBT(player.registryAccess(), message.data().serializeNBT(player.registryAccess()));
            player.setData(ModDataAttachments.IS_BASHING, bashingData);
        }
    }

    @SubscribeEvent
    public static void registerMessage(FMLCommonSetupEvent event) {
        NetworkHandler.addNetworkMessage(
                C2S_PacketTriggerPlayerBash.TYPE,
                C2S_PacketTriggerPlayerBash.STREAM_CODEC,
                C2S_PacketTriggerPlayerBash::handleData
        );
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

}
