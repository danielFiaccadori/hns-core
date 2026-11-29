package net.dndats.hnscript.network;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

/**
 * Serverbound packet triggered when a client plays a script-driven sound with {@code ALL} audience,
 * rebroadcasting playback from the server to nearby players.
 */
public record C2S_PacketPlaySound(String soundId, float volume, float pitch) implements CustomPacketPayload {

    public static final Type<C2S_PacketPlaySound> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "play_sound_c2s"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketPlaySound> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8,
            C2S_PacketPlaySound::soundId,
            ByteBufCodecs.FLOAT,
            C2S_PacketPlaySound::volume,
            ByteBufCodecs.FLOAT,
            C2S_PacketPlaySound::pitch,
            C2S_PacketPlaySound::new
    );

    public static void handleData(final C2S_PacketPlaySound message, final IPayloadContext context) {
        if (!context.flow().isServerbound()) {
            return;
        }
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player == null || message.soundId() == null || message.soundId().isBlank()) {
                return;
            }
            ResourceLocation soundLoc = HnsSoundHelper.resolveAndRegisterSound(message.soundId(), null, null);
            if (soundLoc == null) {
                return;
            }
            SoundEvent soundEvent = SoundEvent.createVariableRangeEvent(soundLoc);
            float safeVolume = Mth.clamp(message.volume(), 0.0f, 2.0f);
            float safePitch = Mth.clamp(message.pitch(), 0.0f, 2.0f);

            player.level().playSound(
                    player,
                    player.getX(), player.getY(), player.getZ(),
                    soundEvent,
                    SoundSource.PLAYERS,
                    safeVolume,
                    safePitch
            );
        }).exceptionally(e -> {
            context.connection().disconnect(Component.literal(e.getMessage()));
            return null;
        });
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
