package net.dndats.hackersandslashers.handlers.keybinds;

import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.utils.SpamTracker;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.defense.DefenseManager;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Handles the defense action keybind and its cooldown on the client.
 */
@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class DefenseKeybindHandler {

    private static final int MIN_DEFENSE_HOLD_TICKS = 6;
    private static int currentDefenseCooldown = 0;
    private static boolean wasHoldingDefense = false;
    private static int minDefenseHoldTicks = 0;

    public static void setCurrentParryCooldown(int currentCooldown) {
        currentDefenseCooldown = currentCooldown;
    }

    public static int getCurrentParryCooldown() {
        return currentDefenseCooldown;
    }

    @SubscribeEvent
    public static void onEntityDefense(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (currentDefenseCooldown < DefenseManager.getCooldown(player, player.getWeaponItem())
                && !player.hasEffect(ModMobEffects.STAGGER)) {
            currentDefenseCooldown++;
        }

        if (minDefenseHoldTicks > 0) {
            minDefenseHoldTicks--;
        }

        boolean holdingNow = ModKeybinds.DEFENSE.isDown();
        boolean pressedThisTick = ModKeybinds.DEFENSE.consumeClick() || (holdingNow && !wasHoldingDefense);

        if (pressedThisTick && ServerConfig.ENABLE_PARRY_SYSTEM.get()) {
            SpamTracker.trackAction("PARRY");
            if (DefenseManager.canDefend(player)) {
                if (currentDefenseCooldown >= DefenseManager.getCooldown(player, player.getWeaponItem())) {
                    currentDefenseCooldown = 0;
                    minDefenseHoldTicks = MIN_DEFENSE_HOLD_TICKS;

                    ComboManager.performFeint(player);
                    DefenseManager.triggerDefensive(player, true);
                    Animator.playDefenseAnimation(player);
                }
            }
        }

        if (!holdingNow && minDefenseHoldTicks <= 0 && PlayerHelper.isParrying(player)) {
            Animator.cancelAnimation(player, PlayerAnimator.DEFENSE_LAYER);
            DefenseManager.triggerDefensive(player, false);
        }

        wasHoldingDefense = holdingNow;
    }

    public static double getCurrentParryCooldownPercent() {
        if (Minecraft.getInstance().player == null) return 0;
        int maxCooldown = DefenseManager.getCooldown(Minecraft.getInstance().player, Minecraft.getInstance().player.getWeaponItem());
        return maxCooldown == 0 ? 0 : (double) currentDefenseCooldown / maxCooldown * 100;
    }

    @SubscribeEvent
    public static void cancelDefenseOnAttack(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !PlayerHelper.isParrying(player)) return;

        if (player.isCrouching()) {
            minDefenseHoldTicks = 0;
            Animator.cancelAnimation(player, PlayerAnimator.DEFENSE_LAYER);
            DefenseManager.cancel(player);
            return;
        }

        if (Minecraft.getInstance().options.keyAttack.consumeClick()
                || Minecraft.getInstance().options.keyAttack.isDown()) {
            minDefenseHoldTicks = 0;
            Animator.cancelAnimation(player, PlayerAnimator.DEFENSE_LAYER);
            DefenseManager.cancel(player);
        }
    }

}

