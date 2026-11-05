package net.dndats.hackersandslashers.utils.helper;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * Helper utility for reading and writing persistent script variables to ItemStack CustomData components.
 */
public final class ItemStackScriptHelper {

    private ItemStackScriptHelper() {
    }

    /**
     * Reads a persistent script variable from the given ItemStack's CustomData component.
     *
     * @param stack The weapon or item stack.
     * @param name  The variable identifier.
     * @return The stored value, or null if unset.
     */
    @Nullable
    public static Object getPersistentVariable(ItemStack stack, String name) {
        if (stack == null || stack.isEmpty() || name == null) {
            return null;
        }
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (!customData.isEmpty() && customData.contains("hns_" + name)) {
            return customData.copyTag().getDouble("hns_" + name);
        }
        return null;
    }

    /**
     * Writes a persistent script variable to the given ItemStack's CustomData component.
     *
     * @param stack The weapon or item stack.
     * @param name  The variable identifier.
     * @param value The value to persist.
     */
    public static void setPersistentVariable(ItemStack stack, String name, Object value) {
        if (stack == null || stack.isEmpty() || name == null) {
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (value instanceof Number n) {
                tag.putDouble("hns_" + name, n.doubleValue());
            } else if (value instanceof Boolean b) {
                tag.putBoolean("hns_" + name, b);
            } else if (value != null) {
                tag.putString("hns_" + name, String.valueOf(value));
            }
        });
    }
}

