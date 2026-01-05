package net.dndats.hackersandslashers.handlers.keybinds;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.mechanics.parry.ParryManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hackersandslashers.utils.helper.Animator;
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
    private static boolean wasHoldingParry = false;

    public static void setCurrentParryCooldown(int currentCooldown) {
        currentParryCooldown = currentCooldown;
    }

    public static int getCurrentParryCooldown() {
        return currentParryCooldown;
    }

    @SubscribeEvent
    public static void onEntityParry(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (currentParryCooldown < ParryManager.getCooldown(player, player.getWeaponItem())
                && !player.hasEffect(ModMobEffects.STAGGER)) {
            currentParryCooldown++;
        }

        if (ModKeybinds.PARRY.consumeClick() && HackersAndSlashers.serverConfig.enable_parry_system) {
            float energyCost = 2;

            if (ParryManager.canParry(player) && !Minecraft.getInstance().options.keyAttack.isDown()) {
                if (currentParryCooldown >= ParryManager.getCooldown(player, player.getWeaponItem())) {
                    if (EnergyHelper.tryConsume(player, energyCost)) {
                        currentParryCooldown = 0;

                        Animator.playParryAnimation(player);
                        ParryManager.triggerDefensive(10, player, true);

                        float energyToConsume = 2;
                        EnergyManager.consumeEnergy(energyToConsume);
                    }
                }
            }
        }

        boolean holdingNow = ModKeybinds.PARRY.isDown();
        if (wasHoldingParry && !holdingNow && PlayerHelper.isParrying(player)) {
            Animator.cancelAnimation(player);
            ParryManager.triggerDefensive(0, player, false);
        }

        wasHoldingParry = holdingNow;
    }

    public static double getCurrentParryCooldownPercent() {
        if (Minecraft.getInstance().player == null) return 0;
        int maxCooldown = ParryManager.getCooldown(Minecraft.getInstance().player, Minecraft.getInstance().player.getWeaponItem());
        return maxCooldown == 0 ? 0 : (double) currentParryCooldown / maxCooldown * 100;
    }

    @SubscribeEvent
    public static void cancelParryOnAttack(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (player.isCrouching()) {
            // TODO: cancelar também a animação (é executada enquanto o jogador está agaixado, mas o parry é cancelado com sucesso)
            ParryManager.cancel(player);
        }

        if (PlayerHelper.isParrying(player) && (Minecraft.getInstance().options.keyAttack.consumeClick()
                || Minecraft.getInstance().options.keyAttack.isDown())) {
            Animator.cancelAnimation(player);
            ParryManager.cancel(player);
        }
    }

}
