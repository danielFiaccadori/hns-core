package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.RemoteAttackManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record S2C_PacketSyncAttackVisuals(int attackerId, int durationTicks, boolean isOffhand) implements CustomPacketPayload {

    public static final Type<S2C_PacketSyncAttackVisuals> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_attack_visuals"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncAttackVisuals> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, S2C_PacketSyncAttackVisuals message) -> {
                        buffer.writeInt(message.attackerId());
                        buffer.writeInt(message.durationTicks());
                        buffer.writeBoolean(message.isOffhand());
                    },
                    (RegistryFriendlyByteBuf buffer) -> new S2C_PacketSyncAttackVisuals(buffer.readInt(), buffer.readInt(), buffer.readBoolean())
            );

    public static void handleData(final S2C_PacketSyncAttackVisuals message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClient(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error while trying to process S2C_PacketSpawnCritParticle: " + e.getMessage()));
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    public static void handleClient(final S2C_PacketSyncAttackVisuals message) {
        Level level = Minecraft.getInstance().level;
        if (level != null) {
            Entity entity = level.getEntity(message.attackerId);
            if (entity instanceof LivingEntity living) {
                RemoteAttackManager.startAttack(message.attackerId, message.durationTicks, message.isOffhand);
            }
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
