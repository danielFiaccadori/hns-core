package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketPlayAnimationSound(String soundId) implements CustomPacketPayload {

    public static final Type<C2S_PacketPlayAnimationSound> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "play_animation_sound"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketPlayAnimationSound> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, C2S_PacketPlayAnimationSound::soundId,
            C2S_PacketPlayAnimationSound::new
    );

    public static void handleData(final C2S_PacketPlayAnimationSound message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer serverPlayer) {
                    try {
                        ResourceLocation loc = ResourceLocation.parse(message.soundId());
                        SoundEvent soundEvent = BuiltInRegistries.SOUND_EVENT.get(loc);
                        if (soundEvent != null) {
                            serverPlayer.level().playSound(null, serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(), soundEvent, SoundSource.PLAYERS, 1.0f, 1.0f);
                        }
                    } catch (Exception e) {
                        HackersAndSlashers.LOGGER.error("Failed to parse or play animation sound: " + message.soundId(), e);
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
