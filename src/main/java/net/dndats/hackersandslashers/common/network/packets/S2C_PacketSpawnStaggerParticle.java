package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.assets.particles.effects.stun.instance.StaggerIndicator;
import net.dndats.hackersandslashers.assets.particles.effects.stun.providers.StaggerIndicatorProvider;
import net.dndats.api.assets.VisualEffects;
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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, bus = EventBusSubscriber.Bus.MOD)
public record S2C_PacketSpawnStaggerParticle(int entityId) implements CustomPacketPayload {

    public static final Type<S2C_PacketSpawnStaggerParticle> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "spawn_entity_stagger_particle"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSpawnStaggerParticle> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, S2C_PacketSpawnStaggerParticle message) -> {
                        buffer.writeInt(message.entityId());
                    },
                    (RegistryFriendlyByteBuf buffer) -> new S2C_PacketSpawnStaggerParticle(buffer.readInt())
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
        if (entity != null) {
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

    @SubscribeEvent
    public static void register(FMLCommonSetupEvent event) {
        net.dndats.hackersandslashers.common.network.NetworkHandler.addNetworkMessage(
                TYPE,
                STREAM_CODEC,
                S2C_PacketSpawnStaggerParticle::handleData
        );
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
