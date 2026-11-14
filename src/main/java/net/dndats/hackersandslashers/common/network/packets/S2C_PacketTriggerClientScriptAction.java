package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

/**
 * Server-to-client packet forwarding client-side script actions (such as weapon envelopments or
 * crosshair profile changes) when a script event executes authoritatively on the dedicated/integrated server.
 */
public record S2C_PacketTriggerClientScriptAction(String actionName, String paramsJson) implements CustomPacketPayload {

    public static final Type<S2C_PacketTriggerClientScriptAction> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "trigger_client_script_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketTriggerClientScriptAction> STREAM_CODEC =
            StreamCodec.of(
                    (buf, packet) -> {
                        buf.writeUtf(packet.actionName() != null ? packet.actionName() : "");
                        buf.writeUtf(packet.paramsJson() != null ? packet.paramsJson() : "{}");
                    },
                    buf -> new S2C_PacketTriggerClientScriptAction(buf.readUtf(), buf.readUtf())
            );

    public static void handleData(final S2C_PacketTriggerClientScriptAction message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message));
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

