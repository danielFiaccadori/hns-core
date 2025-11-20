package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.minecraft.world.item.ItemStack;

public class AttackContext {

    private static final ThreadLocal<ItemStack> OVERRIDE_ITEM = new ThreadLocal<>();

    public static void setOverride(ItemStack stack) {
        OVERRIDE_ITEM.set(stack);
    }

    public static ItemStack getOverride() {
        return OVERRIDE_ITEM.get();
    }

    public static void clear() {
        OVERRIDE_ITEM.remove();
    }

}
