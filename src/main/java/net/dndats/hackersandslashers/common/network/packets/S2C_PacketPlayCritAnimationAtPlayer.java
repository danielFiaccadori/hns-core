package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.api.animations.PlayerAnimator;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record S2C_PacketPlayCritAnimationAtPlayer(String animationName, int entityId) implements CustomPacketPayload {

    public static final Type<S2C_PacketPlayCritAnimationAtPlayer> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_crit_client_animation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketPlayCritAnimationAtPlayer> STREAM_CODEC =
            StreamCodec.of((buf, msg) -> {
                buf.writeUtf(msg.animationName);
                buf.writeInt(msg.entityId);
            }, buf -> new S2C_PacketPlayCritAnimationAtPlayer(buf.readUtf(), buf.readInt()));

    public static void handleData(final S2C_PacketPlayCritAnimationAtPlayer message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClientData(message)).exceptionally(e -> {
                HackersAndSlashers.LOGGER.error("Error handling ohAttack critical packet: {}", e.getMessage());
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClientData(S2C_PacketPlayCritAnimationAtPlayer message) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (!(entity instanceof AbstractClientPlayer clientPlayer)) return;

        PlayerAnimator.cancelClientAnimation(clientPlayer, null);
        PlayerAnimator.playAnimation(clientPlayer.level(), clientPlayer, message.animationName(), 1, false);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
