package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.api.animations.PlayerAnimator;
import net.dndats.api.helper.AnimationHelper;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketStartPowerAttack;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.datapacks.*;
import net.dndats.hackersandslashers.impl.combat.mechanics.defense.break_free.BreakFreeManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.mixin.invoker.AttackInvoker;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public class ComboManager {

    private static final int MAX_LAST_ATTACK_COMBO_DURATION = 80;
    private static int currentLastAttackComboTicker = 0;

    private static long pressStartTime = -1;
    private static final long POWER_ATTACK_THRESHOLD_MS = 250;

    private static long chargeAnimStartTime = -1;
    private static String pendingChargeAnim = null;
    private static final int VISUAL_CHARGE_DELAY_MS = 200;

    private static int boostTicksLeft = 0;
    private static float currentBoostMultiplier = 1.0f;

    private static final float MAX_SLOW_PENALTY = 0.2f;
    private static final long MAX_CHARGE_TIME_FOR_PENALTY = 2000;
    private static final long MAX_CHARGE_HOLD_MS = 5000;

    public static boolean isNextAttackPowerAttack = false;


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
                    pendingChargeAnim = ItemHelper.isSameStyle(mc.player.getMainHandItem(), mc.player.getOffhandItem()) ? override.powerAttack.dhCharge :override.powerAttack.ohCharge;
                    chargeAnimStartTime = System.currentTimeMillis() + VISUAL_CHARGE_DELAY_MS;
                }

                event.setCanceled(true);
            } else if (event.getAction() == GLFW.GLFW_RELEASE) {
                if (pressStartTime != -1) {
                    long holdDuration = System.currentTimeMillis() - pressStartTime;
                    if (holdDuration >= VISUAL_CHARGE_DELAY_MS) {
                        Animator.cancelAnimation(mc.player, PlayerAnimator.ACTION_LAYER);
                    }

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

        float energyCost = 10.0f;

        if (EnergyHelper.tryConsume(player, energyCost)) {
            PlayerHelper.setComboIndex(player, 0);
            setLastAttackTick(0);

            var mainOverride = ItemHelper.resolvePresetStats(player.getMainHandItem());

            if (mainOverride != null && mainOverride.powerAttack != null) {

                PacketDistributor.sendToServer(new C2S_PacketStartPowerAttack());

                String powerAnim = ItemHelper.isSameStyle(mc.player.getMainHandItem(), mc.player.getOffhandItem()) ? mainOverride.powerAttack.dhAttack : mainOverride.powerAttack.ohAttack;

                AnimationHelper.playAnimation(player, powerAnim, 1.0f, false);

                String sound = mainOverride.powerAttack.releaseSound != null ?
                        mainOverride.powerAttack.releaseSound : "entity.player.ohAttack.strong";

                PlayerHelper.playSoundById(player, sound, 1.2f, 0.5f);

                float boostMult = mainOverride.powerAttack.releaseMovespeedBoost != null ? mainOverride.powerAttack.releaseMovespeedBoost : 1.0f;
                float boostDur = mainOverride.powerAttack.boostDuration != null ? mainOverride.powerAttack.boostDuration : 0f;

                long holdDuration = System.currentTimeMillis() - pressStartTime;
                float chargeProgress = Mth.clamp((float) holdDuration / MAX_CHARGE_TIME_FOR_PENALTY, 0f, 1f);
                float maxDmg = mainOverride.powerAttack.maxDamageMultiplier != null ? mainOverride.powerAttack.maxDamageMultiplier : 2.0f;
                float finalMultiplier = Mth.lerp(chargeProgress, 1.0f, maxDmg);

                if (boostMult > 1.0f && boostDur > 0) {
                    triggerMovementBoost(boostMult, (int) boostDur);
                }

                BladeTracker.startAttack(player, powerAnim, 0, 8, 1.5f, true, finalMultiplier);
            }
        } else {
            comboBehavior();
        }
    }

    private static void fizzleCharge(Player player) {
        pressStartTime = -1;

        Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);

        pendingChargeAnim = null;
        chargeAnimStartTime = -1;
    }

    @OnlyIn(Dist.CLIENT)
    public static void comboBehavior() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null) return;
        if (PlayerHelper.isDodging(player)) return;

        if (mc.hitResult == null ||
                mc.hitResult.getType() == HitResult.Type.MISS ||
                mc.hitResult.getType() == HitResult.Type.ENTITY) {

            var mainOverride = ItemHelper.resolvePresetStats(player.getMainHandItem());
            var offOverride  = ItemHelper.resolvePresetStats(player.getOffhandItem());

            boolean isMainWeapon = ItemHelper.isMeleeWeapon(player.getMainHandItem());
            boolean isOffWeapon  = ItemHelper.isMeleeWeapon(player.getOffhandItem());

            boolean mainIsTwoHanded = ItemHelper.getHandedness(player.getMainHandItem()).equals(WeaponHandedness.TWO_HANDED);

            boolean hasMain = isMainWeapon && mainOverride != null && mainOverride.comboData != null;
            boolean hasOff  = isOffWeapon && offOverride != null && offOverride.comboData  != null && !mainIsTwoHanded && hasMain;

            boolean dualWield = hasMain && hasOff;

            boolean sameStyle = false;
            if (dualWield && mainOverride.weaponStyle != null && offOverride.weaponStyle != null) {
                sameStyle = mainOverride.weaponStyle == offOverride.weaponStyle;
            }

            boolean hasSpecialDualCombo = sameStyle && mainOverride.dualComboData != null && !mainOverride.dualComboData.combos.isEmpty();

            WeaponComboStep step;
            boolean useLeft;
            int comboIndex = PlayerHelper.getComboIndex(player);

            int currentMaxComboLength;

            if (hasSpecialDualCombo) {
                currentMaxComboLength = mainOverride.dualComboData.combos.size();
                int idx = comboIndex % currentMaxComboLength;
                step = mainOverride.dualComboData.combos.get(idx);

                if (step.dualHit != null && step.dualHit) {
                    useLeft = false;
                } else {
                    useLeft = !PlayerHelper.wasLastAttackLeftHanded(player);
                }
            } else if (dualWield) {
                useLeft = !PlayerHelper.wasLastAttackLeftHanded(player);

                currentMaxComboLength = Math.max(mainOverride.comboData.combos.size(), offOverride.comboData.combos.size());

                if (useLeft) {
                    int max = offOverride.comboData.combos.size();
                    int idx = comboIndex % max;
                    step = offOverride.comboData.combos.get(idx);
                } else {
                    int max = mainOverride.comboData.combos.size();
                    int idx = comboIndex % max;
                    step = mainOverride.comboData.combos.get(idx);
                }

            } else if (hasMain) {
                useLeft = false;
                currentMaxComboLength = mainOverride.comboData.combos.size();
                int idx = comboIndex % currentMaxComboLength;
                step = mainOverride.comboData.combos.get(idx);

            } else if (hasOff) {
                useLeft = true;
                currentMaxComboLength = offOverride.comboData.combos.size();
                int idx = comboIndex % currentMaxComboLength;
                step = offOverride.comboData.combos.get(idx);

            } else {
                return;
            }

            PlayerHelper.setLastHandLeft(player, useLeft);
            PlayerHelper.setLastStep(player, step);

            if (useLeft) {
                PlayerHelper.setLastAttackItem(player, player.getOffhandItem());
            } else {
                PlayerHelper.setLastAttackItem(player, player.getMainHandItem());
            }

            float finalAnimSpeed = calculateClampedSpeed(player, step);

            int next = comboIndex + 1;
            if (next >= currentMaxComboLength) {
                next = 0;
            }

            PlayerHelper.setComboIndex(player, next);
            setLastAttackTick(0);

            AnimationHelper.playAnimation(player, step.attack, finalAnimSpeed, useLeft);

            PlayerHelper.playSoundById(player, step.attackSound, 1F,
                    Math.clamp(step.haste, 0.9F, 3F) + (player.getRandom().nextFloat() - 0.5F) * 0.2F);

            CameraEffects.onAttackTrigger();

            handleAttackLogic(player, step, finalAnimSpeed);
        }
    }

    public static void handleComboReset(ClientTickEvent.Post event) {
        Player player = Minecraft.getInstance().player;

        if (player != null) {
            setLastAttackTick(getLastAttackTick() + 1);

            if (boostTicksLeft > 0) {
                boostTicksLeft--;
            }

            if (getLastAttackTick() >= getMaxLastAttackTick()) {
                PlayerHelper.setComboIndex(player, 0);
            }

            if (pressStartTime != -1) {
                long heldTime = System.currentTimeMillis() - pressStartTime;

                if (heldTime >= MAX_CHARGE_HOLD_MS) {
                    fizzleCharge(player);
                }
            }

            if (pendingChargeAnim != null && chargeAnimStartTime != -1) {
                if (System.currentTimeMillis() >= chargeAnimStartTime) {
                    Animator.playPowerAttackChargeAnimation(player, pendingChargeAnim);

                    pendingChargeAnim = null;
                    chargeAnimStartTime = -1;
                }
            }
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

    public static void handleAttackLogic(LocalPlayer player, WeaponComboStep step, float animSpeed) {
        int activeDuration = 3;
        int startDelay = AttackNameParser.getFrameHit(step.attack);


        ItemStack weapon = PlayerHelper.getLastAttackItem(player);
        WeaponStatOverride weaponStats = ItemHelper.resolvePresetStats(weapon);

        float rangeMultiplier = weaponStats != null && weaponStats.attackRange != null ? weaponStats.attackRange : 1;

        if (animSpeed > 0) {
            startDelay = Math.max(0, (int) (startDelay / animSpeed));
            activeDuration = Math.max(2, (int) (activeDuration / animSpeed));
        }

        BladeTracker.startAttack(player, step.attack, startDelay, activeDuration, rangeMultiplier, false, 1);
    }

    public static float getMovementMultiplier(Player player) {
        if (boostTicksLeft > 0) {
            return currentBoostMultiplier;
        }

        if (pressStartTime != -1 && isNextAttackPowerAttack == false) {
            var override = ItemHelper.resolvePresetStats(player.getMainHandItem());
            if (override != null && override.powerAttack != null) {

                long holdDuration = System.currentTimeMillis() - pressStartTime;

                float progress = Mth.clamp((float) holdDuration / MAX_CHARGE_TIME_FOR_PENALTY, 0f, 1f);

                return Mth.lerp(progress, 1.0f, MAX_SLOW_PENALTY);
            }
        }

        return 1.0f;
    }

    public static void triggerMovementBoost(float multiplier, int durationTicks) {
        currentBoostMultiplier = multiplier;
        boostTicksLeft = durationTicks;
    }

    // Helpers

    public static int getMaxLastAttackTick() {
        return MAX_LAST_ATTACK_COMBO_DURATION;
    }

    public static int getLastAttackTick() {
        return currentLastAttackComboTicker;
    }

    public static void setLastAttackTick(int currentLastAttackComboTicker) {
        ComboManager.currentLastAttackComboTicker = currentLastAttackComboTicker;
    }

}