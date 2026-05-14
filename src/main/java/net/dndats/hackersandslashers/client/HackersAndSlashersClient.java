package net.dndats.hackersandslashers.client;

import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.serializer.JanksonConfigSerializer;
import me.shedaniel.autoconfig.serializer.PartitioningSerializer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.entity.renderer.ShockwaveRenderer;
import net.dndats.hackersandslashers.client.entity.renderer.SweepingWaveRenderer;
import net.dndats.hackersandslashers.common.setup.ModEntities;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.config.ClientConfigWrapper;
import net.dndats.hackersandslashers.datapacks.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.datapacks.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.WeaponPresetManager;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.datapacks.client.HealthbarConfigLoader;
import net.dndats.hackersandslashers.impl.tooltips.ClientHandednessTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.ClientStatTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.HandednessTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.StatTooltipComponent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

import java.io.IOException;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class HackersAndSlashersClient {

    public static ClientConfig config;

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {

        AutoConfig.register(ClientConfigWrapper.class, PartitioningSerializer.wrap(JanksonConfigSerializer::new));
        config = AutoConfig.getConfigHolder(ClientConfigWrapper.class).getConfig().clientConfig;

        ModLoadingContext.get().registerExtensionPoint(IConfigScreenFactory.class, () ->
                (modContainer, parent) -> AutoConfig.getConfigScreen(ClientConfigWrapper.class, parent).get());

    }

    @SubscribeEvent
    public static void onRegisterReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(WeaponStatOverrideLoader.INSTANCE);
        event.registerReloadListener(MobBehaviorOverrideLoader.INSTANCE);
        event.registerReloadListener(MoveDefinitionLoader.INSTANCE);

        event.registerReloadListener(HealthbarConfigLoader.INSTANCE);

        event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> {
            try {
                WeaponPresetManager.loadPresets(resourceManager);
            } catch (IOException e) {
                HackersAndSlashers.LOGGER.error("Failed to load HnS Weapon Presets!", e);
            }
        });
    }

    @SubscribeEvent
    public static void onRegisterTooltipFactories(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(StatTooltipComponent.class, ClientStatTooltipComponent::new);
        event.register(HandednessTooltipComponent.class, ClientHandednessTooltipComponent::new);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SWEEPING_WAVE.get(), SweepingWaveRenderer::new);
        event.registerEntityRenderer(ModEntities.SHOCKWAVE.get(), ShockwaveRenderer::new);
    }

}
