package net.dndats.hackersandslashers.client;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.entity.renderer.RewardOrbRenderer;
import net.dndats.hackersandslashers.client.entity.renderer.SweepingWaveRenderer;
import net.dndats.hackersandslashers.common.setup.ModEntities;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.datapacks.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.loaders.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.datapacks.client.HealthbarConfigLoader;
import net.dndats.hackersandslashers.datapacks.client.TrailDefinitionLoader;
import net.dndats.hackersandslashers.impl.tooltips.ClientCustomTextTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.ClientHandednessTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.ClientStatTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.ClientWeaponHeaderTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.CustomTextTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.HandednessTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.StatTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.WeaponHeaderTooltipComponent;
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
import net.dndats.hackersandslashers.client.gui.HnSConfigScreen;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class HackersAndSlashersClient {

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ModLoadingContext.get().registerExtensionPoint(IConfigScreenFactory.class, () ->
                (modContainer, parent) -> new HnSConfigScreen(parent));
    }

    @SubscribeEvent
    public static void onClientReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(HealthbarConfigLoader.INSTANCE);
        event.registerReloadListener(TrailDefinitionLoader.INSTANCE);
        event.registerReloadListener(net.dndats.hackersandslashers.client.animations.ClientMobAnimationRegistry.INSTANCE);
        event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> {
            AnimationTimelineCache.clearCache();
            WeaponAnalyzerCache.clearCache();
        });
    }

    @SubscribeEvent
    public static void onRegisterTooltipFactories(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(StatTooltipComponent.class, ClientStatTooltipComponent::new);
        event.register(HandednessTooltipComponent.class, ClientHandednessTooltipComponent::new);
        event.register(WeaponHeaderTooltipComponent.class, ClientWeaponHeaderTooltipComponent::new);
        event.register(CustomTextTooltipComponent.class, ClientCustomTextTooltipComponent::new);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SWEEPING_WAVE.get(), SweepingWaveRenderer::new);
        event.registerEntityRenderer(ModEntities.REWARD_ORB.get(), RewardOrbRenderer::new);
    }

}
