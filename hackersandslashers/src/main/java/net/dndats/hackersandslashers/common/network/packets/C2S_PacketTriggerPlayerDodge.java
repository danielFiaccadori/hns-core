package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.assets.SoundEffects;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.IsDodgingData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hnscript.utils.TickScheduler;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts;

public record C2S_PacketTriggerPlayerDodge(IsDodgingData data, int duration, double forceX, double forceY, double forceZ) implements CustomPacketPayload {

    public static final Type<C2S_PacketTriggerPlayerDodge> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_dodge_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketTriggerPlayerDodge> STREAM_CODEC = StreamCodec
            .of((RegistryFriendlyByteBuf buffer, C2S_PacketTriggerPlayerDodge packet) -> {
                buffer.writeNbt(packet.data().serializeNBT(buffer.registryAccess()));
                buffer.writeInt(packet.duration());
                buffer.writeDouble(packet.forceX());
                buffer.writeDouble(packet.forceY());
                buffer.writeDouble(packet.forceZ());
            }, (RegistryFriendlyByteBuf buffer) -> {
                IsDodgingData data = new IsDodgingData();
                data.deserializeNBT(buffer.registryAccess(), Objects.requireNonNull(buffer.readNbt()));
                int duration = buffer.readInt();
                double fx = buffer.readDouble();
                double fy = buffer.readDouble();
                double fz = buffer.readDouble();
                return new C2S_PacketTriggerPlayerDodge(data, duration, fx, fy, fz);
            });

    public static void handleData(final C2S_PacketTriggerPlayerDodge message, final IPayloadContext context) {
        if (context.flow().isServerbound() && message.data() != null) {
            context.enqueueWork(() -> {
                var player = context.player();

                player.getData(ModDataAttachments.IS_DODGING).deserializeNBT(player.registryAccess(),
                        message.data().serializeNBT(player.registryAccess()));
                player.setData(ModDataAttachments.IS_DODGING, message.data());

                player.setDeltaMovement(message.forceX, message.forceY, message.forceZ);
                player.hasImpulse = true;

                if (message.data.getIsDodging()) {
                    float cost = EnergyCosts.ROLL;
                    if (EnergyHelper.tryConsume(player, cost)) {
                        SoundEffects.playPlayerRollSound(context.player());

                        if (player.level() instanceof ServerLevel serverLevel) {
                            for (int i = 0; i < 10; i++) {
                                double offsetX = (serverLevel.random.nextDouble() - 0.5) * 0.4;
                                double offsetY = (serverLevel.random.nextDouble() - 0.5) * 0.4;
                                double offsetZ = (serverLevel.random.nextDouble() - 0.5) * 0.4;
                                serverLevel.sendParticles(
                                        ModParticles.ACTION_SMOKE.get(),
                                        player.getX() + offsetX, player.getY() + 0.1 + offsetY, player.getZ() + offsetZ,
                                        0,
                                        message.forceX * 0.025,
                                        0.05,
                                        message.forceZ * 0.025,
                                        1.0
                                );
                            }
                        }

                        TickScheduler.schedule(() -> {
                            var liveData = player.getData(ModDataAttachments.IS_DODGING);
                            liveData.setDodging(false);
                            liveData.syncData(player);
                        }, message.duration());
                    } else {
                        var liveData = player.getData(ModDataAttachments.IS_DODGING);
                        liveData.setDodging(false);
                        liveData.syncData(player);
                    }
                }
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });
        }
        if (context.flow().isClientbound() && message.data() != null) {
            context.enqueueWork(() -> handleClientData(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClientData(C2S_PacketTriggerPlayerDodge message) {
        Player player = Minecraft.getInstance().player;
        if (player != null) {
            var dodgingData = player.getData(ModDataAttachments.IS_DODGING);
            dodgingData.deserializeNBT(player.registryAccess(), message.data().serializeNBT(player.registryAccess()));
            player.setData(ModDataAttachments.IS_DODGING, dodgingData);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

}
