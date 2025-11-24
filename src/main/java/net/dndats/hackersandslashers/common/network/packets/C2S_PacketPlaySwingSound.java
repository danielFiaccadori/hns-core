package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.api.registry.DynamicSoundRegistry;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModSounds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

public record C2S_PacketPlaySwingSound(int entityId) implements CustomPacketPayload {

    public static final Type<C2S_PacketPlaySwingSound> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "play_swing_sound"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketPlaySwingSound> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, C2S_PacketPlaySwingSound message) -> {
                        buffer.writeInt(message.entityId());
                    },
                    (RegistryFriendlyByteBuf buffer) -> new C2S_PacketPlaySwingSound(buffer.readInt())
            );

    public static void handleData(final C2S_PacketPlaySwingSound message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                var player = context.player();

                player.level().playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        SoundEvents.PLAYER_ATTACK_SWEEP,
                        SoundSource.PLAYERS,
                        1.0F,
                        1.0F
                );
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(
                        "Error while processing C2S_PacketPlaySwingSound: " + e.getMessage()
                ));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
