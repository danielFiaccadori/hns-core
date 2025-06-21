package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.api.assets.SoundEffects;
import net.dndats.hackersandslashers.common.data.IsParryingData;
import net.dndats.hackersandslashers.common.network.NetworkHandler;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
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
public record C2S_PacketSetPlayerParry(IsParryingData data) implements CustomPacketPayload {

    public static final Type<C2S_PacketSetPlayerParry> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_set_parry_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketSetPlayerParry> STREAM_CODEC = StreamCodec
            .of((RegistryFriendlyByteBuf buffer, C2S_PacketSetPlayerParry packet) ->
                    buffer.writeNbt(packet.data().serializeNBT(buffer.registryAccess())), (RegistryFriendlyByteBuf buffer) -> {
                IsParryingData data = new IsParryingData();
                data.deserializeNBT(buffer.registryAccess(), Objects.requireNonNull(buffer.readNbt()));
                return new C2S_PacketSetPlayerParry(data);
            });

    public static void handleData(final C2S_PacketSetPlayerParry message, final IPayloadContext context) {
        if (context.flow().isServerbound() && message.data() != null) {
            context.enqueueWork(() -> {
                context.player().getData(ModDataAttachments.IS_PARRYING).deserializeNBT(context.player().registryAccess(),
                        message.data().serializeNBT(context.player().registryAccess()));
                context.player().setData(ModDataAttachments.IS_PARRYING, message.data());
                if (message.data.getIsParrying()) {
                    SoundEffects.playParrySwingSound(context.player());
                    PlayerHelper.addSpeedModifier(context.player(), context.player().getMainHandItem());
                } else {
                    PlayerHelper.removeSpeedModifier(context.player());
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
    private static void handleClientData(C2S_PacketSetPlayerParry message) {
        Player player = Minecraft.getInstance().player;
        if (player != null) {
            var parryingData = player.getData(ModDataAttachments.IS_PARRYING);
            parryingData.deserializeNBT(player.registryAccess(), message.data().serializeNBT(player.registryAccess()));
            player.setData(ModDataAttachments.IS_PARRYING, parryingData);
        }
    }

    @SubscribeEvent
    public static void registerMessage(FMLCommonSetupEvent event) {
        NetworkHandler.addNetworkMessage(
                C2S_PacketSetPlayerParry.TYPE,
                C2S_PacketSetPlayerParry.STREAM_CODEC,
                C2S_PacketSetPlayerParry::handleData
        );
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

}
