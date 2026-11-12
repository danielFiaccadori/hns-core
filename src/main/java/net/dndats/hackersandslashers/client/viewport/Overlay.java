package net.dndats.hackersandslashers.client.viewport;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.gui.EnergyBarPositionScreen;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.dndats.hackersandslashers.handlers.keybinds.ParryKeybindHandler;
import net.dndats.hackersandslashers.impl.combat.mechanics.ultimate.UltimateManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.OverlayHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@OnlyIn(Dist.CLIENT)
public class Overlay {

    /**
     * Renders the detection overlay in the Crosshair style (change in the clientConfig menu if necessary).
     * @param event The event triggered to display the overlay.
     */

    public static void renderStealthOMeter(RenderGuiEvent.Pre event) {
        if (ClientConfig.STEALTHO_METER_STYLE.get() != StealthoMeterStyle.DISABLED &&
                Minecraft.getInstance().options.getCameraType().isFirstPerson() && ServerConfig.ENABLE_STEALTH_SYSTEM.get()) {
            Player player = Minecraft.getInstance().player;
            if (player == null || !canRender(player)) return;

            double visibilityLevel = StealthClientManager.getCurrentAnimatedValue();

            String texturePath = getStealthOMeterOverlayTexture(visibilityLevel, player);
            OverlayHelper.renderStealthOMeterOverlay(event, texturePath, player);
        }
    }

    public static void renderEnergyOverlay(RenderGuiEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof EnergyBarPositionScreen) return;

        Player player = mc.player;
        if (player == null || player.isSpectator() || player.isCreative()) return;

        boolean isStaggered = player.hasEffect(ModMobEffects.STAGGER);

        double currentEnergy = EnergyManager.getCurrentEnergy();
        double maxEnergy = 10.0f;
        double scaledEnergy = maxEnergy > 0 ? (currentEnergy / maxEnergy) * 100.0 : 0;
        
        byte stylePoints = UltimateManager.getStylePoints(player);

        int energyOffsetX = ClientConfig.ENERGY_BAR_OFFSET_X.get();
        int energyOffsetY = ClientConfig.ENERGY_BAR_OFFSET_Y.get();
        int styleOffsetX = ClientConfig.STYLE_METER_OFFSET_X.get();
        int styleOffsetY = ClientConfig.STYLE_METER_OFFSET_Y.get();

        boolean isDocked = Math.abs(styleOffsetX - energyOffsetX) <= 2
                        && Math.abs(styleOffsetY - (energyOffsetY - 6)) <= 2;

        float energyAlpha;
        if (isDocked) {
            // When docked above energy bar, energy bar remains visible as long as style points > 0
            energyAlpha = (isStaggered || stylePoints > 0) ? 1.0f : EnergyManager.calculateFadeAlpha();
        } else {
            // When separated, energy bar fades independently
            energyAlpha = isStaggered ? 1.0f : EnergyManager.calculateFadeAlpha();
        }

        float styleAlpha = 1.0f;

        if (energyAlpha > 0.001f) {
            OverlayHelper.renderEnergyOverlay(event, scaledEnergy, player, energyAlpha, isStaggered, 0xFFFFFF);
        }
        OverlayHelper.renderStyleMeterOverlay(event, stylePoints, player, styleAlpha);
    }

    public static void renderCooldownOverlay(RenderGuiEvent.Pre event) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;

        if (CrosshairClientManager.shouldRender(player)) {
            CrosshairClientManager.CrosshairProfile profile = CrosshairClientManager.getActiveProfile();
            if (profile != null) {
                double percent = CrosshairClientManager.getActiveCooldownPercent(player);
                OverlayHelper.renderDynamicCrosshair(event, profile.texture(), player, percent);
            }
        }
    }

    /**
     * Determines if the overlay can render based on the player's state.
     * @param player The player instance.
     * @return true if the player is sneaking; false otherwise.
     */

    private static boolean canRender(Player player) {
        return player.isCrouching();
    }

    public static String getParryCooldownOverlayTexture(double cooldown) {
        int[] thresholds = {0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100};
        String basePath = "hackersandslashers:textures/screens/parry/parry_cd_";

        for (int threshold : thresholds) {
            if (cooldown <= threshold) {
                return basePath + threshold + ".png";
            }
        }

        return basePath + "100.png";
    }

    public static String getBashCooldownOverlayTexture(double cooldown) {
        int[] thresholds = {0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100};
        String basePath = "hackersandslashers:textures/screens/bash/bash_cd_";

        for (int threshold : thresholds) {
            if (cooldown <= threshold) {
                return basePath + threshold + ".png";
            }
        }

        return basePath + "100.png";
    }



    public static String getStealthOMeterOverlayTexture(double visibilityLevel, Player player) {
        int[] thresholds = {10, 20, 30, 40, 50, 60, 70, 80, 90};
        String basePath;

        if (ClientConfig.STEALTHO_METER_STYLE.get() == StealthoMeterStyle.CROSSHAIR) {
            basePath = "hackersandslashers:textures/screens/crosshair/alert_";
        } else {
            basePath = "hackersandslashers:textures/screens/legacy/alert_";
        }

        for (int threshold : thresholds) {
            if (visibilityLevel <= threshold) {
                return basePath + threshold + ".png";
            } else if (visibilityLevel >= 90 && DebugManager.isPlayerTargetForAnyMob(player)) {
                return basePath + "target.png";
            }
        }

        return basePath + "90.png";
    }

}
