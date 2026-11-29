package net.dndats.hnscript.network;

import net.dndats.hnscript.HnScriptMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Clientbound packet used to play a script sound strictly locally on a single player's client
 * (e.g., {@code playSound for self} triggered during server-side execution).
 */
public record S2C_PacketPlaySound(int anchorEntityId, String soundId, float volume, float pitch) implements CustomPacketPayload {

    public static final Type<S2C_PacketPlaySound> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "play_sound_s2c"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketPlaySound> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            S2C_PacketPlaySound::anchorEntityId,
            ByteBufCodecs.STRING_UTF8,
            S2C_PacketPlaySound::soundId,
            ByteBufCodecs.FLOAT,
            S2C_PacketPlaySound::volume,
            ByteBufCodecs.FLOAT,
            S2C_PacketPlaySound::pitch,
            S2C_PacketPlaySound::new
    );

    public static void handleData(final S2C_PacketPlaySound message, final IPayloadContext context) {
        if (context.flow().isClientbound() && message != null) {
            context.enqueueWork(() -> HnsClientPlaySoundBridge.applyOnClient(message));
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * Client-side consumer bridge populated on {@code Dist.CLIENT} so server classloading stays isolated.
     */
    public static final class HnsClientPlaySoundBridge {
        private static volatile Consumer<S2C_PacketPlaySound> handler;

        private HnsClientPlaySoundBridge() {
        }

        public static void register(@Nullable Consumer<S2C_PacketPlaySound> clientHandler) {
            handler = clientHandler;
        }

        static void applyOnClient(S2C_PacketPlaySound message) {
            Consumer<S2C_PacketPlaySound> active = handler;
            if (active != null && message != null) {
                active.accept(message);
            }
        }
    }
}
