package net.dndats.hackersandslashers.client.viewport;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.dndats.hackersandslashers.handlers.BashKeybindHandler;
import net.dndats.hackersandslashers.handlers.keybinds.ParryKeybindHandler;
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
        Player player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator() || player.isCreative()) return;

        boolean isStaggered = player.hasEffect(ModMobEffects.STAGGER);

        double currentEnergy = EnergyManager.getCurrentEnergy();
        float alpha = isStaggered ? 1.0f : EnergyManager.calculateFadeAlpha();

        String texturePath = getEnergyOverlayTexture(currentEnergy);

        OverlayHelper.renderEnergyOverlay(event, texturePath, player, alpha, isStaggered);
    }

    public static void renderCooldownOverlay(RenderGuiEvent.Pre event) {
        Player player = Minecraft.getInstance().player;
        double parryCooldownPercent = ParryKeybindHandler.getCurrentParryCooldownPercent();
        double bashCooldownPercent = BashKeybindHandler.getCurrentBashCooldownPercent();

        if (Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            if (ItemHelper.isHoldingParryItem(player) && !ItemHelper.isHoldingBashItem(player)
                    && ServerConfig.ENABLE_PARRY_SYSTEM.get()
                    && parryCooldownPercent < 100) {

                String texturePath = getParryCooldownOverlayTexture(parryCooldownPercent);
                OverlayHelper.renderUpperCooldownOverlay(event, texturePath, player);

                String baseCdPath = "hackersandslashers:textures/screens/parry/parry_cd_100.png";
                OverlayHelper.renderBaseCooldownOverlay(event, baseCdPath, player);

            } else if (ItemHelper.isHoldingBashItem(player)
                    && ServerConfig.ENABLE_BASH_SYSTEM.get()
                    && bashCooldownPercent < 100) {

                String texturePath = getBashCooldownOverlayTexture(bashCooldownPercent);
                OverlayHelper.renderUpperCooldownOverlay(event, texturePath, player);

                String baseCdPath = "hackersandslashers:textures/screens/bash/bash_cd_100.png";
                OverlayHelper.renderBaseCooldownOverlay(event, baseCdPath, player);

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

    public static String getEnergyOverlayTexture(double cooldown) {
        int[] thresholds = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20};
        String basePath = "hackersandslashers:textures/screens/energy/energy_";

        for (int threshold : thresholds) {
            if (cooldown <= threshold) {
                return basePath + threshold + ".png";
            }
        }

        return basePath + "0.png";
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
