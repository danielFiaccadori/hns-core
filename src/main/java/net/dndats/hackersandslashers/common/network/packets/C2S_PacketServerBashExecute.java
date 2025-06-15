package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.api.assets.SoundEffects;
import net.dndats.hackersandslashers.impl.combat.mechanics.bash.Bash;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, bus = EventBusSubscriber.Bus.MOD)
public record C2S_PacketServerBashExecute() implements CustomPacketPayload {

    public static final Type<C2S_PacketServerBashExecute> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "server_bash_execute"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketServerBashExecute> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, C2S_PacketServerBashExecute message) -> {
            }, (RegistryFriendlyByteBuf buffer) -> new C2S_PacketServerBashExecute());

    public static void handleData(final C2S_PacketServerBashExecute message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                Player player = context.player();
                if (!Bash.canBash(player)) return;

                Vec3 dir = player.getLookAngle();
                double dist = Bash.getBashStrength();
                AABB aabb = player.getBoundingBox().expandTowards(dir.scale(dist)).inflate(1.0);

                List<LivingEntity> targets = player.level().getEntitiesOfClass(
                        LivingEntity.class, aabb,
                        e -> e != player && e.isAlive()
                );

                for (LivingEntity target : targets) {
                    Bash.handleBashHit(player, target);
                    SoundEffects.playBashSound(target);
                }
            }).exceptionally(e -> {
                context.connection().disconnect(net.minecraft.network.chat.Component.literal(e.getMessage()));
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClientData(C2S_PacketServerBashExecute message) {

    }

    @SubscribeEvent
    public static void registerMessage(FMLCommonSetupEvent event) {
        net.dndats.hackersandslashers.common.network.NetworkHandler.addNetworkMessage(
                C2S_PacketServerBashExecute.TYPE,
                C2S_PacketServerBashExecute.STREAM_CODEC,
                C2S_PacketServerBashExecute::handleData
        );
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
