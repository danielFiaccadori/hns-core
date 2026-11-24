package net.dndats.hackersandslashers.handlers.datapack;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncCombatData;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncHnsScripts;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModDataPackRegistries;
import net.dndats.hackersandslashers.scripting.sync.ScriptSyncHelper;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
import net.dndats.hackersandslashers.scripting.loaders.TrailDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.DatapackValidatorHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;


@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class ServerSyncDatapacksHandler {

    private static final Gson GSON = new Gson();

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        MinecraftServer server = null;
        if (event.getPlayerList() != null) {
            server = event.getPlayerList().getServer();
        } else if (event.getPlayer() instanceof ServerPlayer sp) {
            server = sp.getServer();
        }

        // When event.getPlayer() is null, a global reload or server startup occurred
        if (event.getPlayer() == null) {
            DatapackValidatorHelper.validateAll(server, null);
        } else {
            FancyLogger.notifyOperatorIfIssues(event.getPlayer());
        }

        Map<String, CombatItem> stringWeapons = new HashMap<>();
        CombatItemLoader.INSTANCE.overrides.forEach((k, v) -> stringWeapons.put(k.toString(), v));

        Map<String, MoveDefinition> stringMoves = new HashMap<>();
        MoveDefinitionLoader.INSTANCE.moves.forEach((k, v) -> stringMoves.put(k.toString(), v));

        Map<String, JsonObject> stringTrails = new HashMap<>();

        if (server != null) {
            var trailRegistry = server.registryAccess().registry(ModDataPackRegistries.TRAIL_DEFINITION_REGISTRY);
            if (trailRegistry.isPresent()) {
                trailRegistry.get().entrySet().forEach(entry ->
                        stringTrails.put(entry.getKey().location().toString(), entry.getValue().toJson())
                );
            }
        }
        TrailDefinitionLoader.INSTANCE.trails.forEach((k, v) -> stringTrails.put(k.toString(), v.toJson()));

        Map<String, JsonObject> stringRunes = new HashMap<>();
        RuneDefinitionLoader.INSTANCE.runes.forEach((k, v) -> stringRunes.put(k.toString(), v.toJson()));

        String weaponsJsonStr = GSON.toJson(stringWeapons);
        String movesJsonStr = GSON.toJson(stringMoves);
        String trailsJsonStr = GSON.toJson(stringTrails);
        String runesJsonStr = GSON.toJson(stringRunes);

        S2C_PacketSyncCombatData packet = new S2C_PacketSyncCombatData(weaponsJsonStr, movesJsonStr, trailsJsonStr, runesJsonStr);
        byte[] compressedScripts = ScriptSyncHelper.compressBundle(ScriptSyncHelper.captureServerBundle());
        S2C_PacketSyncHnsScripts scriptPacket = new S2C_PacketSyncHnsScripts(compressedScripts);

        if (event.getPlayer() != null) {
            ServerPlayer player = (ServerPlayer) event.getPlayer();
            PacketDistributor.sendToPlayer(player, packet);
            PacketDistributor.sendToPlayer(player, scriptPacket);
            player.getData(ModDataAttachments.PLAYER_RUNE_DATA).syncToClient(player);
            CombatResourceHelper.syncCustomResourcesToClient(player, player.getData(ModDataAttachments.CUSTOM_RESOURCES));
            RuneManager.refreshPlayerRuneAttributes(player);
        } else if (event.getPlayerList() != null) {
            for (ServerPlayer player : event.getPlayerList().getPlayers()) {
                PacketDistributor.sendToPlayer(player, packet);
                PacketDistributor.sendToPlayer(player, scriptPacket);
                player.getData(ModDataAttachments.PLAYER_RUNE_DATA).syncToClient(player);
                CombatResourceHelper.syncCustomResourcesToClient(player, player.getData(ModDataAttachments.CUSTOM_RESOURCES));
                RuneManager.refreshPlayerRuneAttributes(player);
            }
        }
    }
}

