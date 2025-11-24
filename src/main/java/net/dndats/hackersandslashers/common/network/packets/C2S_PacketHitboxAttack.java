package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.manager.DamageManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public record C2S_PacketHitboxAttack(AABB hitbox, float multiplier) implements CustomPacketPayload {

    public static final Type<C2S_PacketHitboxAttack> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "create_hitbox"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketHitboxAttack> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, C2S_PacketHitboxAttack msg) -> {
                        buffer.writeDouble(msg.hitbox().minX);
                        buffer.writeDouble(msg.hitbox().minY);
                        buffer.writeDouble(msg.hitbox().minZ);
                        buffer.writeDouble(msg.hitbox().maxX);
                        buffer.writeDouble(msg.hitbox().maxY);
                        buffer.writeDouble(msg.hitbox().maxZ);

                        buffer.writeFloat(msg.multiplier());
                    },

                    (RegistryFriendlyByteBuf buffer) -> {
                        double minX = buffer.readDouble();
                        double minY = buffer.readDouble();
                        double minZ = buffer.readDouble();
                        double maxX = buffer.readDouble();
                        double maxY = buffer.readDouble();
                        double maxZ = buffer.readDouble();

                        AABB box = new AABB(minX, minY, minZ, maxX, maxY, maxZ);

                        float mult = buffer.readFloat();
                        return new C2S_PacketHitboxAttack(box, mult);
                    }
            );

    public static void handleData(final C2S_PacketHitboxAttack message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                Player player = context.player();
                Level level = player.level();

                List<LivingEntity> victims = level.getEntitiesOfClass(
                        LivingEntity.class, message.hitbox(),
                        e -> e != player
                );

                for (LivingEntity target : victims) {
                    player.attack(target);
                }
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(
                        "Error while processing C2S_PacketPlaySwingSound: " + e.getMessage()
                ));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
