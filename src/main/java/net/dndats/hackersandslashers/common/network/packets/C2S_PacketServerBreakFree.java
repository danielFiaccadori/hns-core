package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.api.assets.SoundEffects;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.mechanics.bash.BashManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public record C2S_PacketServerBreakFree() implements CustomPacketPayload {

    public static final Type<C2S_PacketServerBreakFree> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "server_break_free"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketServerBreakFree> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, C2S_PacketServerBreakFree message) -> {
            }, (RegistryFriendlyByteBuf buffer) -> new C2S_PacketServerBreakFree());

    public static void handleData(final C2S_PacketServerBreakFree message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                float cost = (float) context.player().getAttributeValue(ModAttributes.MAX_ENERGY) / 2;

                if (EnergyHelper.tryConsume(context.player(), cost)) {
                    Player player = context.player();
                    SoundEffects.playBreakFreeSound(player);
                    player.removeEffect(ModMobEffects.STAGGER);
                }

            }).exceptionally(e -> {
                context.connection().disconnect(net.minecraft.network.chat.Component.literal(e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
