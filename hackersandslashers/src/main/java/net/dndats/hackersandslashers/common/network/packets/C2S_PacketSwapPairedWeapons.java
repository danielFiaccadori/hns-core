package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.manager.SynergyManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2S_PacketSwapPairedWeapons() implements CustomPacketPayload {

    public static final Type<C2S_PacketSwapPairedWeapons> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "c2s_swap_paired_weapons"));

    public static final StreamCodec<FriendlyByteBuf, C2S_PacketSwapPairedWeapons> STREAM_CODEC =
            StreamCodec.unit(new C2S_PacketSwapPairedWeapons());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleData(final C2S_PacketSwapPairedWeapons data, final IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                var comboData = player.getData(ModDataAttachments.PLAYER_COMBO_DATA);
                if (comboData != null && comboData.isAttackActive()) {
                    return;
                }
                SynergyManager.swapHands(player);
            }
        });
    }
}
