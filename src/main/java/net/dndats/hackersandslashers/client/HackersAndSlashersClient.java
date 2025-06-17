package net.dndats.hackersandslashers.client;

import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.serializer.JanksonConfigSerializer;
import me.shedaniel.autoconfig.serializer.PartitioningSerializer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.config.ClientConfigWrapper;
import net.dndats.hackersandslashers.impl.tooltips.ClientStatTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.StatTooltipComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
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
    }

    @SubscribeEvent
    public static void onRegisterTooltipFactories(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(StatTooltipComponent.class, ClientStatTooltipComponent::new);
    }

}
