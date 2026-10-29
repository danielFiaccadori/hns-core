package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;


public record C2S_PacketParkourHit(int entityId, double pushX, double pushY, double pushZ, float cost) implements CustomPacketPayload {

    public static final Type<C2S_PacketParkourHit> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "parkour_hit"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketParkourHit> STREAM_CODEC = StreamCodec
            .of((RegistryFriendlyByteBuf buffer, C2S_PacketParkourHit packet) -> {
                buffer.writeInt(packet.entityId());
                buffer.writeDouble(packet.pushX());
                buffer.writeDouble(packet.pushY());
                buffer.writeDouble(packet.pushZ());
                buffer.writeFloat(packet.cost());
            }, (RegistryFriendlyByteBuf buffer) -> {
                int entityId = buffer.readInt();
                double px = buffer.readDouble();
                double py = buffer.readDouble();
                double pz = buffer.readDouble();
                float cost = buffer.readFloat();
                return new C2S_PacketParkourHit(entityId, px, py, pz, cost);
            });

    public static void handleData(final C2S_PacketParkourHit message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                var player = context.player();
                if (player != null && player.level() != null) {
                    Entity targetEntity = player.level().getEntity(message.entityId());
                    if (targetEntity instanceof LivingEntity livingTarget) {
                        // Ensure they are close enough to avoid abuse
                        if (player.distanceToSqr(livingTarget) < 25.0) {
                            livingTarget.setDeltaMovement(
                                    livingTarget.getDeltaMovement().add(message.pushX(), message.pushY(), message.pushZ())
                            );
                            livingTarget.hasImpulse = true;
                            livingTarget.hurtMarked = true;
                            
                            if (message.cost() == EnergyCosts.KICK_OFF) {
                                livingTarget.addEffect(new MobEffectInstance(ModMobEffects.FLINCH, 20, 0, false, false));
                                livingTarget.stopUsingItem();
                            }
                            // Optionally play a sound or particle
                        }
                    }
                    if (message.cost() > 0) {
                        EnergyHelper.consumeAdditionalEnergy((ServerPlayer) player, message.cost());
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
