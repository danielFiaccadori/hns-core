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
            context.enqueueWork(() -> handleClient(message));
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClient(S2C_PacketSyncCombatData message) {
        try {
            Gson gson = new Gson();

            java.lang.reflect.Type weaponMapType = new TypeToken<Map<String, WeaponStatOverride>>(){}.getType();
            Map<String, WeaponStatOverride> rawWeapons = gson.fromJson(message.weaponsJson(), weaponMapType);

            WeaponStatOverrideLoader.INSTANCE.overrides.clear();
            if (rawWeapons != null) {
                rawWeapons.forEach((k, v) -> WeaponStatOverrideLoader.INSTANCE.overrides.put(ResourceLocation.parse(k), v));
            }

            java.lang.reflect.Type moveMapType = new TypeToken<Map<String, MoveDefinition>>(){}.getType();
            Map<String, MoveDefinition> rawMoves = gson.fromJson(message.movesJson(), moveMapType);

            MoveDefinitionLoader.INSTANCE.moves.clear();
            if (rawMoves != null) {
                rawMoves.forEach((k, v) -> MoveDefinitionLoader.INSTANCE.moves.put(ResourceLocation.parse(k), v));
            }

            HackersAndSlashers.LOGGER.info("Combat Data sincronizado! Armas: {} | Moves: {}",
                    rawWeapons != null ? rawWeapons.size() : 0,
                    rawMoves != null ? rawMoves.size() : 0);

        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Falha fatal ao sincronizar dados de combate!", e);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() { return TYPE; }

}