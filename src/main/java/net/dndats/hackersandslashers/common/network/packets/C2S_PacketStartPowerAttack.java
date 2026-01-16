package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AttackContext;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketStartPowerAttack() implements CustomPacketPayload {

    public static final Type<C2S_PacketStartPowerAttack> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "start_power_attack"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketStartPowerAttack> STREAM_CODEC =
            StreamCodec.unit(new C2S_PacketStartPowerAttack());

    public static void handleData(final C2S_PacketStartPowerAttack message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            float cost = 10.0f;

            EnergyHelper.tryConsume(player, cost);
        });
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
