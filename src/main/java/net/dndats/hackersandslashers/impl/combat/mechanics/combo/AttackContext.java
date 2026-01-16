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
}
