package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.api.assets.VisualEffects;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.assets.particles.effects.stun.instance.StaggerIndicator;
import net.dndats.hackersandslashers.assets.particles.effects.stun.providers.StaggerIndicatorProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;


public record S2C_PacketSpawnStaggerParticle(int entityId, int duration) implements CustomPacketPayload {

    public static final Type<S2C_PacketSpawnStaggerParticle> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "spawn_entity_stagger_particle"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSpawnStaggerParticle> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, S2C_PacketSpawnStaggerParticle message) -> {
                        buffer.writeInt(message.entityId());
                        buffer.writeInt(message.duration());
                    },
                    (RegistryFriendlyByteBuf buffer) -> new S2C_PacketSpawnStaggerParticle(buffer.readInt(), buffer.readInt())
            );

    public static void handleData(final S2C_PacketSpawnStaggerParticle message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClient(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error while trying to process S2C_PacketSpawnStaggerParticle: " + e.getMessage()));
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClient(S2C_PacketSpawnStaggerParticle message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (entity instanceof LivingEntity livingEntity) {
            livingEntity.addEffect(new MobEffectInstance(net.dndats.hackersandslashers.common.setup.ModMobEffects.STAGGER, message.duration(), 0, false, false));
            VisualEffects.spawnParticles(
                    entity,
                    (thisLevel, ent) -> new StaggerIndicator(
                            thisLevel,
                            ent.getX(), ent.getY(), ent.getZ(),
                            0, 0, 0,
                            StaggerIndicatorProvider.SPRITE_SET,
                            ent
                    )
            );
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
