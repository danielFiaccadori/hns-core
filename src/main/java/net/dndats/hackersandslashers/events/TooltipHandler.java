package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.item.WeaponCategory;
import net.dndats.hackersandslashers.api.item.WeaponCategoryVerifier;
import net.dndats.hackersandslashers.utils.ItemHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class TooltipHandler {

    @SubscribeEvent
    public static void renderWeaponClass(ItemTooltipEvent event) {
//        if (event.getEntity() == null) return;
//        ItemStack eventItem = event.getItemStack();
//        if (ItemHelper.isWeaponItem(eventItem)) {
//            WeaponCategory category = WeaponCategoryVerifier.getWeaponCategory(eventItem);
//            List<Component> tooltips = event.getToolTip();
//            if (!tooltips.isEmpty()) {
//                tooltips.add(1, Component.literal("§8 ◇ " + category.getDescription()));
//            }
//        }
    }

}
