package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.resources.style.StyleResourceHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Server event handler delegating unified active/ultimate ability ticks, cooldown updates,
 * weapon-swap cancellation, and Style decay to {@link AbilityManager} and {@link StyleResourceHelper}.
 */
@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class AbilityHandler {

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player != null && !player.level().isClientSide()) {
            StyleResourceHelper.tickStyleDecay(player);
            AbilityManager.tickAbilities(player);
            AbilityManager.checkWeaponSlotChange(player);
        }
    }

    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide()) {
            if (event.getSlot() == EquipmentSlot.MAINHAND || event.getSlot() == EquipmentSlot.OFFHAND) {
                if (!ItemStack.isSameItem(event.getFrom(), event.getTo())) {
                    StyleResourceHelper.resetStyle(player);
                    AbilityManager.cancelWeaponBoundAbilities(player);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent event) {
        Player player = event.getPlayer();
        if (player != null && !player.level().isClientSide()) {
            StyleResourceHelper.resetStyle(player);
            AbilityManager.cancelAllAbilities(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide()) {
            StyleResourceHelper.resetStyle(player);
            AbilityManager.cancelAllAbilities(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        if (player != null && !player.level().isClientSide()) {
            AbilityManager.reconcilePlayerStateOnLogin(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        if (player != null) {
            if (!player.level().isClientSide()) {
                AbilityManager.cancelAllAbilities(player);
            }
            AbilityManager.clearPlayer(player.getUUID());
        }
    }
}
