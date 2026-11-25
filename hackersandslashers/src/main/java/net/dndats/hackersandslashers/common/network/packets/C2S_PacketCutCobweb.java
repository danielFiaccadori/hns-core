package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

/**
 * Client-to-server packet sent when a weapon collision capsule cuts through a cobweb block.
 * Validates distance and block tags before executing block destruction on the server.
 */
public record C2S_PacketCutCobweb(BlockPos pos, boolean isOffhand) implements CustomPacketPayload {

    public static final Type<C2S_PacketCutCobweb> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "cut_cobweb"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketCutCobweb> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeBlockPos(msg.pos());
                        buf.writeBoolean(msg.isOffhand());
                    },
                    (buf) -> new C2S_PacketCutCobweb(buf.readBlockPos(), buf.readBoolean())
            );

    public static void handleData(final C2S_PacketCutCobweb message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            ServerLevel level = player.serverLevel();

            if (player.distanceToSqr(message.pos().getX() + 0.5, message.pos().getY() + 0.5, message.pos().getZ() + 0.5) > 64.0) {
                return;
            }

            BlockState state = level.getBlockState(message.pos());
            if (state.is(Blocks.COBWEB)) {
                if (player.isCreative()) {
                    level.destroyBlock(message.pos(), false);
                } else {
                    player.gameMode.destroyBlock(message.pos());
                }
            }
        }).exceptionally(e -> {
            context.connection().disconnect(Component.literal("HnS Cut Cobweb Error: " + e.getMessage()));
            return null;
        });
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
