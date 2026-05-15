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
import net.minecraft.network.chat.Component;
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

    private static final int MAX_LAST_ATTACK_COMBO_DURATION = 80;
    private static int currentLastAttackComboTicker = 0;

    private static long pressStartTime = -1;
    private static final long POWER_ATTACK_THRESHOLD_MS = 250;

    private static long chargeAnimStartTime = -1;
    private static String pendingChargeAnim = null;
    private static final int VISUAL_CHARGE_DELAY_MS = 200;

    private static final float MAX_SLOW_PENALTY = 0.2f;
    private static final long MAX_CHARGE_TIME_FOR_PENALTY = 2000;
    private static final long MAX_CHARGE_HOLD_MS = 5000;

    public static int attackSlowdownTicks = 0;
    private static int maxAttackSlowdownDuration = 2;
    private static final float MIN_ATTACK_SPEED = 0.1f;

    public static boolean isNextAttackPowerAttack = false;

    private static final Map<Integer, SimpleSoundInstance> activeChargeSounds = new ConcurrentHashMap<>();

    @OnlyIn(Dist.CLIENT)
    public static void handleInput(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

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
                pressStartTime = System.currentTimeMillis();
                isNextAttackPowerAttack = false;

                var override = ItemHelper.resolvePresetStats(mc.player.getMainHandItem());
                if (override != null && override.powerAttack != null) {
                    pendingChargeAnim = ItemHelper.isSameStyle(mc.player.getMainHandItem(), mc.player.getOffhandItem()) ? override.powerAttack.doubleHandedCharge : override.powerAttack.singleHandedCharge;
                    chargeAnimStartTime = System.currentTimeMillis() + VISUAL_CHARGE_DELAY_MS;
                }

                event.setCanceled(true);
            } else if (event.getAction() == GLFW.GLFW_RELEASE) {
                if (pressStartTime != -1) {
                    EnergyHelper.setContinuousDrainState(mc.player, false);
                    stopChargeSound(mc.player.getId());

                    long holdDuration = System.currentTimeMillis() - pressStartTime;

                    pendingChargeAnim = null;
                    chargeAnimStartTime = -1;

                    isNextAttackPowerAttack = holdDuration >= POWER_ATTACK_THRESHOLD_MS;
                    ((AttackInvoker) mc).invokeStartAttack();
                    pressStartTime = -1;
                }
            }
        }
    }

    @OnlyIn(Dist.CLIENT)
    public static void powerAttackBehavior() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        PlayerHelper.setComboIndex(player, 0);
        setLastAttackTick(0);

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

            long holdDuration = System.currentTimeMillis() - pressStartTime;
            float chargeProgress = Mth.clamp((float) holdDuration / MAX_CHARGE_TIME_FOR_PENALTY, 0f, 1f);
            float maxDmg = mainOverride.powerAttack.maxDamageMultiplier != null ? mainOverride.powerAttack.maxDamageMultiplier : 2.0f;
            float finalMultiplier = Mth.lerp(chargeProgress, 1.0f, maxDmg);

            int frameHit = mainOverride.powerAttack.frameHit != null ? mainOverride.powerAttack.frameHit : 1;

            int activeDuration = 8;
            int recoveryTicks = 1;
            int totalDuration = frameHit + activeDuration + recoveryTicks;

            attackSlowdownTicks = totalDuration;
            maxAttackSlowdownDuration = totalDuration;

            BladeTracker.startAttack(player, powerAnim, frameHit, activeDuration, 1.5f, true, finalMultiplier);
        }
    }

    private static void fizzleCharge(Player player) {
        pressStartTime = -1;

        EnergyHelper.setContinuousDrainState(player, false);
        stopChargeSound(player.getId());
        Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);

        pendingChargeAnim = null;
        chargeAnimStartTime = -1;
    }

    @OnlyIn(Dist.CLIENT)
    public static void comboBehavior() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null || PlayerHelper.isDodging(player)) return;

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

        float finalAnimSpeed = calculateClampedSpeed(player, step);

        int next = comboIndex + 1;
        if (next >= maxComboLength) {
            next = 0;
        }

        PlayerHelper.setComboIndex(player, next);
        setLastAttackTick(0);

        MoveDefinition move = MoveDefinitionLoader.getMove(step.moveId);

        AnimationHelper.playAnimation(player, move.animation, finalAnimSpeed, useLeft);

        PlayerHelper.playSoundById(player, move.attackSound, 1F,
                Math.clamp(step.haste, 0.9F, 3F) + (player.getRandom().nextFloat() - 0.5F) * 0.2F);

        CameraEffects.onAttackTrigger();

        handleAttackLogic(player, step, move, finalAnimSpeed);
    }

    public static void handleComboReset(ClientTickEvent.Post event) {
        AbstractClientPlayer player = Minecraft.getInstance().player;

        if (player != null) {
            setLastAttackTick(getLastAttackTick() + 1);

            if (attackSlowdownTicks > 0) {
                attackSlowdownTicks--;

                if (attackSlowdownTicks == 0) {
                    var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);

                    if (layer instanceof HnSPlayerAttackController animCtrl) {
                        animCtrl.speedModifier.setDynamicSpeed(0.8f);
                    }
                }
            }

            if (getLastAttackTick() >= getMaxLastAttackTick()) {
                PlayerHelper.setComboIndex(player, 0);
            }

            if (pressStartTime != -1) {
                long heldTime = System.currentTimeMillis() - pressStartTime;

                if (heldTime > 200) {
                    EnergyHelper.setContinuousDrainState(player, true);

                    if (!EnergyHelper.tryConsume(player, 0.25f)) {
                        fizzleCharge(player);
                        return;
                    }
                }

                if (heldTime >= VISUAL_CHARGE_DELAY_MS + 500) {
                    spawnChargeParticles(player, (int) heldTime);
                }

                if (heldTime >= MAX_CHARGE_HOLD_MS) {
                    fizzleCharge(player);
                }
            }

            if (pendingChargeAnim != null && chargeAnimStartTime != -1) {
                if (System.currentTimeMillis() >= chargeAnimStartTime) {
                    Animator.playPowerAttackChargeAnimation(player, pendingChargeAnim);

                    startChargeSound(player.getId(), player);

                    pendingChargeAnim = null;
                    chargeAnimStartTime = -1;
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

    private static float calculateClampedSpeed(Player player, WeaponComboStep step) {
        ItemStack weapon = PlayerHelper.getLastAttackItem(player);
        float attackSpeed = ItemHelper.getAttackSpeed(weapon, player);

        float normalizedSpeed = attackSpeed / 2.0f;
        float hasteFactor = (float) Math.sqrt(step.haste);
        float rawAnimSpeed = normalizedSpeed * hasteFactor;

        return Mth.clamp(rawAnimSpeed, 0.1f, 2f);
    }

    public static void handleAttackLogic(LocalPlayer player, WeaponComboStep step, MoveDefinition move, float animSpeed) {
        int activeDuration = 3;

        int startDelay = move.frameHit;

        ItemStack weapon = PlayerHelper.getLastAttackItem(player);

        WeaponStatsData stats = ItemHelper.getOrCalculateWeaponStats(weapon, player);
        double playerReach = player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);

        float rangeMultiplier = (float) (stats.attackRange() * (playerReach / 3.0));

        if (animSpeed > 0) {
            startDelay = Math.max(0, (int) (startDelay / animSpeed));
            activeDuration = Math.max(2, (int) (activeDuration / animSpeed));
        }

        int recoveryTicks = animSpeed > 0 ? Math.max(1, (int) (5 / animSpeed)) : 5;

        int totalDuration = startDelay + activeDuration + recoveryTicks;

        attackSlowdownTicks = totalDuration;
        maxAttackSlowdownDuration = totalDuration;

        BladeTracker.startAttack(player, step.moveId, startDelay, activeDuration, rangeMultiplier, false, 1);
    }

    public static float getMovementMultiplier(Player player) {
        if (attackSlowdownTicks > 0) {
            float progress = 1.0f - ((float) attackSlowdownTicks / (float) maxAttackSlowdownDuration);
            progress = progress * progress;
            return Mth.lerp(progress, MIN_ATTACK_SPEED, 1.0f);
        }

        if (pressStartTime != -1 && !isNextAttackPowerAttack) {
            var override = ItemHelper.resolvePresetStats(player.getMainHandItem());
            if (override != null && override.powerAttack != null) {

                long holdDuration = System.currentTimeMillis() - pressStartTime;

                float progress = Mth.clamp((float) holdDuration / MAX_CHARGE_TIME_FOR_PENALTY, 0f, 1f);

                return Mth.lerp(progress, 1.0f, MAX_SLOW_PENALTY);
            }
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

    public static int getMaxLastAttackTick() {
        return MAX_LAST_ATTACK_COMBO_DURATION;
    }

    public static int getLastAttackTick() {
        return currentLastAttackComboTicker;
    }

    public static void setLastAttackTick(int currentLastAttackComboTicker) {
        ComboManager.currentLastAttackComboTicker = currentLastAttackComboTicker;
    }

    public static boolean isChargingPowerAttack() {
        return pressStartTime != -1;
    }

}