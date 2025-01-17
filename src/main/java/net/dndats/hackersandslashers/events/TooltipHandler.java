package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.item.WeaponCategory;
import net.dndats.hackersandslashers.api.item.WeaponCategoryVerifier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class TooltipHandler {

    @SubscribeEvent
    public static void renderWeaponClass(ItemTooltipEvent event) {
//        Item eventItem = event.getItemStack().getItem();
//        if (eventItem instanceof SwordItem swordItem) {
//            WeaponCategory category = WeaponCategoryVerifier.getUsingSwordType(event.getItemStack());
//            List<Component> tooltips = event.getToolTip();
//            if (!tooltips.isEmpty()) {
//                tooltips.add(1, Component.literal("§8\uD83D\uDDE1 " + category.getDescription()));
//            }
//        }
    }

}
