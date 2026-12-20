package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.minecraft.world.item.ItemStack;
import java.util.List;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.script_classes.SoundLayer;

public class AttackContext {

    private static boolean isHitboxAttack = false;

    private static boolean isPowerAttack = false;
    private static float powerAttackMultiplier = 1.0f;

    private static boolean isSweepAttack = false;
    private static final ThreadLocal<ItemStack> OVERRIDE_ITEM = new ThreadLocal<>();

    private static HitType currentHitType = HitType.NONE;
    private static List<SoundLayer> currentImpactSounds = null;
    private static double moveDirX = 0;
    private static double moveDirY = 0;
    private static double moveDirZ = 0;

    public static void setPowerMultiplier(float multiplier) {
        powerAttackMultiplier = multiplier;
    }

    public static float getPowerMultiplier() {
        return powerAttackMultiplier;
    }

    public static void setOverride(ItemStack stack) {
        OVERRIDE_ITEM.set(stack);
    }

    public static ItemStack getOverride() {
        return OVERRIDE_ITEM.get();
    }

    private static boolean isDualHit = false;
    private static boolean isOffhand = false;
    private static final ThreadLocal<Boolean> PAIRED_SECONDARY_ATTACK = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Boolean> IS_CRITICAL = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Integer> HIT_STOP_TICKS = ThreadLocal.withInitial(() -> 0);

    public static boolean isCritical() {
        return IS_CRITICAL.get();
    }

    public static void setIsCritical(boolean critical) {
        IS_CRITICAL.set(critical);
    }

    public static int getHitStopTicks() {
        return HIT_STOP_TICKS.get();
    }

    public static void setHitStopTicks(int ticks) {
        HIT_STOP_TICKS.set(Math.max(0, ticks));
    }

    public static void clear() {
        OVERRIDE_ITEM.remove();
        PAIRED_SECONDARY_ATTACK.remove();
        IS_CRITICAL.set(false);
        HIT_STOP_TICKS.set(0);
        isSweepAttack = false;
        isHitboxAttack = false;
        isPowerAttack = false;
        powerAttackMultiplier = 1.0f;
        hasExactHitPos = false;
        hitX = 0; hitY = 0; hitZ = 0;
        hasBladePositions = false;
        tipX = 0; tipY = 0; tipZ = 0;
        baseX = 0; baseY = 0; baseZ = 0;
        currentHitType = HitType.NONE;
        currentImpactSounds = null;
        moveDirX = 0; moveDirY = 0; moveDirZ = 0;
        isDualHit = false;
        isOffhand = false;
    }

    public static boolean isIsSweepAttack() {
        return isSweepAttack;
    }

    public static void setSweepAttack(boolean isSweepAttack) {
        AttackContext.isSweepAttack = isSweepAttack;
    }

    public static void setHitboxAttack(boolean active) {
        isHitboxAttack = active;
    }

    public static boolean isHitboxAttack() {
        return isHitboxAttack;
    }

    public static boolean isIsPowerAttack() {
        return isPowerAttack;
    }

    public static void setIsPowerAttack(boolean isPowerAttack) {
        AttackContext.isPowerAttack = isPowerAttack;
    }
    
    // Exact Hit Position Tracking
    private static boolean hasExactHitPos = false;
    private static double hitX = 0;
    private static double hitY = 0;
    private static double hitZ = 0;
    
    public static boolean hasExactHitPos() { return hasExactHitPos; }
    public static void setHasExactHitPos(boolean value) { hasExactHitPos = value; }
    
    public static double getHitX() { return hitX; }
    public static void setHitX(double value) { hitX = value; }
    
    public static double getHitY() { return hitY; }
    public static void setHitY(double value) { hitY = value; }
    
    public static double getHitZ() { return hitZ; }
    public static void setHitZ(double value) { hitZ = value; }

    private static boolean hasBladePositions = false;
    private static double tipX = 0;
    private static double tipY = 0;
    private static double tipZ = 0;
    private static double baseX = 0;
    private static double baseY = 0;
    private static double baseZ = 0;

    public static boolean hasBladePositions() { return hasBladePositions; }
    public static void setHasBladePositions(boolean value) { hasBladePositions = value; }

    public static double getTipX() { return tipX; }
    public static void setTipX(double value) { tipX = value; }

    public static double getTipY() { return tipY; }
    public static void setTipY(double value) { tipY = value; }

    public static double getTipZ() { return tipZ; }
    public static void setTipZ(double value) { tipZ = value; }

    public static double getBaseX() { return baseX; }
    public static void setBaseX(double value) { baseX = value; }

    public static double getBaseY() { return baseY; }
    public static void setBaseY(double value) { baseY = value; }

    public static double getBaseZ() { return baseZ; }
    public static void setBaseZ(double value) { baseZ = value; }

    public static HitType getCurrentHitType() { return currentHitType; }
    public static void setCurrentHitType(HitType type) { currentHitType = type; }

    public static List<SoundLayer> getCurrentImpactSounds() { return currentImpactSounds; }
    public static void setCurrentImpactSounds(List<SoundLayer> sounds) { currentImpactSounds = sounds; }

    public static double getMoveDirX() { return moveDirX; }
    public static void setMoveDirX(double value) { moveDirX = value; }

    public static double getMoveDirY() { return moveDirY; }
    public static void setMoveDirY(double value) { moveDirY = value; }

    public static double getMoveDirZ() { return moveDirZ; }
    public static void setMoveDirZ(double value) { moveDirZ = value; }

    public static boolean isDualHit() { return isDualHit; }
    public static void setIsDualHit(boolean value) { isDualHit = value; }

    public static boolean isOffhand() { return isOffhand; }
    public static void setIsOffhand(boolean value) { isOffhand = value; }

    public static boolean isPairedSecondaryAttack() { return PAIRED_SECONDARY_ATTACK.get(); }
    public static void setPairedSecondaryAttack(boolean value) { PAIRED_SECONDARY_ATTACK.set(value); }
}
