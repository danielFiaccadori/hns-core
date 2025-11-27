package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AttackBoundingBox;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public record C2S_PacketHitboxAttack(
        Vec3 center,
        float width,
        float height,
        float depth,
        float yRot,
        float xRot
) implements CustomPacketPayload {

    public static final Type<C2S_PacketHitboxAttack> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "hitbox_attack"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketHitboxAttack> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, C2S_PacketHitboxAttack msg) -> {
                        buffer.writeDouble(msg.center.x);
                        buffer.writeDouble(msg.center.y);
                        buffer.writeDouble(msg.center.z);

                        buffer.writeFloat(msg.width);
                        buffer.writeFloat(msg.height);
                        buffer.writeFloat(msg.depth);

                        buffer.writeFloat(msg.yRot);
                        buffer.writeFloat(msg.xRot);
                    },

                    (RegistryFriendlyByteBuf buffer) -> {
                        double x = buffer.readDouble();
                        double y = buffer.readDouble();
                        double z = buffer.readDouble();
                        Vec3 center = new Vec3(x, y, z);

                        float w = buffer.readFloat();
                        float h = buffer.readFloat();
                        float d = buffer.readFloat();

                        float yRot = buffer.readFloat();
                        float xRot = buffer.readFloat();

                        return new C2S_PacketHitboxAttack(center, w, h, d, yRot, xRot);
                    }
            );

    public static void handleData(final C2S_PacketHitboxAttack message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            Level level = player.level();

            if (message.center().distanceToSqr(player.position()) > 64.0) {
                HackersAndSlashers.LOGGER.warn("{} tried to attack from too far!", player.getName().getString());
                return;
            }

            AttackBoundingBox attackBox = new AttackBoundingBox(
                    message.center(),
                    message.width(),
                    message.height(),
                    message.depth(),
                    message.yRot(),
                    message.xRot()
            );

            double searchRadius = Math.max(message.width(), Math.max(message.height(), message.depth())) + 2.0;

            List<LivingEntity> candidates = level.getEntitiesOfClass(
                    LivingEntity.class,
                    player.getBoundingBox().inflate(searchRadius),
                    e -> e != player && e.isAlive() && !e.isSpectator()
            );

            List<LivingEntity> hitVictims = new ArrayList<>();

            for (LivingEntity candidate : candidates) {
                AttackBoundingBox targetBox = new AttackBoundingBox(candidate.getBoundingBox());

                if (attackBox.intersects(targetBox)) {
                    hitVictims.add(candidate);
                }
            }

            if (!hitVictims.isEmpty()) {
                for (LivingEntity target : hitVictims) {
                    player.attack(target);
                };
            }
        }).exceptionally(e -> {
            context.connection().disconnect(Component.literal("HnS Packet Error: " + e.getMessage()));
            return null;
        });
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
