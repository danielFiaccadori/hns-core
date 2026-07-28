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
import net.dndats.hackersandslashers.datapacks.MoveDefinition;
import net.dndats.hackersandslashers.datapacks.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.WeaponComboStep;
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

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ComboManager {

    private static final Map<Integer, ClientCombatState> STATES = new ConcurrentHashMap<>();

    public static ClientCombatState getState(Player player) {
        if (player == null) return new ClientCombatState();
        return STATES.computeIfAbsent(player.getId(), k -> new ClientCombatState());
    }

    private static final int MAX_LAST_ATTACK_COMBO_DURATION = 80;
    
    private static final int POWER_ATTACK_THRESHOLD_TICKS = 5;
    private static final int VISUAL_CHARGE_DELAY_TICKS = 4;

    private static final float MAX_SLOW_PENALTY = 0.2f;
    private static final int MAX_CHARGE_TICKS_FOR_PENALTY = 40;
    private static final int MAX_CHARGE_HOLD_TICKS = 100;

    private static final float MIN_ATTACK_SPEED = 0.1f;

    private static final Map<Integer, SimpleSoundInstance> activeChargeSounds = new ConcurrentHashMap<>();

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
                if (net.dndats.hackersandslashers.impl.combat.mechanics.bash.BashManager.canBash(mc.player)) {
                    net.dndats.hackersandslashers.handlers.BashKeybindHandler.tryExecuteBash((net.minecraft.client.player.LocalPlayer) mc.player);
                    event.setCanceled(true);
                    return;
                }

                // state.pressStartTick = mc.player.tickCount; // Desabilitado
                state.isNextAttackPowerAttack = false;

                /* Desabilitado temporariamente
                var override = ItemHelper.resolvePresetStats(mc.player.getMainHandItem());
                if (override != null && override.powerAttack != null) {
                    state.pendingChargeAnim = ItemHelper.isSameStyle(mc.player.getMainHandItem(), mc.player.getOffhandItem()) ? override.powerAttack.doubleHandedCharge : override.powerAttack.singleHandedCharge;
                    state.chargeAnimStartTick = mc.player.tickCount + VISUAL_CHARGE_DELAY_TICKS;
                }
                */

                ((AttackInvoker) mc).invokeStartAttack();
                event.setCanceled(true);
            } else if (event.getAction() == GLFW.GLFW_RELEASE) {
                /* Desabilitado temporariamente
                if (state.pressStartTick != -1) {
                    EnergyHelper.setContinuousDrainState(mc.player, false);
                    stopChargeSound(mc.player.getId());

                    int holdDurationTicks = mc.player.tickCount - state.pressStartTick;
                    state.lastChargeHoldTicks = holdDurationTicks;

                    state.resetCharge();

                    // Desabilitado temporariamente
                    state.isNextAttackPowerAttack = false; // holdDurationTicks >= POWER_ATTACK_THRESHOLD_TICKS;
                    ((AttackInvoker) mc).invokeStartAttack();
                }
                */
            }
        }
    }

    @OnlyIn(Dist.CLIENT)
    public static void powerAttackBehavior() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;
        ClientCombatState state = getState(player);

        PlayerHelper.setComboIndex(player, 0);
        state.currentLastAttackComboTicker = 0;

        var mainOverride = ItemHelper.resolvePresetStats(player.getMainHandItem());

        if (mainOverride != null && mainOverride.powerAttack != null) {

            Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);

            PacketDistributor.sendToServer(new C2S_PacketStartPowerAttack());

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

            String sound = mainOverride.powerAttack.releaseSound != null ?
                    mainOverride.powerAttack.releaseSound : "entity.player.ohAttack.strong";

            PlayerHelper.playSoundById(player, sound, 0.75f, 1f);

            int holdDurationTicks = state.lastChargeHoldTicks;
            float chargeProgress = Mth.clamp((float) holdDurationTicks / (float) MAX_CHARGE_TICKS_FOR_PENALTY, 0f, 1f);
            float maxDmg = mainOverride.powerAttack.maxDamageMultiplier != null ? mainOverride.powerAttack.maxDamageMultiplier : 2.0f;
            float finalMultiplier = Mth.lerp(chargeProgress, 1.0f, maxDmg);

            float attackSpeed = ItemHelper.getAttackSpeed(attackItem, player);
            int totalDuration = Math.max(5, (int) (20.0f / attackSpeed));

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

    private static void fizzleCharge(Player player) {
        ClientCombatState state = getState(player);
        state.pressStartTick = -1;

        EnergyHelper.setContinuousDrainState(player, false);
        stopChargeSound(player.getId());
        Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);

        state.pendingChargeAnim = null;
        state.chargeAnimStartTick = -1;
        BladeTracker.forceStopAttack();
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

        java.util.List<WeaponComboStep> comboList;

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
        String soundToPlay = (move != null && move.attackSound != null) ? move.attackSound : step.attackSound;

        AnimationHelper.playAnimation(player, animToPlay, finalAnimSpeed, useLeft);

        PlayerHelper.playSoundById(player, soundToPlay, 1F,
                Math.clamp(step.haste, 0.9F, 3F) + (player.getRandom().nextFloat() - 0.5F) * 0.2F);

        state.currentMoveId = step.moveId;
        state.currentAttackAnimSpeed = finalAnimSpeed;
        state.isWaitingForPowerAttackHit = false;

        handleAttackLogic(player, step, move, finalAnimSpeed, state);
    }

    public static void handleComboReset(ClientTickEvent.Post event) {
        AbstractClientPlayer player = Minecraft.getInstance().player;

        if (player != null) {
            ClientCombatState state = getState(player);
            
            state.currentLastAttackComboTicker++;

            // Timeline Tracker: Corre solto independente do slowdown!
            if (state.currentMoveId != null) {
                state.currentAnimationTimeSeconds += (0.05f * state.currentAttackAnimSpeed);
                
                net.dndats.hackersandslashers.datapacks.MoveDefinition move = net.dndats.hackersandslashers.datapacks.MoveDefinitionLoader.getMove(state.currentMoveId);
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
            }

            if (state.attackSlowdownTicks > 0) {
                state.attackSlowdownTicks--;

                if (state.attackSlowdownTicks == 0) {
                    var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);

                    if (layer instanceof HnSPlayerAttackController animCtrl) {
                        animCtrl.speedModifier.setDynamicSpeed(0.8f);
                    }
                    // Removemos o forceStopAttack() daqui para a hitbox durar o tempo que a Timeline mandar!
                }
            } else if (state.attackSlowdownTicks == 0) {
                // Mecânica de Animation Canceling
                // Só é permitida DEPOIS que o Attack Cooldown termina (ou seja, na fase de Recovery)
                boolean isMoving = PlayerHelper.isWalkingOrRunning(player);

                if ((player.isSprinting() || isMoving) && state.currentMoveId != null) {
                    net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER);
                    state.currentMoveId = null; // Apenas limpa a memória da animação cancelada, sem resetar o combo!
                }
            }

            if (state.currentLastAttackComboTicker >= MAX_LAST_ATTACK_COMBO_DURATION) {
                PlayerHelper.setComboIndex(player, 0);
            }

            if (state.pressStartTick != -1) {
                /* Desabilitado temporariamente
                int heldTimeTicks = player.tickCount - state.pressStartTick;

                if (heldTimeTicks > 4) { // 200ms
                    EnergyHelper.setContinuousDrainState(player, true);

                    if (!EnergyHelper.tryConsume(player, 0.25f)) {
                        fizzleCharge(player);
                        return;
                    }
                }

                if (heldTimeTicks >= VISUAL_CHARGE_DELAY_TICKS + 10) { // 200ms + 500ms = ~14 ticks total
                    spawnChargeParticles(player, heldTimeTicks * 50); // multiplying by 50 to match ms-based density roughly
                }

                if (heldTimeTicks >= MAX_CHARGE_HOLD_TICKS) {
                    fizzleCharge(player);
                }
                */
            }

            if (state.pendingChargeAnim != null && state.chargeAnimStartTick != -1) {
                if (player.tickCount >= state.chargeAnimStartTick) {
                    Animator.playPowerAttackChargeAnimation(player, state.pendingChargeAnim);

                    startChargeSound(player.getId(), player);

                    state.pendingChargeAnim = null;
                    state.chargeAnimStartTick = -1;
                }
            }
        }
    }

    private static void spawnChargeParticles(Player player, int density) {
        if (player.tickCount % 2 != 0) return;

        var level = player.level();
        var random = player.getRandom();

        java.util.List<Vector3f> targetPositions = new java.util.ArrayList<>();

        boolean isDualWieldingSameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());

        targetPositions.add(BladeTracker.currentMainHandWeaponTipPosition);

        if (isDualWieldingSameStyle) {
            targetPositions.add(BladeTracker.currentOffhandWeaponTipPosition);
        }

        boolean isOffhandLoop = false;

        for (Vector3f weaponPos : targetPositions) {

            if (weaponPos.lengthSquared() == 0) continue;

            int particleCount = (int) (density * 0.0025);
            if (targetPositions.size() > 1) {
                particleCount = Math.max(1, particleCount / 2);
            }

            for (int i = 0; i < particleCount; i++) {
                double radius = 0.6;

                double theta = random.nextDouble() * Math.PI * 2;
                double phi = random.nextDouble() * Math.PI;

                double offsetX = radius * Math.sin(phi) * Math.cos(theta);
                double offsetY = radius * Math.sin(phi) * Math.sin(theta);
                double offsetZ = radius * Math.cos(phi);

                double spawnX = weaponPos.x + offsetX;
                double spawnY = weaponPos.y + offsetY;
                double spawnZ = weaponPos.z + offsetZ;

                level.addParticle(
                        ModParticles.POWER_ATTACK_CHARGE.get(),
                        spawnX, spawnY, spawnZ,
                        player.getId(),
                        isOffhandLoop ? 1.0 : 0.0,
                        0
                );
            }

            isOffhandLoop = true;
        }
    }

    private static float calculateClampedSpeed(Player player, WeaponComboStep step, MoveDefinition move) {
        ItemStack weapon = PlayerHelper.getLastAttackItem(player);
        float attackSpeed = ItemHelper.getAttackSpeed(weapon, player);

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
        
        if (syncPoint <= 0) {
            float animLength = 1.0f;
            if (move != null && move.animation != null) {
                String animId = move.animation.replace("hackersandslashers:", "");
                animLength = AnimationTimelineCache.getAnimationLength(animId);
            }
            syncPoint = animLength;
        }

        float rawAnimSpeed = syncPoint / targetDurationSeconds;

        // Mantemos um clamp muito mais largo (10x) para garantir que caberá sem distorcer bizarramente em casos extremos
        return Mth.clamp(rawAnimSpeed, 0.1f, 10.0f);
    }

    public static void handleAttackLogic(LocalPlayer player, WeaponComboStep step, MoveDefinition move, float animSpeed, ClientCombatState state) {
        ItemStack weapon = PlayerHelper.getLastAttackItem(player);
        float attackSpeed = ItemHelper.getAttackSpeed(weapon, player);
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
        
        ItemStack weapon = PlayerHelper.getLastAttackItem(localPlayer);
        WeaponStatsData stats = ItemHelper.getOrCalculateWeaponStats(weapon, localPlayer);
        double playerReach = localPlayer.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
        float rangeMultiplier = (float) (stats.attackRange() * (playerReach / 3.0));
        
        CameraEffects.onAttackTrigger();

        if (state.isWaitingForPowerAttackHit) {
            BladeTracker.startAttackWindow(localPlayer, state.currentMoveId, 1.5f, true, state.currentPowerAttackMultiplier);
        } else {
            BladeTracker.startAttackWindow(localPlayer, state.currentMoveId, rangeMultiplier, false, 1);
        }
    }

    @OnlyIn(Dist.CLIENT)
    public static void onAttackWindowEnd(Player player) {
        BladeTracker.stopAttackWindow();
    }

    public static float getMovementMultiplier(Player player) {
        ClientCombatState state = getState(player);
        if (state.attackSlowdownTicks > 0) {
            // Fica lento (10% da velocidade) de forma constante durante todo o período de Startup e Hitbox
            // E a velocidade só volta ao normal 100% bruscamente quando entra no Recovery.
            return MIN_ATTACK_SPEED;
        }

        if (state.pressStartTick != -1 && !state.isNextAttackPowerAttack) {
            /* Desabilitado temporariamente
            var override = ItemHelper.resolvePresetStats(player.getMainHandItem());
            if (override != null && override.powerAttack != null) {

                int holdDurationTicks = player.tickCount - state.pressStartTick;

                float progress = Mth.clamp((float) holdDurationTicks / MAX_CHARGE_TICKS_FOR_PENALTY, 0f, 1f);

                return Mth.lerp(progress, 1.0f, MAX_SLOW_PENALTY);
            }
            */
        }

        return 1.0f;
    }

    // Helpers

    public static void startChargeSound(int entityId, Player player) {
        stopChargeSound(entityId);

        SimpleSoundInstance newSound = new SimpleSoundInstance(
                net.dndats.hackersandslashers.common.setup.ModSounds.POWER_ATTACK_CHARGING_LOOP.get(),
                SoundSource.PLAYERS,
                1.0F, 1.0F,
                RandomSource.create(),
                player.getX(), player.getY(), player.getZ()
        );

        Minecraft.getInstance().getSoundManager().play(newSound);
        activeChargeSounds.put(entityId, newSound);
    }

    public static void stopChargeSound(int entityId) {
        SimpleSoundInstance soundToStop = activeChargeSounds.get(entityId);

        if (soundToStop != null) {
            Minecraft.getInstance().getSoundManager().stop(soundToStop);
            activeChargeSounds.remove(entityId);
        }
    }

    public static boolean isChargingPowerAttack(Player player) {
        return getState(player).pressStartTick != -1;
    }
}