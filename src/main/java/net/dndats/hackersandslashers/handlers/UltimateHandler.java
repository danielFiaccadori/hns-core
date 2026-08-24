package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.ultimate.UltimateManager;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class UltimateHandler {

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player != null && !player.level().isClientSide()) {
            UltimateManager.tickStyleDecay(player);
        }
    }

    @SubscribeEvent
    public static void onEquipmentChange(net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide()) {
            if (event.getSlot() == net.minecraft.world.entity.EquipmentSlot.MAINHAND || event.getSlot() == net.minecraft.world.entity.EquipmentSlot.OFFHAND) {
                if (!net.minecraft.world.item.ItemStack.isSameItem(event.getFrom(), event.getTo())) {
                    if (UltimateManager.isUltimateActive(player)) {
                        UltimateManager.setUltimateState(player, false);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onItemToss(net.neoforged.neoforge.event.entity.item.ItemTossEvent event) {
        Player player = event.getPlayer();
        if (player != null && !player.level().isClientSide()) {
            if (UltimateManager.isUltimateActive(player)) {
                UltimateManager.setUltimateState(player, false);
            }
        }
    }
}
