package net.dndats.hackersandslashers.common.network.packets;

import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

public record S2C_PacketPlayAnimationAtPlayer(String animationName, Integer entityId, boolean override) implements CustomPacketPayload{

    public static final CustomPacketPayload.Type<S2C_PacketPlayAnimationAtPlayer> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_clients_animation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketPlayAnimationAtPlayer> STREAM_CODEC =
        StreamCodec.of((RegistryFriendlyByteBuf buffer, S2C_PacketPlayAnimationAtPlayer message) -> {
            buffer.writeUtf(message.animationName);
            buffer.writeInt(message.entityId);
            buffer.writeBoolean(message.override);
        }, (RegistryFriendlyByteBuf buffer) -> new S2C_PacketPlayAnimationAtPlayer(buffer.readUtf(), buffer.readInt(), buffer.readBoolean()));

    public static void handleData(final S2C_PacketPlayAnimationAtPlayer message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClientData(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });

        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClientData(S2C_PacketPlayAnimationAtPlayer message) {
        Level level = Minecraft.getInstance().level;
        if (Minecraft.getInstance().player == null || level == null) return;

        Entity e = level.getEntity(message.entityId());
        if (!(e instanceof Player player)) return;

        if (player == Minecraft.getInstance().player) return;

        if (player instanceof AbstractClientPlayer clientPlayer) {
            ResourceLocation animId = Objects.requireNonNull(
                    ResourceLocation.tryParse(message.animationName()),
                    "Invalid animation id: " + message.animationName()
            );

            ResourceLocation layerLoc = ResourceLocation.fromNamespaceAndPath(
                    HackersAndSlashers.MODID, "player_animations"
            );
            Object associatedData = PlayerAnimationAccess
                    .getPlayerAssociatedData(clientPlayer)
                    .get(layerLoc);

            if (associatedData instanceof ModifierLayer<?> modifierLayer) {
                @SuppressWarnings("unchecked")
                ModifierLayer<IAnimation> animation = (ModifierLayer<IAnimation>) modifierLayer;

                var animDef = PlayerAnimationRegistry.getAnimation(animId);
                if (animDef == null) {
                    HackersAndSlashers.LOGGER.warn("Animation not found in registry: {}", animId);
                    return;
                }

                animation.replaceAnimationWithFade(
                        AbstractFadeModifier.functionalFadeIn(20, (modelName, type, value) -> value),
                        animDef.playAnimation()
                                .setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
                                .setFirstPersonConfiguration(
                                        new FirstPersonConfiguration()
                                                .setShowRightArm(false)
                                                .setShowLeftItem(true)
                                )
                );
            } else {
                HackersAndSlashers.LOGGER.warn(
                        "No ModifierLayer found for player_animations on player {}", clientPlayer.getName().getString()
                );
            }
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

}
