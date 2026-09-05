package net.dndats.hackersandslashers.common.network.packets;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.models.MoveDefinition;
import net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.loaders.WeaponStatOverrideLoader;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public record S2C_PacketSyncCombatData(String weaponsJson, String movesJson) implements CustomPacketPayload {

    public static final Type<S2C_PacketSyncCombatData> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_combat_data"));

    // O StreamCodec agora lê e escreve as DUAS strings em sequência
    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncCombatData> STREAM_CODEC =
            StreamCodec.of(
                    (buf, packet) -> {
                        buf.writeUtf(packet.weaponsJson(), 2097152);
                        buf.writeUtf(packet.movesJson(), 2097152);
                    },
                    buf -> new S2C_PacketSyncCombatData(buf.readUtf(2097152), buf.readUtf(2097152))
            );

    public static void handleData(final S2C_PacketSyncCombatData message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> net.dndats.hackersandslashers.client.network.ClientPayloadHandler.handle(message));
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() { return TYPE; }

}