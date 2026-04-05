package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker; // <-- Import novo aqui!
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketBroadcastAttackTrail(
        int durationTicks,
        int delayTicks,
        boolean isOffhand,
        BladeTracker.SwingDirection swingDirection,
        BladeTracker.AttackShape attackShape
) implements CustomPacketPayload {

    public static final Type<C2S_PacketBroadcastAttackTrail> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "attack_trail_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketBroadcastAttackTrail> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, C2S_PacketBroadcastAttackTrail message) -> {
                buffer.writeInt(message.durationTicks());
                buffer.writeInt(message.delayTicks());
                buffer.writeBoolean(message.isOffhand());
                buffer.writeEnum(message.swingDirection());
                buffer.writeEnum(message.attackShape());
            }, (RegistryFriendlyByteBuf buffer) -> new C2S_PacketBroadcastAttackTrail(
                    buffer.readInt(),
                    buffer.readInt(),
                    buffer.readBoolean(),
                    buffer.readEnum(BladeTracker.SwingDirection.class),
                    buffer.readEnum(BladeTracker.AttackShape.class)
            ));

    public static void handleData(final C2S_PacketBroadcastAttackTrail message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer attacker = (ServerPlayer) context.player();
            var comboData = attacker.getData(ModDataAttachments.PLAYER_COMBO_DATA);

            comboData.setAttackActive(true, message.durationTicks());
            comboData.syncData(attacker);

            PacketDistributor.sendToPlayersTrackingEntity(attacker, new S2C_PacketSyncAttackVisuals(
                    attacker.getId(),
                    message.durationTicks(),
                    message.delayTicks(),
                    message.isOffhand(),
                    message.swingDirection(),
                    message.attackShape()
            ));
        });
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}