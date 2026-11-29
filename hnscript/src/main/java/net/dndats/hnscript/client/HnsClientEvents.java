package net.dndats.hnscript.client;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.client.assets.AssetCache;
import net.dndats.hnscript.client.assets.VirtualSoundReloader;
import net.dndats.hnscript.client.logger.FancyToastManager;
import net.dndats.hnscript.client.utils.DynamicTextureManager;
import net.dndats.hnscript.network.S2C_PacketFancyLoggerToast;
import net.dndats.hnscript.network.S2C_PacketPlaySound;
import net.dndats.hnscript.network.S2C_PacketSyncAssets;
import net.dndats.hnscript.network.S2C_PacketSyncHnsScripts;
import net.dndats.hnscript.network.S2C_PacketSyncScriptVars;
import net.dndats.hnscript.scripting.execution.HnsClientSchedulerBridge;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.dndats.hnscript.setup.HnsDataAttachments;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Client-only runtime integration for HnScript: provides standalone client {@code afterTicks} scheduling
 * and applies synced server script and dynamic asset bundles cleanly on clients.
 */
@EventBusSubscriber(modid = HnScriptMod.MODID, value = Dist.CLIENT)
public final class HnsClientEvents {

    private static final Queue<ScheduledTask> CLIENT_TASKS = new ConcurrentLinkedQueue<>();
    private static final Map<ResourceLocation, byte[]> STAGED_SOUNDS = new HashMap<>();
    private static final Map<ResourceLocation, byte[]> STAGED_TEXTURES = new HashMap<>();
    private static final Map<ResourceLocation, byte[]> STAGED_MODELS = new HashMap<>();

    static {
        HnsClientSchedulerBridge.register(HnsClientEvents::scheduleClientTicks);
        S2C_PacketSyncHnsScripts.HnsClientSyncBridge.register(HnsClientEvents::handleRemoteScriptSync);
        S2C_PacketSyncAssets.HnsClientAssetSyncBridge.register(HnsClientEvents::handleAssetSync);
        S2C_PacketSyncScriptVars.HnsClientVarSyncBridge.register(HnsClientEvents::handleScriptVarsSync);
        S2C_PacketFancyLoggerToast.HnsClientToastBridge.register(FancyToastManager::enqueueToast);
        S2C_PacketPlaySound.HnsClientPlaySoundBridge.register(HnsClientEvents::handlePlaySoundSync);
        HnsSoundHelper.registerClientAssetRegistrar((id, bytes) -> {
            if (AssetCache.INSTANCE.getSound(id) == null) {
                AssetCache.INSTANCE.putSound(id, bytes);
                VirtualSoundReloader.refreshSounds();
            }
        });
    }

    private HnsClientEvents() {
    }

    /**
     * Schedules a runnable to execute after {@code ticks} client ticks.
     */
    public static void scheduleClientTicks(Runnable action, int ticks) {
        if (action == null) {
            return;
        }
        if (ticks <= 0) {
            action.run();
            return;
        }
        CLIENT_TASKS.add(new ScheduledTask(action, ticks));
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (CLIENT_TASKS.isEmpty()) {
            return;
        }
        Iterator<ScheduledTask> iterator = CLIENT_TASKS.iterator();
        while (iterator.hasNext()) {
            ScheduledTask task = iterator.next();
            if (task.tickAndReady()) {
                iterator.remove();
                try {
                    task.action.run();
                } catch (Exception e) {
                    HnScriptMod.LOGGER.error("Scheduled client script task failed: {}", e.getMessage(), e);
                }
            }
        }
    }

    private static void handleRemoteScriptSync(byte[] compressedBundle, List<Runnable> hooks) {
        if (Minecraft.getInstance().isSingleplayer()) {
            return;
        }
        try {
            ScriptSyncHelper.SyncBundle bundle = ScriptSyncHelper.decompressBundle(compressedBundle);
            ScriptSyncHelper.applySyncedBundle(bundle);
            for (Runnable hook : hooks) {
                hook.run();
            }
            HnScriptMod.LOGGER.info("Synchronized HnScript bundles from server ({} categories)",
                    bundle.categories != null ? bundle.categories.size() : 0);
        } catch (Exception e) {
            HnScriptMod.LOGGER.error("Failed to apply synchronized HnScript bundle", e);
        }
    }

    private static void handleScriptVarsSync(S2C_PacketSyncScriptVars message) {
        var player = Minecraft.getInstance().player;
        if (player == null || message == null) {
            return;
        }
        player.getData(HnsDataAttachments.PLAYER_SCRIPT_DATA).applySync(message.fullSnapshot(), message.entries());
    }

    private static void handlePlaySoundSync(S2C_PacketPlaySound message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || message == null || message.soundId() == null || message.soundId().isBlank()) {
            return;
        }
        ResourceLocation soundLoc = HnsSoundHelper.resolveAndRegisterSound(message.soundId(), null, null);
        if (soundLoc == null) {
            return;
        }
        Entity anchor = message.anchorEntityId() >= 0 ? mc.level.getEntity(message.anchorEntityId()) : mc.player;
        if (anchor == null) {
            anchor = mc.player;
        }
        if (anchor == null) {
            return;
        }
        SoundEvent event = SoundEvent.createVariableRangeEvent(soundLoc);
        mc.level.playLocalSound(
                anchor.getX(), anchor.getY(), anchor.getZ(),
                event,
                SoundSource.PLAYERS,
                message.volume(),
                message.pitch(),
                false
        );
    }

    private static void handleAssetSync(S2C_PacketSyncAssets message, List<Runnable> hooks) {
        if (message == null) {
            return;
        }
        if (message.batchIndex() <= 0) {
            STAGED_SOUNDS.clear();
            STAGED_TEXTURES.clear();
            STAGED_MODELS.clear();
        }
        if (message.sounds() != null) {
            STAGED_SOUNDS.putAll(message.sounds());
        }
        if (message.textures() != null) {
            STAGED_TEXTURES.putAll(message.textures());
        }
        if (message.models() != null) {
            STAGED_MODELS.putAll(message.models());
        }
        if (message.batchIndex() >= Math.max(0, message.totalBatches() - 1)) {
            int totalSounds = STAGED_SOUNDS.size();
            int totalTextures = STAGED_TEXTURES.size();
            int totalModels = STAGED_MODELS.size();
            AssetCache.INSTANCE.populate(STAGED_SOUNDS, STAGED_TEXTURES, STAGED_MODELS);
            DynamicTextureManager.clearCache();
            VirtualSoundReloader.refreshSounds();
            if (hooks != null) {
                for (Runnable hook : hooks) {
                    hook.run();
                }
            }
            STAGED_SOUNDS.clear();
            STAGED_TEXTURES.clear();
            STAGED_MODELS.clear();
            HnScriptMod.LOGGER.info("Synchronized {} dynamic sounds, {} dynamic textures, and {} dynamic models to AssetCache (batches: {})",
                    totalSounds, totalTextures, totalModels, message.totalBatches());
        }
    }

    private static final class ScheduledTask {
        private final Runnable action;
        private int ticksRemaining;

        private ScheduledTask(Runnable action, int ticksRemaining) {
            this.action = action;
            this.ticksRemaining = ticksRemaining;
        }

        private boolean tickAndReady() {
            this.ticksRemaining--;
            return this.ticksRemaining <= 0;
        }
    }
}
