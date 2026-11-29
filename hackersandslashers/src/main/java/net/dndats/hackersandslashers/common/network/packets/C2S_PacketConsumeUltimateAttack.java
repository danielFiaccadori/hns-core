package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.resources.style.StyleResourceHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketConsumeUltimateAttack(int maxComboSize, boolean isLastAttack) implements CustomPacketPayload {

    public static final Type<C2S_PacketConsumeUltimateAttack> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "consume_ultimate_attack"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketConsumeUltimateAttack> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeInt(msg.maxComboSize);
                        buf.writeBoolean(msg.isLastAttack);
                    },
                    (buf) -> new C2S_PacketConsumeUltimateAttack(buf.readInt(), buf.readBoolean())
            );

    public static void handleData(final C2S_PacketConsumeUltimateAttack message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    // Timed ultimate abilities manage their own duration and Style consumption via AbilityManager.
                    if (AbilityManager.isUltimateActive(player) && AbilityManager.getActiveUltimate(player) == null) {
                        byte currentStyle = StyleResourceHelper.getStylePoints(player);

                        if (message.isLastAttack() || message.maxComboSize() <= 0) {
                            StyleResourceHelper.setStylePoints(player, (byte) 0);
                            AbilityManager.setUltimateState(player, false);
                        } else {
                            int deduction = 100 / message.maxComboSize();
                            int newStyle = Math.max(0, currentStyle - deduction);
                            StyleResourceHelper.setStylePoints(player, (byte) newStyle);

                            if (newStyle == 0) {
                                AbilityManager.setUltimateState(player, false);
                            }
                        }
                    }
                }
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
