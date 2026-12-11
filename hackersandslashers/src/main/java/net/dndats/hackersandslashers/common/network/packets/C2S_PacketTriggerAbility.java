package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * Unified C2S trigger packet activating whichever active ability or ultimate is bound to {@code keybind},
 * carrying the client's instantaneous movement input and attack state at trigger time.
 */
public record C2S_PacketTriggerAbility(
        String keybind,
        float moveForward,
        float moveStrafe,
        boolean isAttacking
) implements CustomPacketPayload {

    public C2S_PacketTriggerAbility(String keybind) {
        this(keybind, 0.0f, 0.0f, false);
    }

    public C2S_PacketTriggerAbility {
        keybind = keybind != null ? keybind : "";
        moveForward = Math.max(-1.0f, Math.min(1.0f, moveForward));
        moveStrafe = Math.max(-1.0f, Math.min(1.0f, moveStrafe));
    }

    public static final Type<C2S_PacketTriggerAbility> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "trigger_ability"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketTriggerAbility> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8,
                    C2S_PacketTriggerAbility::keybind,
                    ByteBufCodecs.FLOAT,
                    C2S_PacketTriggerAbility::moveForward,
                    ByteBufCodecs.FLOAT,
                    C2S_PacketTriggerAbility::moveStrafe,
                    ByteBufCodecs.BOOL,
                    C2S_PacketTriggerAbility::isAttacking,
                    C2S_PacketTriggerAbility::new
            );

    public static void handleData(final C2S_PacketTriggerAbility message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                Player player = context.player();
                if (player != null) {
                    Map<String, Object> triggerParams = new HashMap<>();
                    triggerParams.put("moveForward", (double) message.moveForward());
                    triggerParams.put("moveStrafe", (double) message.moveStrafe());
                    triggerParams.put("isAttacking", message.isAttacking());
                    AbilityManager.activateByKeybind(player, message.keybind(), triggerParams);
                }
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
