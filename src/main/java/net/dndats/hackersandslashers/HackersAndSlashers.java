package net.dndats.hackersandslashers;

import com.mojang.logging.LogUtils;
import net.dndats.api.registry.CriticalRegistries;
import net.dndats.hackersandslashers.common.network.NetworkHandler;
import net.dndats.hackersandslashers.common.setup.*;
import net.dndats.hackersandslashers.compat.CompatLoader;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hackersandslashers.scripting.loaders.EnvelopmentDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hackersandslashers.scripting.loaders.TrailDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.UltimateLoader;
import net.dndats.hackersandslashers.scripting.loaders.AssetLoader;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.scripting.loaders.HealthbarConfigLoader;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.slf4j.Logger;

@Mod(HackersAndSlashers.MODID)
public class HackersAndSlashers {
    public static final String MODID = "hackersandslashers";
    public static final Logger LOGGER = LogUtils.getLogger();

    public HackersAndSlashers(IEventBus modEventBus, ModContainer modContainer) {
        // Mod event register
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(CriticalRegistries::registerRegistry);
        modEventBus.addListener(this::onConfigLoad);
        modEventBus.addListener(this::onConfigReload);

        modEventBus.addListener(ModDataPackRegistries::onNewDataPackRegistries);
        NeoForge.EVENT_BUS.register(this);

        // Register configs
        modContainer.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC, "hackersandslashers-server.toml");
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC, "hackersandslashers-client.toml");

        // Register data
        ModDataAttachments.register(modEventBus);
        ModDataComponents.register(modEventBus);

        // Register items
        ModItems.register(modEventBus);
        modEventBus.addListener(ModItems::buildCreativeTabContents);

        // Register assets
        ModMobEffects.register(modEventBus);
        ModSounds.register(modEventBus);
        ModParticles.register(modEventBus);
        ModEntities.register(modEventBus);

        // Register critical hits
        ModCriticalHits.register(modEventBus);

        // Register attributes
        ModAttributes.register(modEventBus);

        // Compat loader
        CompatLoader.registerCompat();

        // Register networking
        NetworkHandler.register();
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        ModMobModifiers.registerAll();
    }

    private void onConfigLoad(final ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == ServerConfig.SPEC) {
            ServerConfig.bake();
        }
    }

    private void onConfigReload(final ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == ServerConfig.SPEC) {
            ServerConfig.bake();
        }
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        FancyLogger.register(event.getServer().getCommands().getDispatcher());
    }

    @SubscribeEvent
    public void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(ScriptLibraryLoader.INSTANCE);
        event.addListener(AnimatableChannelLoader.INSTANCE);
        event.addListener(CombatItemLoader.INSTANCE);
        event.addListener(MobBehaviorOverrideLoader.INSTANCE);
        event.addListener(MoveDefinitionLoader.INSTANCE);
        event.addListener(FightStyleLoader.INSTANCE);
        event.addListener(EnvelopmentDefinitionLoader.INSTANCE);
        event.addListener(TrailDefinitionLoader.INSTANCE);
        event.addListener(RuneDefinitionLoader.INSTANCE);
        event.addListener(AbilityLoader.INSTANCE);
        event.addListener(UltimateLoader.INSTANCE);
        event.addListener(AssetLoader.INSTANCE);
        event.addListener(AnimationTimelineCache.INSTANCE);
    }

    @SubscribeEvent
    public void removeVanillaCritical(CriticalHitEvent event) {
        if (ServerConfig.DISABLE_DEFAULT_CRITICAL.get()) {
            event.setCriticalHit(false);
        }
    }



}
