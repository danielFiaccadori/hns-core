package net.dndats.hackersandslashers.animations;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class DynamicAnimationHandler {

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        DynamicAnimationManager.tickClient();
    }

    @SubscribeEvent
    public static void onItemUseStop(LivingEntityUseItemEvent.Stop event) {
        DynamicAnimationManager.handleItemUseEnd(event.getEntity(), event.getItem());
    }

    @SubscribeEvent
    public static void onItemUseFinish(LivingEntityUseItemEvent.Finish event) {
        DynamicAnimationManager.handleItemUseEnd(event.getEntity(), event.getItem());
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        DynamicAnimationManager.handleRightClickItem(event.getEntity(), event.getItemStack());
    }
}
