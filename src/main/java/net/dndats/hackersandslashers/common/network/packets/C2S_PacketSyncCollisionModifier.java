package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager.CollisionModifierType;

public record C2S_PacketSyncCollisionModifier(String modifierType, int ticks) implements CustomPacketPayload {

    public static final Type<C2S_PacketSyncCollisionModifier> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "c2s_sync_collision_modifier"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketSyncCollisionModifier> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeUtf(msg.modifierType);
                        buf.writeVarInt(msg.ticks);
                    },
                    (buf) -> {
                        String modifierType = buf.readUtf();
                        int ticks = buf.readVarInt();
                        return new C2S_PacketSyncCollisionModifier(modifierType, ticks);
                    }
            );

    public static void handleData(final C2S_PacketSyncCollisionModifier message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player != null) {
                try {
                    CollisionModifierType modifier = CollisionModifierType.valueOf(message.modifierType);
                    OnHitEffectManager.applyCollisionModifier(player, modifier, message.ticks);
                } catch (IllegalArgumentException e) {
                    // Invalid type, ignore
                }
            }
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
