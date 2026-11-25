package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.extras.rework.groundslam.GroundSlamManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

/**
 * Client-to-server packet requesting a ground slam terrain distortion effect.
 * Sent when an OVERHEAD attack hits the ground.
 */
public record C2S_PacketTriggerGroundSlam(BlockPos pos) implements CustomPacketPayload {

    public static final Type<C2S_PacketTriggerGroundSlam> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "trigger_ground_slam"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketTriggerGroundSlam> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> buf.writeBlockPos(msg.pos()),
                    (buf) -> new C2S_PacketTriggerGroundSlam(buf.readBlockPos())
            );

    public static void handleData(final C2S_PacketTriggerGroundSlam message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            ServerLevel level = player.serverLevel();

            // Validation: Prevent client from triggering effects far away
            if (player.distanceToSqr(message.pos().getX(), message.pos().getY(), message.pos().getZ()) > 100.0) {
                return;
            }

            GroundSlamManager.triggerSlamEffect(level, message.pos());

        }).exceptionally(e -> {
            context.connection().disconnect(Component.literal("HnS Ground Slam Error: " + e.getMessage()));
            return null;
        });
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
