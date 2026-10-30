package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.afterimage.AfterimageManager;
import net.dndats.hackersandslashers.common.data.IsInvulnerableData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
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
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

public record C2S_PacketSetInvulnerable(IsInvulnerableData data, int duration) implements CustomPacketPayload {

    public static final Type<C2S_PacketSetInvulnerable> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_invulnerable_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketSetInvulnerable> STREAM_CODEC = StreamCodec
            .of((RegistryFriendlyByteBuf buffer, C2S_PacketSetInvulnerable packet) -> {
                buffer.writeNbt(packet.data().serializeNBT(buffer.registryAccess()));
                buffer.writeInt(packet.duration());
            }, (RegistryFriendlyByteBuf buffer) -> {
                IsInvulnerableData data = new IsInvulnerableData();
                data.deserializeNBT(buffer.registryAccess(), Objects.requireNonNull(buffer.readNbt()));
                int duration = buffer.readInt();
                return new C2S_PacketSetInvulnerable(data, duration);
            });

    public static void handleData(final C2S_PacketSetInvulnerable message, final IPayloadContext context) {
        if (context.flow().isServerbound() && message.data() != null) {
            context.enqueueWork(() -> {
                var player = context.player();

                player.getData(ModDataAttachments.IS_INVULNERABLE).deserializeNBT(player.registryAccess(),
                        message.data().serializeNBT(player.registryAccess()));
                player.setData(ModDataAttachments.IS_INVULNERABLE, message.data());

                if (message.data.getIsInvulnerable()) {
                    if (message.duration() > 0) {
                        TickScheduler.schedule(() -> {
                            var liveData = player.getData(ModDataAttachments.IS_INVULNERABLE);
                            liveData.setInvulnerable(false);
                            liveData.syncData(player);
                        }, message.duration());
                    }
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
    private static void handleClientData(C2S_PacketSetInvulnerable message) {
        Player player = Minecraft.getInstance().player;
        if (player != null) {
            var invulnerableData = player.getData(ModDataAttachments.IS_INVULNERABLE);
            invulnerableData.deserializeNBT(player.registryAccess(), message.data().serializeNBT(player.registryAccess()));
            player.setData(ModDataAttachments.IS_INVULNERABLE, invulnerableData);
            if (!message.data().getIsInvulnerable()) {
                AfterimageManager.stopTracking(player);
            }
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
