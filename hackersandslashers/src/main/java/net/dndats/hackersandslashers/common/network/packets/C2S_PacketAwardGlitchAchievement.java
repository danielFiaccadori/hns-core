package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import net.minecraft.advancements.AdvancementHolder;

public record C2S_PacketAwardGlitchAchievement() implements CustomPacketPayload {

    public static final Type<C2S_PacketAwardGlitchAchievement> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "award_glitches_n_slashers"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketAwardGlitchAchievement> STREAM_CODEC = StreamCodec.unit(new C2S_PacketAwardGlitchAchievement());

    public static void handleData(final C2S_PacketAwardGlitchAchievement message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer serverPlayer) {
                    AdvancementHolder advancement = serverPlayer.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "glitches_n_slashers"));
                    if (advancement != null) {
                        for (String criterion : serverPlayer.getAdvancements().getOrStartProgress(advancement).getRemainingCriteria()) {
                            serverPlayer.getAdvancements().award(advancement, criterion);
                        }
                    }
                }
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
