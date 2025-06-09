package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.DamageFlashManager;
import net.dndats.hackersandslashers.common.network.NetworkHandler;
import net.minecraft.client.Minecraft;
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
public record PacketDamageFlashEffect(int targetEntityId, int color) implements CustomPacketPayload {

    public static final Type<PacketDamageFlashEffect> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "packet_flash_effect"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PacketDamageFlashEffect> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, PacketDamageFlashEffect message) -> {
                buffer.writeInt(message.targetEntityId);
                buffer.writeInt(message.color);
            }, (RegistryFriendlyByteBuf buffer) -> new PacketDamageFlashEffect(buffer.readInt(), buffer.readInt()));

    public static void handleData(final PacketDamageFlashEffect message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClientData(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling PacketDamageFlashEffect: " + e.getMessage()));
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClientData(PacketDamageFlashEffect message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Entity targetEntity = mc.level.getEntity(message.targetEntityId());
        if (targetEntity != null) {
            DamageFlashManager.setFlash(targetEntity, message.color());
        }
    }

    @SubscribeEvent
    public static void registerMessage(FMLCommonSetupEvent event) {
        NetworkHandler.addNetworkMessage(
                PacketDamageFlashEffect.TYPE,
                PacketDamageFlashEffect.STREAM_CODEC,
                PacketDamageFlashEffect::handleData
        );
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}