package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.animations.HnSPlayerActionController;
import net.dndats.hackersandslashers.animations.HnSPlayerDefenseController;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.HitStopManager;
import net.dndats.hackersandslashers.client.effects.SpeedLineRenderer;
import net.dndats.hackersandslashers.client.effects.vfx.PlayerVfxManager;
import net.dndats.hackersandslashers.client.utils.ClientMovementHelper;
import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.client.utils.WeaponTooltipHelper;
import net.dndats.hackersandslashers.client.gui.InventoryTabManager;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.client.viewport.CrosshairClientManager;
import net.dndats.hackersandslashers.client.viewport.Overlay;
import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.EnvelopmentManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.GatherSkippedAttributeTooltipsEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.mojang.math.Axis;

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
    public static void onScreenOpen(ScreenEvent.Opening event) {
        if (event.getNewScreen() != null) {
            ComboManager.cancelCharge(ClientUtils.getClientPlayer());
        }
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        InventoryTabManager.onScreenInit(event.getScreen(), event::addListener);
    }

    @SubscribeEvent
    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        InventoryTabManager.onScreenRenderPre(event.getScreen());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onItemTooltipHigh(ItemTooltipEvent event) {
        WeaponTooltipHelper.injectPairedEnchantments(event);
    }

    @SubscribeEvent
    public static void onGatherSkippedAttributeTooltips(GatherSkippedAttributeTooltipsEvent event) {
        WeaponTooltipHelper.skipVanillaAttributeTooltips(event);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onItemTooltip(ItemTooltipEvent event) {
        WeaponTooltipHelper.stripFallbackVanillaAttributes(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onGatherTooltipComponents(RenderTooltipEvent.GatherComponents event) {
        WeaponTooltipHelper.applyGatherComponents(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void renderOverlay(RenderGuiEvent.Pre event) {
        SpeedLineRenderer.render(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        StealthClientManager.updateAnimation();
        Overlay.renderStealthOMeter(event);
        Overlay.renderCooldownOverlay(event);
        Overlay.renderEnergyOverlay(event);
        Overlay.renderCombatHud(event);
        CameraEffects.renderDamageVignette(event);
    }

    @SubscribeEvent
    public static void cancelCrosshairRender(RenderGuiLayerEvent.Pre event) {
        if (event.getName() != VanillaGuiLayers.CROSSHAIR) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        if (CrosshairClientManager.shouldRender(mc.player) && mc.options.getCameraType().isFirstPerson()) {
            event.setCanceled(true);
            return;
        }

        if (!ServerConfig.ENABLE_STEALTH_SYSTEM.get()) return;
        if (ClientConfig.STEALTHO_METER_STYLE.get() == StealthoMeterStyle.DISABLED) return;

        if (ClientConfig.STEALTHO_METER_STYLE.get() == StealthoMeterStyle.CROSSHAIR) {
            if (mc.player.isCrouching() && mc.options.getCameraType().isFirstPerson()) {
                event.setCanceled(true);
            }
        }
    }


    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        CameraEffects.tick();
        SpeedLineRenderer.tick();
        ComboManager.handleComboReset(event);
        EnergyManager.updateStaggerTimer();
        EnvelopmentManager.tickClient();
        PlayerVfxManager.tick();
    }

    private static boolean wasOnGround = true;
    private static double lastYMotion = 0;

    @SubscribeEvent
    public static void checkLanding(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (!wasOnGround && player.onGround()) {
            if (lastYMotion < -0.3) {
                spawnLandingParticles(player);
            }
        }
        
        wasOnGround = player.onGround();
        lastYMotion = player.getDeltaMovement().y;
    }

    private static void spawnLandingParticles(LocalPlayer player) {
        int count = 12 + player.getRandom().nextInt(5); // 12 to 16 particles
        double radius = 0.5;
        
        for (int i = 0; i < count; i++) {
            // Randomize angle completely for a natural clumpy distribution
            double angle = player.getRandom().nextDouble() * 2 * Math.PI;
            
            double offsetX = Math.cos(angle) * radius;
            double offsetZ = Math.sin(angle) * radius;
            
            // Reduced speed significantly so it travels max 1.5 blocks
            double speed = 0.005; 
            double vx = Math.cos(angle) * speed;
            double vz = Math.sin(angle) * speed;
            double vy = 0.02 + player.getRandom().nextDouble() * 0.03;
            
            player.level().addParticle(
                ModParticles.ACTION_SMOKE.get(),
                player.getX() + offsetX, player.getY(), player.getZ() + offsetZ,
                vx, vy, vz
            );
        }
    }

    @SubscribeEvent
    public static void enforceSprintCancellation(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        
        if (PlayerHelper.isMounted(player)) {
            boolean sprintKeyDown = Minecraft.getInstance().options.keySprint.isDown();
            if (sprintKeyDown && player.input.forwardImpulse > 0) {
                player.setSprinting(true);
            } else {
                player.setSprinting(false);
            }
        }

        if (player.isSprinting()) {
            boolean shouldCancelSprint = false;

            if (player.isUsingItem()) {
                shouldCancelSprint = true;
            } else {
                var actionLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ACTION_LAYER);
                var defenseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.DEFENSE_LAYER);

                if (actionLayer instanceof HnSPlayerActionController actCtrl) {
                    if (actCtrl.isActive() && actCtrl.currentAnim != null) {
                        String animPath = actCtrl.currentAnim.getPath();
                        if (!animPath.equals("idle") && !animPath.contains("dash") && !animPath.contains("roll")) {
                            shouldCancelSprint = true;
                        }
                    }
                }
                if (defenseLayer instanceof HnSPlayerDefenseController defCtrl) {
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

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onRenderPlayerGrapple(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof LocalPlayer player) {
            ClientCombatState state = ComboManager.getState(player);
            if (state != null && state.grappledEntity != null && state.grappledEntity.isAlive()) {
                float partialTick = event.getPartialTick();
                double renderX = Mth.lerp(partialTick, player.xo, player.getX());
                double renderY = Mth.lerp(partialTick, player.yo, player.getY());
                double renderZ = Mth.lerp(partialTick, player.zo, player.getZ());

                Vec3 idealPos = ClientMovementHelper.getInterpolatedGrapplePos(state.grappledEntity, state.grappleLocalOffset, partialTick);
                double dx = idealPos.x - renderX;
                double dy = idealPos.y - renderY;
                double dz = idealPos.z - renderZ;

                event.getPoseStack().translate(dx, dy, dz);

                if (state.attachedBonePath != null) {
                    float roll = state.targetBoneRoll;
                    float pitch = state.targetBonePitch;
                    if (Math.abs(roll) > 0.1f || Math.abs(pitch) > 0.1f) {
                        // Tilted around the waist/center of the player (approx 1.0 block high)
                        event.getPoseStack().translate(0.0, 1.0, 0.0);
                        
                        // Minecraft's entity model renders Pitch inverted (positive = down), so we negate it for the visual model
                        event.getPoseStack().mulPose(Axis.XP.rotationDegrees(-pitch));
                        event.getPoseStack().mulPose(Axis.ZP.rotationDegrees(roll));
                        
                        event.getPoseStack().translate(0.0, -1.0, 0.0);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void renderCameraEffects(ViewportEvent.ComputeCameraAngles event) {
        CameraEffects.applyCameraEffects(event);
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        CameraEffects.applyFovEffects(event);
    }

    /**
     * Intercepts post-tick processing on client-side player entities to maintain
     * deterministic body axis alignment during attacks and manage flinch/stagger cancellations.
     *
     * @param event The entity post-tick event.
     */
    @SubscribeEvent
    public static void onEntityTickClient(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof AbstractClientPlayer player) {
            if (CombatHelper.isAttacking(player)) {
                PlayerHelper.alignPlayerAxis(player);
            }

            if (player instanceof LocalPlayer localPlayer) {
                if (localPlayer.hasEffect(ModMobEffects.STAGGER) || localPlayer.hasEffect(ModMobEffects.FLINCH)) {
                    var state = ComboManager.getState(localPlayer);
                    if (state.isPowerAttackCharging || state.currentMoveId != null || state.pressStartTick != -1) {
                        Animator.cancelAnimation(localPlayer, PlayerAnimator.ACTION_LAYER);
                        Animator.cancelAnimation(localPlayer, PlayerAnimator.ATTACK_LAYER);
                        BladeTracker.forceStopAttack();
                        state.resetCharge();
                        state.currentMoveId = null;
                        state.attackSlowdownTicks = 0;
                    }
                }
            }
        }
    }

}
