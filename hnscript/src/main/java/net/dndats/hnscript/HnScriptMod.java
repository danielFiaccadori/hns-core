package net.dndats.hnscript;

import com.mojang.logging.LogUtils;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.api.events.HnsScriptingRegisterEvent;
import net.dndats.hnscript.assets.AssetLoader;
import net.dndats.hnscript.network.HnsNetworkHandler;
import net.dndats.hnscript.network.S2C_PacketSyncHnsScripts;
import net.dndats.hnscript.network.S2C_PacketSyncScriptVars;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;
import net.dndats.hnscript.scripting.reflection.HnsSchemaExporter;
import net.dndats.hnscript.scripting.registry.ScriptDomainDescriptor;
import net.dndats.hnscript.scripting.registry.ScriptDomainRegistry;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.dndats.hnscript.setup.HnsDataAttachments;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Primary mod entrypoint for the standalone HnScript core runtime, annotation bridge,
 * datapack script loaders, and multiplayer script synchronization.
 */
@Mod(HnScriptMod.MODID)
public class HnScriptMod {

    public static final String MODID = "hnscript";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static volatile String defaultNamespace = MODID;

    public HnScriptMod(IEventBus modEventBus, ModContainer modContainer) {
        HnsDataAttachments.register(modEventBus);
        HnsBootstrapManager.ensureBootstrapped();

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(HnsNetworkHandler::registerPayloads);
        NeoForge.EVENT_BUS.register(this);
    }

    /**
     * Configures the fallback namespace applied when datapack script references omit a namespace prefix.
     */
    public static void setDefaultNamespace(@Nullable String namespace) {
        if (namespace != null && !namespace.isBlank()) {
            defaultNamespace = namespace.trim();
        }
    }

    /**
     * Returns the configured fallback namespace for unqualified datapack script identifiers.
     */
    public static String defaultNamespace() {
        return defaultNamespace;
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        HnsBootstrapManager.ensureBootstrapped();
        event.enqueueWork(() -> {
            HnsAnnotationManager.scanAndRegisterAll();
            NeoForge.EVENT_BUS.post(new HnsScriptingRegisterEvent());
        });
        LOGGER.info("HnScript core engine initialized.");
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        FancyLogger.register(event.getServer().getCommands().getDispatcher());
        HnsSchemaExporter.exportRuntimeSchemaSafely();
    }

    @SubscribeEvent
    public void onAddReloadListeners(AddReloadListenerEvent event) {
        HnsBootstrapManager.ensureBootstrapped();
        HnsAnnotationManager.scanAndRegisterAll();
        event.addListener(AssetLoader.INSTANCE);
        for (ScriptDomainDescriptor descriptor : ScriptDomainRegistry.getAllDescriptors()) {
            HnsScriptReloadListener loader = descriptor.loader();
            if (loader != null) {
                event.addListener(loader);
            }
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            AssetLoader.INSTANCE.syncToPlayer(serverPlayer);
            syncPlayerScriptData(serverPlayer);
        }
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            syncPlayerScriptData(serverPlayer);
        }
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            syncPlayerScriptData(serverPlayer);
        }
    }

    private static void syncPlayerScriptData(ServerPlayer serverPlayer) {
        if (serverPlayer == null || serverPlayer.connection == null) {
            return;
        }
        var data = serverPlayer.getData(HnsDataAttachments.PLAYER_SCRIPT_DATA);
        PacketDistributor.sendToPlayer(serverPlayer, S2C_PacketSyncScriptVars.snapshotFrom(data));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            HnsSchemaExporter.exportRuntimeSchemaSafely();
            if (FancyLogger.hasPendingDatapackIssues()) {
                FancyLogger.flushDatapackDiagnostics(null);
            }
        } else {
            FancyLogger.notifyOperatorIfIssues(event.getPlayer());
        }

        byte[] compressedScripts = ScriptSyncHelper.compressBundle(ScriptSyncHelper.captureServerBundle());
        S2C_PacketSyncHnsScripts packet = new S2C_PacketSyncHnsScripts(compressedScripts);

        if (event.getPlayer() instanceof ServerPlayer singlePlayer) {
            AssetLoader.INSTANCE.syncIfDirty(singlePlayer);
            PacketDistributor.sendToPlayer(singlePlayer, packet);
        } else if (event.getPlayerList() != null) {
            AssetLoader.INSTANCE.syncIfDirty(null);
            for (ServerPlayer player : event.getPlayerList().getPlayers()) {
                PacketDistributor.sendToPlayer(player, packet);
            }
        }
    }
}
