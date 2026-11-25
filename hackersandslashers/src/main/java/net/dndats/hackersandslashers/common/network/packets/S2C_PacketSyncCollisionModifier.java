package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager.CollisionModifierType;

public record S2C_PacketSyncCollisionModifier(int targetId, String modifierType, int ticks) implements CustomPacketPayload {

    public static final Type<S2C_PacketSyncCollisionModifier> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_collision_modifier"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncCollisionModifier> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeVarInt(msg.targetId);
                        buf.writeUtf(msg.modifierType);
                        buf.writeVarInt(msg.ticks);
                    },
                    (buf) -> {
                        int targetId = buf.readVarInt();
                        String modifierType = buf.readUtf();
                        int ticks = buf.readVarInt();
                        return new S2C_PacketSyncCollisionModifier(targetId, modifierType, ticks);
                    }
            );

    public static void handleData(final S2C_PacketSyncCollisionModifier message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player != null && player.level() != null) {
                Entity entity = player.level().getEntity(message.targetId);
                if (entity instanceof LivingEntity living) {
                    try {
                        CollisionModifierType modifier = CollisionModifierType.valueOf(message.modifierType);
                        OnHitEffectManager.applyCollisionModifier(living, modifier, message.ticks);
                    } catch (IllegalArgumentException e) {
                        // Invalid type, ignore
                    }
                }
            }
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
