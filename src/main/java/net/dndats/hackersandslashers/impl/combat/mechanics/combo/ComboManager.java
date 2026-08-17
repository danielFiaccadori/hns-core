package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import net.dndats.api.animations.HnSPlayerAttackController;
import net.dndats.api.animations.PlayerAnimator;
import net.dndats.api.helper.AnimationHelper;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.common.data.WeaponStatsData;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketStartPowerAttack;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.dndats.hackersandslashers.datapacks.models.MoveDefinition;
import net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.impl.combat.mechanics.defense.break_free.BreakFreeManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.mixin.invoker.AttackInvoker;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import net.dndats.hackersandslashers.impl.combat.mechanics.bash.BashManager;
import net.dndats.hackersandslashers.handlers.BashKeybindHandler;
import net.dndats.hackersandslashers.datapacks.enums.WeaponMaterial;
import net.dndats.hackersandslashers.impl.tooltips.WeaponWeight;
import net.dndats.hackersandslashers.datapacks.models.SoundLayer;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import java.util.List;
import java.util.ArrayList;


import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ComboManager {

    private static final Map<Integer, ClientCombatState> STATES = new ConcurrentHashMap<>();

    public static ClientCombatState getState(Player player) {
        if (player == null) return new ClientCombatState();
        return STATES.computeIfAbsent(player.getId(), k -> new ClientCombatState());
    }

    private static final int MAX_LAST_ATTACK_COMBO_DURATION = 80;
    
    private static final int POWER_ATTACK_HOLD_TICKS = 7;
    private static final int VISUAL_CHARGE_DELAY_TICKS = 4;

    private static final float MAX_SLOW_PENALTY = 0.2f;
    private static final int MAX_CHARGE_TICKS_FOR_PENALTY = 40;
    private static final int MAX_CHARGE_HOLD_TICKS = 100;

    private static final float MIN_ATTACK_SPEED = 0.1f;

    @OnlyIn(Dist.CLIENT)
    public static void handleInput(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        ClientCombatState state = getState(mc.player);

        if (event.getButton() == 0) {
            if (mc.player.hasEffect(ModMobEffects.STAGGER)) {
                if (event.getAction() == GLFW.GLFW_PRESS) {
                    BreakFreeManager.tryBreakFree(mc.player);
                }
                event.setCanceled(true);
                return;
            }

            if (!ItemHelper.isHoldingParryItem(mc.player)) return;

            if (event.getAction() == GLFW.GLFW_PRESS) {
                if (BashManager.canBash(mc.player)) {
                    BashKeybindHandler.tryExecuteBash((LocalPlayer) mc.player);
                    event.setCanceled(true);
                    return;
                }

                if (PlayerHelper.isParrying(mc.player)) {
                    net.dndats.hackersandslashers.impl.combat.mechanics.defense.parry.ParryManager.cancel(mc.player);
                    mc.player.stopUsingItem();
                    
                    state.isNextAttackPowerAttack = false;
                    ((AttackInvoker) mc).invokeStartAttack();
                    state.resetCharge();
                    event.setCanceled(true);
                    return;
                }

                state.pressStartTick = mc.player.tickCount;
                state.isNextAttackPowerAttack = false;
                event.setCanceled(true);
            } else if (event.getAction() == GLFW.GLFW_RELEASE) {
                if (state.pressStartTick != -1) {
                    int holdDurationTicks = mc.player.tickCount - state.pressStartTick;
                    
                    if (state.isPowerAttackCharging) {
                        var override = ItemHelper.resolvePresetStats(mc.player.getMainHandItem());
                        if (override != null && override.powerAttack != null && override.powerAttack.triggerOnFall) {
                            state.isWaitingForFallAttack = true;
                            state.fallAttackThreshold = override.powerAttack.fallAttackThreshold;
                            
                            net.minecraft.world.phys.Vec3 totalImpulse = mc.player.getDeltaMovement();
                            boolean hasImpulse = false;

                            if (override.powerAttack.jumpImpulseStrength > 0.0f && !mc.player.onGround()) {
                                totalImpulse = totalImpulse.add(0, override.powerAttack.jumpImpulseStrength, 0);
                                hasImpulse = true;
                            }
                            
                            if (override.powerAttack.dashImpulseStrength > 0.0f && mc.player.input.up) {
                                net.minecraft.world.phys.Vec3 look = mc.player.getLookAngle();
                                net.minecraft.world.phys.Vec3 dashVec = mc.player.onGround() 
                                    ? new net.minecraft.world.phys.Vec3(look.x, 0.0, look.z).normalize().scale(override.powerAttack.dashImpulseStrength)
                                    : look.scale(override.powerAttack.dashImpulseStrength);
                                totalImpulse = totalImpulse.add(dashVec);
                                hasImpulse = true;
                            }
                            
                            if (hasImpulse) {
                                net.dndats.hackersandslashers.client.utils.ClientMovementHelper.applyDashEffects(mc.player, totalImpulse, true, 100, true);
                            } else {
                                var invData = mc.player.getData(net.dndats.hackersandslashers.common.setup.ModDataAttachments.IS_INVULNERABLE);
                                invData.setInvulnerable(true);
                                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetInvulnerable(invData, 100));
                            }
                        } else {
                            state.isNextAttackPowerAttack = true;
                            ((AttackInvoker) mc).invokeStartAttack();
                            state.resetCharge();
                        }
                    } else if (holdDurationTicks < POWER_ATTACK_HOLD_TICKS) {
                        // Soltou rápido: ataque normal
                        state.isNextAttackPowerAttack = false;
                        ((AttackInvoker) mc).invokeStartAttack();
                        state.resetCharge();
                    } else {
                        state.resetCharge();
                    }
                }
            }
        }
    }

    @OnlyIn(Dist.CLIENT)
    public static void powerAttackBehavior() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;
        ClientCombatState state = getState(player);

        float cost = 2.0f; // 1 pod

        if (net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager.getCurrentEnergy() < cost) {
            net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ACTION_LAYER);
            state.resetCharge();
            return;
        }

        net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager.consumeEnergy(cost);

        float finalMultiplier = 2.0f;

        PlayerHelper.setComboIndex(player, 0);
        state.currentLastAttackComboTicker = 0;

        var mainOverride = ItemHelper.resolvePresetStats(player.getMainHandItem());

        if (mainOverride != null && mainOverride.powerAttack != null) {

            Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);

            PacketDistributor.sendToServer(new C2S_PacketStartPowerAttack(cost));


            String powerAnim = ItemHelper.isSameStyle(mc.player.getMainHandItem(), mc.player.getOffhandItem()) ? mainOverride.powerAttack.doubleHandedAttack : mainOverride.powerAttack.singleHandedAttack;

            boolean useLeft = false;
            ItemStack attackItem = player.getMainHandItem();

            if (mainOverride.powerAttack.usedHand != null) {
                switch (mainOverride.powerAttack.usedHand) {
                    case LEFT -> {
                        useLeft = true;
                        attackItem = player.getOffhandItem();
                    }
                    case RIGHT -> {
                        useLeft = false;
                        attackItem = player.getMainHandItem();
                    }
                    case BOTH -> {
                        useLeft = false;
                        attackItem = player.getMainHandItem();
                        // TODO: também pegar atributos de ambas as mãos
                    }
                }
            }

            PlayerHelper.setLastHandLeft(player, useLeft);
            PlayerHelper.setLastAttackItem(player, attackItem);

            AnimationHelper.playAnimation(player, powerAnim, 1.0f, useLeft);

            MoveDefinition move = MoveDefinitionLoader.getMove(powerAnim);
            String sound = (mainOverride.powerAttack != null && mainOverride.powerAttack.releaseSound != null) ? mainOverride.powerAttack.releaseSound : null;
            
            if (sound == null) {
                WeaponMaterial mat = ItemHelper.getWeaponMaterial(attackItem);
                WeaponWeight weight = ItemHelper.getWeaponWeight(player, attackItem);
                if (mat == WeaponMaterial.WOOD) {
                    if (weight == WeaponWeight.LIGHT) sound = "hackersandslashers:wooden_light_swing";
                    else if (weight == WeaponWeight.MEDIUM) sound = "hackersandslashers:wooden_medium_swing";
                    else sound = "hackersandslashers:wooden_heavy_swing";
                } else {
                    if (weight == WeaponWeight.LIGHT) sound = "hackersandslashers:metal_light_swing";
                    else if (weight == WeaponWeight.MEDIUM) sound = "hackersandslashers:metal_medium_swing";
                    else sound = "hackersandslashers:metal_heavy_swing";
                }
            }

            state.pendingAttackSounds.clear();
            if (move != null && move.sounds != null && !move.sounds.isEmpty()) {
                for (SoundLayer soundLayer : move.sounds) {
                    if (soundLayer.sound != null && soundLayer.sound.contains("whoosh")) {
                        state.pendingAttackSounds.add(soundLayer);
                    }
                }
            }
            state.pendingAttackSounds.add(new SoundLayer("hackersandslashers:base_whoosh", 1.0f, 1.0f));
            state.pendingAttackSounds.add(new SoundLayer(sound, 1.0f, 1.0f));

            // finalMultiplier is already calculated above

            float attackSpeed = ItemHelper.getAttackSpeed(attackItem, player);
            String animIdForLength = powerAnim.replace("hackersandslashers:", "");
            float animLengthSeconds = AnimationTimelineCache.getAnimationLength(animIdForLength);
            
            // Power Attacks use the animation's actual length (or default attack speed if it's longer) to prevent early canceling
            int totalDuration = Math.max((int)(20.0f / attackSpeed), (int)(animLengthSeconds * 20.0f));

            state.attackSlowdownTicks = totalDuration;
            state.maxAttackSlowdownDuration = totalDuration;

            state.currentMoveId = powerAnim;
            state.currentPowerAttackMultiplier = finalMultiplier;
            state.currentAttackAnimSpeed = 1.0f;
            state.isWaitingForPowerAttackHit = true;
            
            if (BladeTracker.isEffectivelyAttacking()) {
                BladeTracker.forceStopAttack();
            }
            state.currentAnimationTimeSeconds = 0.0f;
            state.firedInstructions.clear();
        }
    }



    @OnlyIn(Dist.CLIENT)
    public static void comboBehavior() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null || PlayerHelper.isDodging(player)) return;
        ClientCombatState state = getState(player);

        var mainOverride = ItemHelper.resolvePresetStats(player.getMainHandItem());
        var offOverride = ItemHelper.resolvePresetStats(player.getOffhandItem());

        boolean hasMain = mainOverride != null && mainOverride.comboData != null && !mainOverride.comboData.combos.isEmpty();
        if (!hasMain) return;

        boolean hasOff = offOverride != null && offOverride.comboData != null && !offOverride.comboData.combos.isEmpty();

        boolean sameStyle = hasOff && mainOverride.weaponStyle != null && mainOverride.weaponStyle == offOverride.weaponStyle;
        boolean hasSpecialDualCombo = sameStyle && mainOverride.dualComboData != null && !mainOverride.dualComboData.combos.isEmpty();

        List<WeaponComboStep> comboList;

        if (hasSpecialDualCombo) {
            comboList = mainOverride.dualComboData.combos;
        } else {
            comboList = mainOverride.comboData.combos;
        }

        int comboIndex = PlayerHelper.getComboIndex(player);
        int maxComboLength = comboList.size();
        int idx = comboIndex % maxComboLength;
        WeaponComboStep step = comboList.get(idx);

        boolean useLeft = false;
        ItemStack attackItem = player.getMainHandItem();

        if (step.usedHand != null) {
            switch (step.usedHand) {
                case LEFT -> {
                    useLeft = true;
                    attackItem = hasOff ? player.getOffhandItem() : player.getMainHandItem();
                }
                case RIGHT -> {
                    useLeft = false;
                    attackItem = player.getMainHandItem();
                }
                case BOTH -> {
                    useLeft = false;
                    attackItem = player.getMainHandItem();
                    // TODO: pegar atributos de ambas as mãos
                }
            }
        }

        PlayerHelper.setLastHandLeft(player, useLeft);
        PlayerHelper.setLastStep(player, step);
        PlayerHelper.setLastAttackItem(player, attackItem);

        MoveDefinition move = MoveDefinitionLoader.getMove(step.moveId);
        float finalAnimSpeed = calculateClampedSpeed(player, step, move);

        int next = comboIndex + 1;
        if (next >= maxComboLength) {
            next = 0;
        }

        PlayerHelper.setComboIndex(player, next);
        state.currentLastAttackComboTicker = 0;

        String animToPlay = (move != null && move.animation != null) ? move.animation : step.moveId;
        List<SoundLayer> soundsToPlay = (move != null && move.sounds != null && !move.sounds.isEmpty()) ? move.sounds : step.sounds;

        if (soundsToPlay == null || soundsToPlay.isEmpty()) {
            soundsToPlay = new ArrayList<>();
            WeaponMaterial mat = ItemHelper.getWeaponMaterial(attackItem);
            WeaponWeight weight = ItemHelper.getWeaponWeight(player, attackItem);
            
            String swingSound = "hackersandslashers:base_whoosh";
            if (mat == WeaponMaterial.WOOD) {
                if (weight == WeaponWeight.LIGHT) swingSound = "hackersandslashers:wooden_light_swing";
                else if (weight == WeaponWeight.MEDIUM) swingSound = "hackersandslashers:wooden_medium_swing";
                else swingSound = "hackersandslashers:wooden_heavy_swing";
            } else {
                if (weight == WeaponWeight.LIGHT) swingSound = "hackersandslashers:metal_light_swing";
                else if (weight == WeaponWeight.MEDIUM) swingSound = "hackersandslashers:metal_medium_swing";
                else swingSound = "hackersandslashers:metal_heavy_swing";
            }
            
            soundsToPlay.add(new SoundLayer("hackersandslashers:base_whoosh", 1.0f, 1.0f));
            soundsToPlay.add(new SoundLayer(swingSound, 1.0f, 1.0f));
        }

        AnimationHelper.playAnimation(player, animToPlay, finalAnimSpeed, useLeft);

        state.pendingAttackSounds.clear();
        state.pendingAttackSounds.addAll(soundsToPlay);
        float basePitch = Math.clamp(step.haste, 0.9F, 3F) + (player.getRandom().nextFloat() - 0.5F) * 0.2F;

        state.currentMoveId = step.moveId;
        state.currentAttackAnimSpeed = finalAnimSpeed;
        state.isWaitingForPowerAttackHit = false;

        handleAttackLogic(player, step, move, finalAnimSpeed, state);
    }

    public static void handleComboReset(ClientTickEvent.Post event) {
        AbstractClientPlayer player = Minecraft.getInstance().player;

        if (player != null) {
            ClientCombatState state = getState(player);
            
            boolean mainHandSwapped = !net.minecraft.world.item.ItemStack.isSameItem(player.getMainHandItem(), state.lastMainHandItem);
            boolean offHandSwapped = !net.minecraft.world.item.ItemStack.isSameItem(player.getOffhandItem(), state.lastOffHandItem);

            if (mainHandSwapped || offHandSwapped) {
                if (state.currentMoveId != null || state.attackSlowdownTicks > 0 || state.isPowerAttackCharging || state.pressStartTick != -1) {
                    net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER);
                    net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ACTION_LAYER);
                    BladeTracker.forceStopAttack();
                    state.currentMoveId = null;
                    state.attackSlowdownTicks = 0;
                    PlayerHelper.setComboIndex(player, 0);
                    state.resetCharge();
                }
            }
            
            state.lastMainHandItem = player.getMainHandItem();
            state.lastOffHandItem = player.getOffhandItem();

            state.currentLastAttackComboTicker++;

            // Timeline Tracker: Corre solto independente do slowdown!
            if (state.currentMoveId != null) {
                state.currentAnimationTimeSeconds += (0.05f * state.currentAttackAnimSpeed);
                
                net.dndats.hackersandslashers.datapacks.models.MoveDefinition move = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.getMove(state.currentMoveId);
                if (move != null) {
                    boolean hasOverride = move.attackWindowStart != null && move.attackWindowEnd != null;
                    if (hasOverride) {
                        if (state.currentAnimationTimeSeconds >= move.attackWindowStart && !state.firedInstructions.contains("attack_window_start")) {
                            state.firedInstructions.add("attack_window_start");
                            onAttackWindowStart(player);
                        }
                        if (state.currentAnimationTimeSeconds >= move.attackWindowEnd && !state.firedInstructions.contains("attack_window_end")) {
                            state.firedInstructions.add("attack_window_end");
                            onAttackWindowEnd(player);
                        }
                    } else if (move.animation != null) {
                        String animId = move.animation.replace("hackersandslashers:", "");
                        var timeline = AnimationTimelineCache.getTimeline(animId);
                        for (var entry : timeline.entrySet()) {
                            if (state.currentAnimationTimeSeconds >= entry.getKey() && !state.firedInstructions.contains(entry.getValue())) {
                                state.firedInstructions.add(entry.getValue());
                                if ("attack_window_start".equals(entry.getValue())) {
                                    onAttackWindowStart(player);
                                } else if ("attack_window_end".equals(entry.getValue())) {
                                    onAttackWindowEnd(player);
                                }
                            }
                        }
                    }
                } else {
                    // Fallback: se for apenas um ID de animação (como num Power Attack), lê a timeline diretamente!
                    String animId = state.currentMoveId.replace("hackersandslashers:", "");
                    var timeline = AnimationTimelineCache.getTimeline(animId);
                    if (timeline != null) {
                        for (var entry : timeline.entrySet()) {
                            if (state.currentAnimationTimeSeconds >= entry.getKey() && !state.firedInstructions.contains(entry.getValue())) {
                                state.firedInstructions.add(entry.getValue());
                                if ("attack_window_start".equals(entry.getValue())) {
                                    onAttackWindowStart(player);
                                } else if ("attack_window_end".equals(entry.getValue())) {
                                    onAttackWindowEnd(player);
                                }
                            }
                        }
                    }
                }
                
                // Fallback de segurança: Se a animação acabou e por algum motivo o attack_window_end não disparou
                String baseAnimId = state.currentMoveId.replace("hackersandslashers:", "");
                if (move != null && move.animation != null) {
                    baseAnimId = move.animation.replace("hackersandslashers:", "");
                }
                float animLength = AnimationTimelineCache.getAnimationLength(baseAnimId);
                if (state.currentAnimationTimeSeconds > animLength + 0.1f && BladeTracker.isEffectivelyAttacking()) {
                    BladeTracker.forceStopAttack();
                }
            }

            if (state.attackSlowdownTicks > 0) {
                state.attackSlowdownTicks--;

                if (state.attackSlowdownTicks == 0) {
                    CameraEffects.onAttackEnd();

                    var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);

                    if (layer instanceof HnSPlayerAttackController animCtrl) {
                        animCtrl.speedModifier.setDynamicSpeed(0.8f);
                    }
                    state.isWaitingForPowerAttackHit = false;
                    // Removemos o forceStopAttack() daqui para a hitbox durar o tempo que a Timeline mandar!
                }
            } else if (state.attackSlowdownTicks == 0) {
                // Mecânica de Animation Canceling
                // Só é permitida DEPOIS que o Attack Cooldown termina e a Hitbox já foi fechada!
                boolean isMoving = PlayerHelper.isWalkingOrRunning(player);

                boolean canCancel = true;
                if (state.currentMoveId != null) {
                    net.dndats.hackersandslashers.datapacks.models.MoveDefinition move = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.getMove(state.currentMoveId);
                    boolean hasHitboxOverride = move != null && move.attackWindowStart != null && move.attackWindowEnd != null;
                    if (hasHitboxOverride) {
                        canCancel = state.firedInstructions.contains("attack_window_end");
                    }
                }

                if ((player.isSprinting() || isMoving) && state.currentMoveId != null && canCancel) {
                    net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER);
                    BladeTracker.forceStopAttack();
                    state.currentMoveId = null; // Apenas limpa a memória da animação cancelada, sem resetar o combo!
                }
            }

            if (state.currentLastAttackComboTicker >= MAX_LAST_ATTACK_COMBO_DURATION) {
                PlayerHelper.setComboIndex(player, 0);
            }

            if (state.pressStartTick != -1) {
                int heldTimeTicks = player.tickCount - state.pressStartTick;
                
                if (heldTimeTicks >= 200) {
                    net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER);
                    net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ACTION_LAYER);
                    
                    state.resetCharge();
                } else if (heldTimeTicks >= POWER_ATTACK_HOLD_TICKS && !state.isPowerAttackCharging) {
                    // Entra no estado de charge (animação)
                    state.isPowerAttackCharging = true;
                    
                    var override = ItemHelper.resolvePresetStats(player.getMainHandItem());
                    if (override != null && override.powerAttack != null) {
                        String animId = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem()) 
                                ? override.powerAttack.doubleHandedCharge 
                                : override.powerAttack.singleHandedCharge;
                        Animator.playPowerAttackChargeAnimation(player, animId);
                    }
                }
            }

            if (state.isWaitingForFallAttack) {
                boolean shouldTrigger = false;
                if (player.onGround()) {
                    shouldTrigger = true;
                } else if (player.getDeltaMovement().y < -0.1) {
                    net.minecraft.world.phys.Vec3 start = player.position();
                    net.minecraft.world.phys.Vec3 end = start.add(0, -state.fallAttackThreshold, 0);
                    net.minecraft.world.phys.HitResult hit = player.level().clip(new net.minecraft.world.level.ClipContext(start, end, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
                    if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                        shouldTrigger = true;
                    }
                }
                
                if (shouldTrigger) {
                    state.isWaitingForFallAttack = false;
                    state.isNextAttackPowerAttack = true;
                    ((AttackInvoker) Minecraft.getInstance()).invokeStartAttack();
                    state.resetCharge();

                    var invData = player.getData(net.dndats.hackersandslashers.common.setup.ModDataAttachments.IS_INVULNERABLE);
                    invData.setInvulnerable(false);
                    net.neoforged.neoforge.network.PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetInvulnerable(invData, 0));
                }
            }
        }
    }
    private static float calculateClampedSpeed(Player player, WeaponComboStep step, MoveDefinition move) {
        ItemStack weapon = PlayerHelper.getLastAttackItem(player);
        float attackSpeed = ItemHelper.getAttackSpeed(weapon, player);
        attackSpeed = (float) Math.sqrt(attackSpeed);

        float hasteFactor = (float) Math.sqrt(step.haste);
        float finalAttackSpeed = attackSpeed * hasteFactor;
        
        int totalDurationTicks = Math.max(5, (int) (20.0f / finalAttackSpeed));
        float targetDurationSeconds = totalDurationTicks / 20.0f;
        
        float syncPoint = -1.0f;
        
        if (move != null) {
            if (move.attackWindowEnd != null) {
                syncPoint = move.attackWindowEnd;
            } else if (move.animation != null) {
                String animId = move.animation.replace("hackersandslashers:", "");
                var timeline = AnimationTimelineCache.getTimeline(animId);
                for (var entry : timeline.entrySet()) {
                    if ("attack_window_end".equals(entry.getValue())) {
                        syncPoint = entry.getKey();
                        break;
                    }
                }
            }
        }
        
        if (syncPoint > 0) {
            // Se encontramos o "attack_window_end", queremos que o acerto aconteça
            // ANTES do fim do cooldown, deixando um "recovery buffer" para o jogador.
            // Aqui, o dano acontece em 80% do cooldown, e os 20% finais são a recuperação.
            float desiredHitTime = targetDurationSeconds * 0.80f;
            float rawAnimSpeed = syncPoint / desiredHitTime;
            return Mth.clamp(rawAnimSpeed, 0.1f, 10.0f);
        } else {
            // Fallback: Se não tem attack_window_end, sincroniza o tamanho total da animação com 100% do cooldown
            float animLength = 1.0f;
            if (move != null && move.animation != null) {
                String animId = move.animation.replace("hackersandslashers:", "");
                animLength = AnimationTimelineCache.getAnimationLength(animId);
            }
            float rawAnimSpeed = animLength / targetDurationSeconds;
            return Mth.clamp(rawAnimSpeed, 0.1f, 10.0f);
        }
    }

    public static void handleAttackLogic(LocalPlayer player, WeaponComboStep step, MoveDefinition move, float animSpeed, ClientCombatState state) {
        ItemStack weapon = PlayerHelper.getLastAttackItem(player);
        float attackSpeed = ItemHelper.getAttackSpeed(weapon, player);
        attackSpeed = (float) Math.sqrt(attackSpeed);

        float hasteFactor = (float) Math.sqrt(step.haste);
        float finalAttackSpeed = attackSpeed * hasteFactor;
        
        int totalDuration = Math.max(5, (int) (20.0f / finalAttackSpeed));

        state.attackSlowdownTicks = totalDuration;
        state.maxAttackSlowdownDuration = totalDuration;
        
        // Se um novo ataque começou e a hitbox do antigo ainda estava viva, devemos forçar o encerramento!
        if (BladeTracker.isEffectivelyAttacking()) {
            BladeTracker.forceStopAttack();
        }
        
        state.currentAnimationTimeSeconds = 0.0f;
        state.firedInstructions.clear();
    }

    @OnlyIn(Dist.CLIENT)
    public static void onAttackWindowStart(Player player) {
        if (!(player instanceof LocalPlayer localPlayer)) return;
        ClientCombatState state = getState(localPlayer);
        
        if (state.currentMoveId == null) return;
        
        if (!state.pendingAttackSounds.isEmpty()) {
            float basePitch = 1.0f + (localPlayer.getRandom().nextFloat() - 0.5f) * 0.2f;
            for (SoundLayer soundLayer : state.pendingAttackSounds) {
                if (soundLayer.sound != null) {
                    PlayerHelper.playSoundById(localPlayer, soundLayer.sound, soundLayer.volume, basePitch * soundLayer.pitch);
                }
            }
            state.pendingAttackSounds.clear();
        }
        
        ItemStack weapon = PlayerHelper.getLastAttackItem(localPlayer);
        WeaponStatsData stats = ItemHelper.getOrCalculateWeaponStats(weapon, localPlayer);
        double playerReach = localPlayer.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
        float rangeMultiplier = (float) (stats.rangeMultiplier() * (playerReach / 3.0));
        
        CameraEffects.onAttackStart(state.currentMoveId, PlayerHelper.wasLastAttackLeftHanded(localPlayer));

        if (state.isWaitingForPowerAttackHit) {
            Minecraft mc = Minecraft.getInstance();
            var override = ItemHelper.resolvePresetStats(localPlayer.getMainHandItem());
            if (override != null && override.powerAttack != null) {
                if (!override.powerAttack.triggerOnFall) {
                    if (override.powerAttack.dashImpulseStrength > 0.0f && mc.player.input.up) {
                        net.minecraft.world.phys.Vec3 look = mc.player.getLookAngle();
                        net.minecraft.world.phys.Vec3 dashVec = mc.player.onGround() 
                            ? new net.minecraft.world.phys.Vec3(look.x, 0.0, look.z).normalize().scale(override.powerAttack.dashImpulseStrength)
                            : look.scale(override.powerAttack.dashImpulseStrength);
                        net.dndats.hackersandslashers.client.utils.ClientMovementHelper.applyDashEffects(mc.player, localPlayer.getDeltaMovement().add(dashVec), true, 15, true);
                    } else {
                        var invData = mc.player.getData(net.dndats.hackersandslashers.common.setup.ModDataAttachments.IS_INVULNERABLE);
                        invData.setInvulnerable(true);
                        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetInvulnerable(invData, 15));
                    }
                }
            }
            net.dndats.hackersandslashers.datapacks.models.MoveDefinition moveDef = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.getMove(state.currentMoveId);
            net.dndats.hackersandslashers.datapacks.enums.HitType hitType = moveDef != null ? moveDef.hitType : net.dndats.hackersandslashers.datapacks.enums.HitType.SLASH;
            String impactSound = override != null && override.powerAttack != null ? override.powerAttack.impactSound : null;
            BladeTracker.startAttackWindow(localPlayer, hitType, 1.5f, true, state.currentPowerAttackMultiplier, impactSound);
        } else {
            net.dndats.hackersandslashers.datapacks.models.MoveDefinition moveDef = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.getMove(state.currentMoveId);
            net.dndats.hackersandslashers.datapacks.enums.HitType hitType = moveDef != null ? moveDef.hitType : net.dndats.hackersandslashers.datapacks.enums.HitType.SLASH;
            
            String impactSound = null;
            var override = ItemHelper.resolvePresetStats(localPlayer.getMainHandItem());
            int comboIndex = PlayerHelper.getComboIndex(localPlayer);
            if (override != null && override.comboData != null && override.comboData.combos != null && comboIndex < override.comboData.combos.size()) {
                impactSound = override.comboData.combos.get(comboIndex).impactSound;
            }
            if (impactSound == null && override != null && override.dualComboData != null && override.dualComboData.combos != null && comboIndex < override.dualComboData.combos.size() && PlayerHelper.wasLastAttackLeftHanded(localPlayer)) {
                impactSound = override.dualComboData.combos.get(comboIndex).impactSound;
            }
            
            BladeTracker.startAttackWindow(localPlayer, hitType, rangeMultiplier, false, 1, impactSound);
        }
    }

    @OnlyIn(Dist.CLIENT)
    public static void onAttackWindowEnd(Player player) {
        BladeTracker.stopAttackWindow();
    }

    public static float getMovementMultiplier(Player player) {
        ClientCombatState state = getState(player);
        if (state.attackSlowdownTicks > 0) {
            float transitionTicks = 4.0f; // 4 ticks de ease para suavizar a transição
            int elapsedTicks = state.maxAttackSlowdownDuration - state.attackSlowdownTicks;
            
            // Ease-in (desaceleração rápida no começo do ataque)
            if (elapsedTicks < transitionTicks) {
                float progress = elapsedTicks / transitionTicks;
                return net.minecraft.util.Mth.lerp(progress, 1.0f, MIN_ATTACK_SPEED);
            }
            
            // Ease-out (aceleração no final do ataque)
            if (state.attackSlowdownTicks < transitionTicks) {
                float progress = (transitionTicks - state.attackSlowdownTicks) / transitionTicks;
                return net.minecraft.util.Mth.lerp(progress, MIN_ATTACK_SPEED, 1.0f);
            }
            
            return MIN_ATTACK_SPEED;
        }

        if (state.pressStartTick != -1 && !state.isNextAttackPowerAttack) {
            var override = ItemHelper.resolvePresetStats(player.getMainHandItem());
            if (override != null && override.powerAttack != null) {

                int holdDurationTicks = player.tickCount - state.pressStartTick;

                // A reduction of 0.5 means target speed is 0.5.
                float targetSpeed = 1.0f - override.powerAttack.chargeMovespeedReduction;
                float progress = net.minecraft.util.Mth.clamp((float) holdDurationTicks / 20.0f, 0f, 1f); // max slowdown reached in 1 second

                return net.minecraft.util.Mth.lerp(progress, 1.0f, targetSpeed);
            }
        }

        return 1.0f;
    }

    // Helpers

    public static boolean isChargingPowerAttack(Player player) {
        return getState(player).pressStartTick != -1;
    }
}