package net.dndats.hackersandslashers.handlers;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.config.ServerConfig;


import com.mojang.datafixers.util.Either;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.effects.HitStopManager;
import net.dndats.hackersandslashers.client.effects.SpeedLineRenderer;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.client.viewport.Overlay;
import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hackersandslashers.impl.tooltips.HandednessTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.StatTooltipComponent;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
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
        SpeedLineRenderer.render(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        StealthClientManager.updateAnimation();
        Overlay.renderStealthOMeter(event);
        Overlay.renderCooldownOverlay(event);
        Overlay.renderEnergyOverlay(event);
    }

    @SubscribeEvent
    public static void cancelCrosshairRender(RenderGuiLayerEvent.Pre event) {
        if (Minecraft.getInstance().player == null || !ServerConfig.ENABLE_STEALTH_SYSTEM.get()) return;
        if (ClientConfig.STEALTHO_METER_STYLE.get() == StealthoMeterStyle.DISABLED) return;

        if (ClientConfig.STEALTHO_METER_STYLE.get() == StealthoMeterStyle.CROSSHAIR) {
            if (Minecraft.getInstance().player.isCrouching() && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                if (event.getName() == VanillaGuiLayers.CROSSHAIR) {
                    event.setCanceled(true);
                }
            }
        }
    }


    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        CameraEffects.tick();
        SpeedLineRenderer.tick();
        ComboManager.handleComboReset(event);
        EnergyManager.updateStaggerTimer();
    }

    @SubscribeEvent
    public static void enforceSprintCancellation(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.isSprinting()) {
            boolean shouldCancelSprint = false;

            if (player.isUsingItem()) {
                shouldCancelSprint = true;
            } else {
                var actionLayer = com.zigythebird.playeranim.api.PlayerAnimationAccess.getPlayerAnimationLayer(player, net.dndats.api.animations.PlayerAnimator.ACTION_LAYER);
                var defenseLayer = com.zigythebird.playeranim.api.PlayerAnimationAccess.getPlayerAnimationLayer(player, net.dndats.api.animations.PlayerAnimator.DEFENSE_LAYER);

                if (actionLayer instanceof net.dndats.api.animations.HnSPlayerActionController actCtrl) {
                    if (actCtrl.isActive() && actCtrl.currentAnim != null) {
                        String animPath = actCtrl.currentAnim.getPath();
                        if (!animPath.equals("idle") && !animPath.contains("dash") && !animPath.contains("roll")) {
                            shouldCancelSprint = true;
                        }
                    }
                }
                if (defenseLayer instanceof net.dndats.api.animations.HnSPlayerDefenseController defCtrl) {
                    if (defCtrl.isActive() && defCtrl.currentAnim != null && !defCtrl.currentAnim.getPath().equals("idle")) {
                        shouldCancelSprint = true;
                    }
                }
            }

            if (shouldCancelSprint) {
                player.setSprinting(false);
            }
        }
    }

    // ─── Hit Stop: Timer Tick ──────────────────────────────────────────────────

    /**
     * Decrementa o timer do Hit Stop a cada tick do client.
     * Usa ClientTickEvent.Pre para garantir que o estado é atualizado ANTES
     * de qualquer lógica de animação/render no mesmo frame.
     */
    @SubscribeEvent
    public static void onHitStopTick(ClientTickEvent.Pre event) {
        HitStopManager.tick();
    }

    // ─── Hit Stop: Freeze da Vítima ───────────────────────────────────────────

    /**
     * Intercepta o render de LivingEntities para congelar a pose do modelo
     * da vítima durante o hit stop.
     *
     * IMPORTANTE: NÃO cancela o evento (setCanceled) — isso faria o mob sumir
     * e impediria o DamageFlashLayer de ser renderizado. Em vez disso,
     * sobrescrevemos a WalkAnimationState com o snapshot capturado no trigger,
     * fazendo o modelo virar uma "estátua" com a pose do impacto.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        if (!HitStopManager.isActive()) return;

        LivingEntity entity = event.getEntity();
        if (entity == null || entity != HitStopManager.getFrozenTarget()) return;

        // 1. Congela a interpolação de movimento físico!
        // Impede que o mob deslize para trás com o knockback durante o Hit Stop
        entity.xo = entity.getX();
        entity.yo = entity.getY();
        entity.zo = entity.getZ();

        // 2. Congela a interpolação de rotação (cabeça, corpo e visão)
        entity.yBodyRotO = entity.yBodyRot;
        entity.yHeadRotO = entity.yHeadRot;
        entity.xRotO = entity.getXRot();
        entity.yRotO = entity.getYRot();

        // 3. Trava a animação de andar das pernas e braços
        entity.walkAnimation.setSpeed(0.0f);
    }

    @SubscribeEvent
    public static void renderCameraEffects(ViewportEvent.ComputeCameraAngles event) {
        CameraEffects.applyCameraEffects(event);
    }

}
