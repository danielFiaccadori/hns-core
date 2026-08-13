package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AttackContext;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.dndats.hackersandslashers.datapacks.enums.HitType;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketPerformAttack(int targetId, boolean isPowerAttack, float damageMultiplier, boolean hasExactHitPos, double hitX, double hitY, double hitZ, HitType hitType, double moveDirX, double moveDirY, double moveDirZ) implements CustomPacketPayload {

    public static final Type<C2S_PacketPerformAttack> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "perform_attack"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketPerformAttack> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeVarInt(msg.targetId);
                        buf.writeBoolean(msg.isPowerAttack);
                        buf.writeFloat(msg.damageMultiplier);
                        buf.writeBoolean(msg.hasExactHitPos);
                        buf.writeDouble(msg.hitX);
                        buf.writeDouble(msg.hitY);
                        buf.writeDouble(msg.hitZ);
                        buf.writeUtf(msg.hitType.name());
                        buf.writeDouble(msg.moveDirX);
                        buf.writeDouble(msg.moveDirY);
                        buf.writeDouble(msg.moveDirZ);
                    },
                    (buf) -> new C2S_PacketPerformAttack(buf.readVarInt(), buf.readBoolean(), buf.readFloat(), buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble(), HitType.fromString(buf.readUtf()), buf.readDouble(), buf.readDouble(), buf.readDouble())
            );

    public static void handleData(final C2S_PacketPerformAttack message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            Entity target = player.level().getEntity(message.targetId);

            if (target instanceof LivingEntity victim && victim.isAlive() && !target.isVehicle()) {

                double maxReach = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
                double distanceToTarget = player.distanceTo(target);

                // Validation: Target must be within interaction range + leniency (target width + lag comp)
                if (distanceToTarget > maxReach + target.getBbWidth() + 2.5) {
                    return; 
                }

                float safeDamageMultiplier = net.minecraft.util.Mth.clamp(message.damageMultiplier(), 0.0f, 10.0f);

                AttackContext.setHitboxAttack(true);
                AttackContext.setIsPowerAttack(message.isPowerAttack());
                AttackContext.setPowerMultiplier(safeDamageMultiplier);
                
                AttackContext.setHasExactHitPos(message.hasExactHitPos());
                AttackContext.setHitX(message.hitX());
                AttackContext.setHitY(message.hitY());
                AttackContext.setHitZ(message.hitZ());
                
                AttackContext.setCurrentHitType(message.hitType());
                AttackContext.setMoveDirX(message.moveDirX());
                AttackContext.setMoveDirY(message.moveDirY());
                AttackContext.setMoveDirZ(message.moveDirZ());

                player.attack(target);

                AttackContext.clear();
            }
        }).exceptionally(e -> {
            context.connection().disconnect(Component.literal("HnS Hit Error: " + e.getMessage()));
            return null;
        });
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
