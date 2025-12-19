package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModSounds;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketPlaySwingSound(int entityId, String attackName, float attackHaste) implements CustomPacketPayload {

    public static final Type<C2S_PacketPlaySwingSound> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "play_swing_sound"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketPlaySwingSound> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, C2S_PacketPlaySwingSound message) -> {
                        buffer.writeInt(message.entityId());
                        buffer.writeUtf(message.attackName());
                        buffer.writeFloat(message.attackHaste());
                    },
                    (RegistryFriendlyByteBuf buffer) -> new C2S_PacketPlaySwingSound(
                            buffer.readInt(),
                            buffer.readUtf(),
                            buffer.readFloat()
                    )
            );

    public static void handleData(final C2S_PacketPlaySwingSound message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                var player = context.player();

                SoundEvent soundToPlay = getSoundForAttack(message.attackName());
                float pitch = (player.getRandom().nextFloat() - 0.5f) * 0.1f;

                player.level().playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        soundToPlay,
                        SoundSource.PLAYERS,
                        1.5F,
                        pitch + (float) Mth.lerp(message.attackHaste(), 0.75, 1.25)
                );
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(
                        "Error while processing C2S_PacketPlaySwingSound: " + e.getMessage()
                ));
                return null;
            });
        }
    }

    private static SoundEvent getSoundForAttack(String attackName) {
        String lower = attackName.toLowerCase();


        if (lower.contains("left")) {
            return ModSounds.MEDIUM_LEFTSWING.get();
        } else if (lower.contains("right")) {
            return ModSounds.MEDIUM_RIGHTSWING.get();
        } else if (lower.contains("thrust")) {
            return ModSounds.MEDIUM_THRUST.get();
        }

        return ModSounds.MEDIUM_RIGHTSWING.get();
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}