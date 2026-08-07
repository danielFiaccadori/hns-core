package net.dndats.hackersandslashers.handlers.datapack;

import com.google.gson.Gson;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncCombatData;
import net.dndats.hackersandslashers.datapacks.models.MoveDefinition;
import net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.loaders.WeaponStatOverrideLoader;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import java.util.Map;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class ServerSyncDatapacksHandler {

    private static final Gson GSON = new Gson();

    @SubscribeEvent
    public static void onDatapackSync(net.neoforged.neoforge.event.OnDatapackSyncEvent event) {
        Gson gson = new Gson();

        Map<String, WeaponStatOverride> stringWeapons = new java.util.HashMap<>();
        WeaponStatOverrideLoader.INSTANCE.overrides.forEach((k, v) -> stringWeapons.put(k.toString(), v));

        Map<String, MoveDefinition> stringMoves = new java.util.HashMap<>();
        MoveDefinitionLoader.INSTANCE.moves.forEach((k, v) -> stringMoves.put(k.toString(), v));

        String weaponsJsonStr = gson.toJson(stringWeapons);
        String movesJsonStr = gson.toJson(stringMoves);

        S2C_PacketSyncCombatData packet = new S2C_PacketSyncCombatData(weaponsJsonStr, movesJsonStr);

        if (event.getPlayer() != null) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer((net.minecraft.server.level.ServerPlayer) event.getPlayer(), packet);
        } else {
            for (net.minecraft.server.level.ServerPlayer player : event.getPlayerList().getPlayers()) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, packet);
            }
        }
    }

}
