package net.dndats.hackersandslashers.client.viewport;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.datapacks.enums.ItemCategory;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.dndats.hackersandslashers.handlers.BashKeybindHandler;
import net.dndats.hackersandslashers.handlers.keybinds.ParryKeybindHandler;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.OverlayHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@OnlyIn(Dist.CLIENT)
public class Overlay {

    /** Interpolated contraction progress for the weapon crosshair (0.0 = expanded, 1.0 = contracted). */
    private static float weaponCrosshairContract = 0.0f;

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
        double maxEnergy = 10.0f;
        double scaledEnergy = maxEnergy > 0 ? (currentEnergy / maxEnergy) * 100.0 : 0;
        
        byte stylePoints = net.dndats.hackersandslashers.impl.combat.mechanics.ultimate.UltimateManager.getStylePoints(player);
        
        float alpha = (isStaggered || stylePoints > 0) ? 1.0f : EnergyManager.calculateFadeAlpha();

        OverlayHelper.renderEnergyOverlay(event, scaledEnergy, player, alpha, isStaggered, 0xFFFFFF);
        OverlayHelper.renderStyleMeterOverlay(event, stylePoints, player, alpha);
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
     * Renders the weapon crosshair overlay when the player is holding a pure weapon (not a weapon-tool)
     * that has a registered preset. The crosshair corners contract smoothly when aiming directly at
     * a mob within attack range.
     */
    public static void renderWeaponCrosshair(RenderGuiEvent.Pre event) {
        if (!Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;

        Player player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator()) return;

        ItemStack mainHand = player.getMainHandItem();

        // Must have a preset, be a melee weapon, and NOT be a weapon-tool
        if (!isHoldingWeaponWithCrosshair(mainHand)) return;

        // Only contract when aiming directly at a living target within weapon range
        boolean aimingAtTarget = isAimingAtMobInRange(player, mainHand);

        // Frame-rate independent interpolation using exponential decay
        float dt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float perTickSpeed = 0.15f;
        float lerpFactor = 1.0f - (float) Math.pow(1.0f - perTickSpeed, dt);

        float target = aimingAtTarget ? 1.0f : 0.0f;
        weaponCrosshairContract += (target - weaponCrosshairContract) * lerpFactor;

        // Snap to target to avoid floating point drift
        if (Math.abs(weaponCrosshairContract - target) < 0.001f) {
            weaponCrosshairContract = target;
        }

        OverlayHelper.renderWeaponCrosshairOverlay(event, player, weaponCrosshairContract);
    }

    /**
     * Checks if the given item qualifies for the weapon crosshair:
     * - Has a resolved preset (not null)
     * - Is a melee weapon
     * - Is NOT classified as a WEAPON_TOOL (e.g. axes)
     */
    public static boolean isHoldingWeaponWithCrosshair(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (ItemHelper.resolvePresetStats(stack) == null) return false;
        if (!ItemHelper.isMeleeWeapon(stack)) return false;
        return ItemHelper.getItemCategory(stack) != ItemCategory.WEAPON_TOOL;
    }

    /**
     * Checks if the player is directly aiming at a living entity (via crosshair pick)
     * that is within the weapon's effective attack range, using the mod's ATTACK_REACH attribute.
     */
    private static boolean isAimingAtMobInRange(Player player, ItemStack weapon) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.crosshairPickEntity instanceof LivingEntity target)) return false;
        if (!target.isAlive() || target.isSpectator()) return false;

        double reachBonus = player.getAttributeValue(ModAttributes.ATTACK_REACH);

        float weaponRange = 0.0f;
        net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride override = ItemHelper.resolvePresetStats(weapon);
        if (override != null && override.hitboxData != null) {
            org.joml.Vector3f hitboxEnd = override.hitboxData.getHitboxEnd();
            if (hitboxEnd != null) {
                weaponRange = hitboxEnd.y;
            }
        }

        double attackRange = reachBonus + weaponRange;

        return attackRange > 0 && player.distanceTo(target) <= attackRange;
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

