package net.dndats.hackersandslashers.handlers;


import com.mojang.datafixers.util.Either;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.client.viewport.Overlay;
import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.datapacks.WeaponHandedness;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.defense.break_free.BreakFreeManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hackersandslashers.impl.tooltips.HandednessTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.StatTooltipComponent;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ClientHandler {

    @SubscribeEvent
    public static void handleAttackInput(InputEvent.MouseButton.Pre event) {
        try {
            ComboManager.handleInput(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void handleBreakFree(InputEvent.MouseButton.Pre event) {
        try {
            BreakFreeManager.breakFree(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onGatherTooltipComponents(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        Player player = Minecraft.getInstance().player;

        if (player != null && (ItemHelper.isMeleeWeapon(stack) || ItemHelper.isRangedWeapon(stack) || stack.getItem() instanceof ArmorItem)) {
            var tooltipElements = event.getTooltipElements();

            int desiredIndex;
            if (ModList.get().isLoaded("legendarytooltips")) {
                desiredIndex = 3;
            } else {
                desiredIndex = 1;
            }
            int insertionIndex = Math.min(desiredIndex, tooltipElements.size());

            if (ItemHelper.isMeleeWeapon(stack)) {
                WeaponHandedness handedness = ItemHelper.getHandedness(stack);
                event.getTooltipElements().add(insertionIndex, Either.right(new HandednessTooltipComponent(handedness)));

                insertionIndex++;
            }

            event.getTooltipElements().add(insertionIndex, Either.right(new StatTooltipComponent(stack, player)));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void renderOverlay(RenderGuiEvent.Pre event) {
        StealthClientManager.updateAnimation();
        Overlay.renderStealthOMeter(event);
        Overlay.renderCooldownOverlay(event);
        Overlay.renderEnergyOverlay(event);
    }

    @SubscribeEvent
    public static void cancelCrosshairRender(RenderGuiLayerEvent.Pre event) {
        if (Minecraft.getInstance().player == null || !HackersAndSlashers.serverConfig.enable_stealth_system) return;
        if (HackersAndSlashersClient.config.stealtho_meter_style == StealthoMeterStyle.DISABLED) return;

        if (HackersAndSlashersClient.config.stealtho_meter_style == StealthoMeterStyle.CROSSHAIR) {
            if (Minecraft.getInstance().player.isCrouching() && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                if (event.getName() == VanillaGuiLayers.CROSSHAIR) {
                    event.setCanceled(true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void handleFovModifier(ComputeFovModifierEvent event) {
        CameraEffects.handleFovModifier(event);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        CameraEffects.tick();
        ComboManager.handleComboReset(event);
        EnergyManager.updateStaggerTimer();
    }

    @SubscribeEvent
    public static void renderCameraEffects(ViewportEvent.ComputeCameraAngles event) {
        CameraEffects.applyCameraShake(event);
        CameraEffects.applyDodgeBob(event, event.getPartialTick());
    }

}
