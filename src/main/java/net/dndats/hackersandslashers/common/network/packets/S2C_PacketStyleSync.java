package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.ultimate.UltimateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import net.minecraft.sounds.SoundEvents;


public record S2C_PacketStyleSync(byte stylePoints) implements CustomPacketPayload {

    public static final Type<S2C_PacketStyleSync> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "style_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketStyleSync> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE,
            S2C_PacketStyleSync::stylePoints,
            S2C_PacketStyleSync::new
    );

    public static void handleData(final S2C_PacketStyleSync message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClientData(message))
                    .exceptionally(e -> {
                        context.connection().disconnect(Component.literal(e.getMessage()));
                        return null;
                    });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClientData(S2C_PacketStyleSync message) {
        Player player = Minecraft.getInstance().player;
        byte oldPoints = player != null ? UltimateManager.getStylePoints(player) : 0;

        UltimateManager.setClientStylePoints(message.stylePoints());

        if (player != null) {
            player.setData(ModDataAttachments.STYLE_POINTS, message.stylePoints());
            
            if (message.stylePoints() >= 100 && oldPoints < 100) {
                player.playSound(SoundEvents.AMETHYST_BLOCK_FALL, 2.0f, 0.5f);
            }
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
