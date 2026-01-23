package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketBroadcastAttackTrail(int durationTicks) implements CustomPacketPayload {

    public static final Type<C2S_PacketBroadcastAttackTrail> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "attack_trail_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketBroadcastAttackTrail> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT,
            C2S_PacketBroadcastAttackTrail::durationTicks,
            C2S_PacketBroadcastAttackTrail::new
    );

    public static void handleData(final C2S_PacketBroadcastAttackTrail message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer attacker = (ServerPlayer) context.player();
            var comboData = attacker.getData(ModDataAttachments.PLAYER_COMBO_DATA);

            comboData.setAttackActive(true, message.durationTicks);
            comboData.syncData(attacker);

            PacketDistributor.sendToPlayersTrackingEntity(attacker, new S2C_PacketSyncAttackVisuals(attacker.getId(), message.durationTicks));
        });
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
