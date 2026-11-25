package net.dndats.hackersandslashers.client.gui;

import com.mojang.blaze3d.platform.Window;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.handlers.keybinds.DefenseKeybindHandler;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.defense.DefenseManager;
import net.dndats.hackersandslashers.impl.combat.resources.style.StyleResourceHelper;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.utils.helper.CombatHudHelper;
import net.dndats.hackersandslashers.utils.helper.CombatHudHelper.MaskedTexture;
import net.dndats.hackersandslashers.utils.helper.CombatHudKeybindHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Client manager centralizing logic, state evaluation, cooldown tracking,
 * and layout positioning for the weapon Combat HUD.
 */
@OnlyIn(Dist.CLIENT)
public class CombatHudManager {

    /**
     * Determines whether the Combat HUD should be displayed for the given player.
     *
     * @param player The local client player instance.
     * @return True if the player is holding a combat item and the HUD is enabled.
     */
    public static boolean shouldRender(Player player) {
        if (player == null || player.isSpectator()) {
            return false;
        }
        if (!ClientConfig.ENABLE_COMBAT_HUD.get()) {
            return false;
        }
        return ItemHelper.isHoldingCombatItem(player);
    }

    /**
     * Evaluates cooldown states, resolves weapon abilities and ultimate metrics,
     * calculates scalable layout coordinates, and renders the Combat HUD.
     *
     * @param event The RenderGuiEvent.Pre event intercepting GUI rendering.
     */
    public static void render(RenderGuiEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (!shouldRender(player)) {
            return;
        }

        ItemStack mainHand = player.getMainHandItem();
        CombatItem override = ItemHelper.resolveScriptStats(mainHand, player);

        Window window = mc.getWindow();
        double scale = window.getGuiScale();
        int screenWidth = (int) (window.getScreenWidth() / scale);
        int screenHeight = (int) (window.getScreenHeight() / scale);

        int offsetX = ClientConfig.COMBAT_HUD_OFFSET_X.get();
        int offsetY = ClientConfig.COMBAT_HUD_OFFSET_Y.get();
        int hudX = (screenWidth / 2) + offsetX;
        int hudY = screenHeight + offsetY;

        GuiGraphics guiGraphics = event.getGuiGraphics();

        // 1. Resolve Power Attack Cooldown / Charging
        ClientCombatState state = ComboManager.getState(player);
        float powerAttackProgress = 1.0f;
        if (state != null) {
            if (state.isPowerAttackCharging) {
                int heldTicks = Math.max(0, player.tickCount - state.pressStartTick);
                powerAttackProgress = Math.clamp((float) heldTicks / 7.0f, 0.0f, 1.0f);
            } else if (state.attackSlowdownTicks > 0 && state.maxAttackSlowdownDuration > 0) {
                powerAttackProgress = 1.0f - Math.clamp((float) state.attackSlowdownTicks / state.maxAttackSlowdownDuration, 0.0f, 1.0f);
            }
        }

        // 2. Resolve Parry Cooldown
        int curParryCd = DefenseKeybindHandler.getCurrentParryCooldown();
        int maxParryCd = DefenseManager.getCooldown(player, mainHand);
        float parryProgress = maxParryCd <= 0 ? 1.0f : Math.clamp((float) curParryCd / maxParryCd, 0.0f, 1.0f);

        // 3. Resolve Ultimate
        boolean hasUltimate = (override != null && override.ultimateId != null);
        Ability ultimate = hasUltimate ? AbilityLoader.INSTANCE.getAbility(override.ultimateId) : null;

        // 4. Resolve High-Density Masked Textures
        MaskedTexture powerAttackIcon = CombatHudHelper.getMaskedTexture(
                CombatHudHelper.DEFAULT_POWER_ATTACK_ICON, CombatHudHelper.ABILITY_BG);
        MaskedTexture blockIcon = CombatHudHelper.getMaskedTexture(
                CombatHudHelper.DEFAULT_BLOCK_ICON, CombatHudHelper.ABILITY_BG);

        if (hasUltimate) {
            renderWithUltimate(guiGraphics, hudX, hudY, player, ultimate, powerAttackIcon, blockIcon, powerAttackProgress, parryProgress);
        } else {
            renderWithoutUltimate(guiGraphics, hudX, hudY, powerAttackIcon, blockIcon, powerAttackProgress, parryProgress);
        }
    }

    /**
     * Renders the default 2-slot Combat HUD (Power Attack + Parry) without an ultimate slot.
     *
     * @param guiGraphics         GuiGraphics render instance.
     * @param hudX                Top-left X coordinate of the HUD frame.
     * @param hudY                Top-left Y coordinate of the HUD frame.
     * @param powerAttackIcon     High-density masked power attack icon.
     * @param blockIcon           High-density masked parry / block icon.
     * @param powerAttackProgress Power attack cooldown/charge progress (0.0 to 1.0).
     * @param parryProgress       Parry cooldown progress (0.0 to 1.0).
     */
    private static void renderWithoutUltimate(GuiGraphics guiGraphics, int hudX, int hudY,
                                             MaskedTexture powerAttackIcon, MaskedTexture blockIcon,
                                             float powerAttackProgress, float parryProgress) {
        int trayWidth = 52;
        CombatHudHelper.drawThreeSlice(guiGraphics, CombatHudHelper.BACKGROUND, hudX, hudY, trayWidth, 17, 52, 17, 4, 6);

        // Slot 0: Power Attack (15x15)
        CombatHudHelper.renderSlot(guiGraphics, hudX + 5, hudY - 3, 15,
                CombatHudHelper.ABILITY_BG, CombatHudHelper.ABILITY_RING, powerAttackIcon, powerAttackProgress);

        // Slot 1: Parry / Block (15x15)
        CombatHudHelper.renderSlot(guiGraphics, hudX + 23, hudY - 3, 15,
                CombatHudHelper.ABILITY_BG, CombatHudHelper.ABILITY_RING, blockIcon, parryProgress);

        float badgeCenterY = hudY + CombatHudKeybindHelper.DEFAULT_BADGE_ROW_OFFSET;
        CombatHudKeybindHelper.renderKeybindBadge(guiGraphics, hudX + 5, 15, badgeCenterY, "power_attack");
        CombatHudKeybindHelper.renderKeybindBadge(guiGraphics, hudX + 23, 15, badgeCenterY, "defense");
    }

    /**
     * Renders the expanded Combat HUD with an Ultimate slot anchored on the left.
     *
     * @param guiGraphics         GuiGraphics render instance.
     * @param hudX                Top-left X coordinate of the HUD frame.
     * @param hudY                Top-left Y coordinate of the HUD frame.
     * @param player              Player instance for retrieving Style Points.
     * @param ultimate            Resolved {@link Ability} ultimate definition.
     * @param powerAttackIcon     High-density masked power attack icon.
     * @param blockIcon           High-density masked parry / block icon.
     * @param powerAttackProgress Power attack cooldown/charge progress (0.0 to 1.0).
     * @param parryProgress       Parry cooldown progress (0.0 to 1.0).
     */
    private static void renderWithUltimate(GuiGraphics guiGraphics, int hudX, int hudY,
                                          Player player, Ability ultimate,
                                          MaskedTexture powerAttackIcon, MaskedTexture blockIcon,
                                          float powerAttackProgress, float parryProgress) {
        byte stylePoints = StyleResourceHelper.getStylePoints(player);
        int reqPoints = (ultimate != null) ? ultimate.getRequiredStylePoints() : 100;
        float ultimateProgress = reqPoints <= 0 ? 1.0f : Math.clamp((float) stylePoints / reqPoints, 0.0f, 1.0f);

        String ultIconSource = (ultimate != null) ? ultimate.getIcon() : null;
        MaskedTexture ultIcon = CombatHudHelper.getMaskedTexture(ultIconSource, CombatHudHelper.ULTIMATE_BG);

        // Tray starts tucked behind the right half of the 21x21 ultimate circle
        int trayX = hudX + 11;
        int trayWidth = 51;
        CombatHudHelper.drawThreeSlice(guiGraphics, CombatHudHelper.BACKGROUND, trayX, hudY, trayWidth, 17, 52, 17, 4, 6);

        // Standard Ability Slots (raised above tray)
        CombatHudHelper.renderSlot(guiGraphics, hudX + 24, hudY - 3, 15,
                CombatHudHelper.ABILITY_BG, CombatHudHelper.ABILITY_RING, powerAttackIcon, powerAttackProgress);

        CombatHudHelper.renderSlot(guiGraphics, hudX + 42, hudY - 3, 15,
                CombatHudHelper.ABILITY_BG, CombatHudHelper.ABILITY_RING, blockIcon, parryProgress);

        // Ultimate Slot (21x21, vertically centered with the 15x15 ability slots)
        CombatHudHelper.renderSlot(guiGraphics, hudX, hudY - 6, 21,
                CombatHudHelper.ULTIMATE_BG, CombatHudHelper.ULTIMATE_RING, ultIcon, ultimateProgress);

        float badgeCenterY = hudY + CombatHudKeybindHelper.DEFAULT_BADGE_ROW_OFFSET;
        CombatHudKeybindHelper.renderKeybindBadge(guiGraphics, hudX + 24, 15, badgeCenterY, "power_attack");
        CombatHudKeybindHelper.renderKeybindBadge(guiGraphics, hudX + 42, 15, badgeCenterY, "defense");
        if (ultimate != null) {
            CombatHudKeybindHelper.renderAbilityKeybindBadge(guiGraphics, hudX, 21, badgeCenterY, ultimate);
        } else {
            CombatHudKeybindHelper.renderKeybindBadge(guiGraphics, hudX, 21, badgeCenterY, "ultimate");
        }
    }
}
