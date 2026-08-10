package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.minecraft.world.item.ItemStack;

public class AttackContext {

    private static boolean isHitboxAttack = false;

    private static boolean isPowerAttack = false;
    private static float powerAttackMultiplier = 1.0f;

    private static boolean isSweepAttack = false;
    private static final ThreadLocal<ItemStack> OVERRIDE_ITEM = new ThreadLocal<>();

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

    public static void clear() {
        OVERRIDE_ITEM.remove();
        isSweepAttack = false;
        isHitboxAttack = false;
        isPowerAttack = false;
        powerAttackMultiplier = 1.0f;
        hasExactHitPos = false;
        hitX = 0; hitY = 0; hitZ = 0;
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
}
