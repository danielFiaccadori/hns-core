package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.events.PlayerParryEvent;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.api.combat.mechanics.parry.Parry;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.utils.helper.AnimationHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ParryKeybindHandler {

    /**
     * Handles the parry action keybind and its cooldown
     */

    private static int currentParryCooldown = 0;

    @SubscribeEvent
    public static void onEntityParry(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (currentParryCooldown < Parry.getCooldown(player, player.getWeaponItem()) && !player.hasEffect(ModMobEffects.STAGGER)) {
            currentParryCooldown++;
        }

        if (ModKeybinds.PARRY.consumeClick() && HackersAndSlashers.serverConfig.enable_parry_system) {
            if (Parry.canParry(player) && !Minecraft.getInstance().options.keyAttack.isDown()) {
                if (currentParryCooldown >= Parry.getCooldown(player, player.getWeaponItem())) {
                    currentParryCooldown = 0;
                    AnimationHelper.playParryAnimation(player);
                    Parry.triggerDefensive(7, player);
                }
            }
        }
    }

    public static double getCurrentParryCooldownPercent() {
        if (Minecraft.getInstance().player == null) return 0;
        int maxCooldown = Parry.getCooldown(Minecraft.getInstance().player, Minecraft.getInstance().player.getWeaponItem());
        return maxCooldown == 0 ? 0 : (double) currentParryCooldown / maxCooldown * 100;
    }

    @SubscribeEvent
    public static void cancelParryOnAttack(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (PlayerHelper.isParrying(player) && (Minecraft.getInstance().options.keyAttack.consumeClick()
                || Minecraft.getInstance().options.keyAttack.isDown())) {
            AnimationHelper.cancelAnimation(player);
            Parry.cancel(player);
        }
    }

//    @SubscribeEvent
//    public static void cancelStunnedPlayerAttack(ClientTickEvent.Pre event) {
//        LocalPlayer player = Minecraft.getInstance().player;
//        if (player == null) return;
//        if (player.hasEffect(ModMobEffects.STAGGER)) {
//            if (Minecraft.getInstance().options.keyAttack.consumeClick()) {
//
//            }
//        }
//    }

}
