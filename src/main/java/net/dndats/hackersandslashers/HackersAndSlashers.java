package net.dndats.hackersandslashers;

import com.mojang.logging.LogUtils;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.serializer.JanksonConfigSerializer;
import me.shedaniel.autoconfig.serializer.PartitioningSerializer;
import net.dndats.api.registry.CriticalRegistries;
import net.dndats.hackersandslashers.common.network.NetworkHandler;
import net.dndats.hackersandslashers.common.setup.*;
import net.dndats.hackersandslashers.compat.CompatLoader;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.config.ServerConfigWrapper;
import net.dndats.hackersandslashers.datapacks.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.datapacks.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.datapacks.client.HealthbarConfigLoader;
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
    public static ServerConfig serverConfig;

    public HackersAndSlashers(IEventBus modEventBus, ModContainer modContainer) {
        // Mod event register
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(CriticalRegistries::registerRegistry);

        NeoForge.EVENT_BUS.register(this);

        // Register server configs
        AutoConfig.register(ServerConfigWrapper.class, PartitioningSerializer.wrap(JanksonConfigSerializer::new));
        serverConfig = AutoConfig.getConfigHolder(ServerConfigWrapper.class).get().serverConfig;
        HackersAndSlashers.serverConfig.bake();

        // Register data
        ModDataAttachments.register(modEventBus);
        ModDataComponents.register(modEventBus);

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

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        FancyLogger.register(event.getServer().getCommands().getDispatcher());
    }

    @SubscribeEvent
    public void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(WeaponStatOverrideLoader.INSTANCE);
        event.addListener(MobBehaviorOverrideLoader.INSTANCE);
        event.addListener(MoveDefinitionLoader.INSTANCE);
    }

    @SubscribeEvent
    public void removeVanillaCritical(CriticalHitEvent event) {
        if (HackersAndSlashers.serverConfig.disable_default_critical) {
            event.setCriticalHit(false);
        }
    }

    @SubscribeEvent
    public void removeInvisibilityPotionOnHit(LivingIncomingDamageEvent event) {
        if (event.getEntity().hasEffect(MobEffects.INVISIBILITY)) {
            event.getEntity().removeEffect(MobEffects.INVISIBILITY);
        }
    }

}
