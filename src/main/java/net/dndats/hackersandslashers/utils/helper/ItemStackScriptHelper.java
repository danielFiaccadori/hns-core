package net.dndats.hackersandslashers.utils.helper;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * Helper utility for reading and writing typed, scoped persistent script variables
 * to {@link ItemStack} {@link DataComponents#CUSTOM_DATA} components.
 */
public final class ItemStackScriptHelper {

    private ItemStackScriptHelper() {
    }

    /**
     * Reads a persistent script variable from the given {@link ItemStack} without scope isolation.
     *
     * @param stack The weapon or item stack.
     * @param name  The variable identifier.
     * @return The stored typed value ({@link Double}, {@link Boolean}, {@link String}), or {@code null} if unset.
     */
    @Nullable
    public static Object getPersistentVariable(ItemStack stack, String name) {
        return getPersistentVariable(stack, null, name);
    }

    /**
     * Reads a typed persistent script variable from the given {@link ItemStack}'s {@code CustomData} component,
     * isolated by the owning script scope when provided.
     *
     * @param stack The weapon or item stack.
     * @param scope Optional script scope prefix isolating variables between scripts.
     * @param name  The variable identifier.
     * @return The stored typed value ({@link Double}, {@link Boolean}, {@link String}), or {@code null} if unset.
     */
    @Nullable
    public static Object getPersistentVariable(ItemStack stack, @Nullable String scope, String name) {
        if (stack == null || stack.isEmpty() || name == null) {
            return null;
        }
        String key = buildStorageKey(scope, name);
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (customData.isEmpty() || !customData.contains(key)) {
            return null;
        }
        CompoundTag tag = customData.copyTag();
        if (tag.contains(key, Tag.TAG_BYTE)) {
            return tag.getBoolean(key);
        }
        if (tag.contains(key, Tag.TAG_DOUBLE)) {
            return tag.getDouble(key);
        }
        if (tag.contains(key, Tag.TAG_FLOAT)) {
            return (double) tag.getFloat(key);
        }
        if (tag.contains(key, Tag.TAG_INT)) {
            return (double) tag.getInt(key);
        }
        if (tag.contains(key, Tag.TAG_LONG)) {
            return (double) tag.getLong(key);
        }
        if (tag.contains(key, Tag.TAG_STRING)) {
            return tag.getString(key);
        }
        return null;
    }

    /**
     * Writes a persistent script variable to the given {@link ItemStack} without scope isolation.
     *
     * @param stack The weapon or item stack.
     * @param name  The variable identifier.
     * @param value The value to persist.
     */
    public static void setPersistentVariable(ItemStack stack, String name, @Nullable Object value) {
        setPersistentVariable(stack, null, name, value);
    }

    /**
     * Writes a typed persistent script variable to the given {@link ItemStack}'s {@code CustomData} component,
     * isolated by the owning script scope when provided. Passing {@code null} removes the key.
     *
     * @param stack The weapon or item stack.
     * @param scope Optional script scope prefix isolating variables between scripts.
     * @param name  The variable identifier.
     * @param value The value to persist, or {@code null} to remove.
     */
    public static void setPersistentVariable(ItemStack stack, @Nullable String scope, String name, @Nullable Object value) {
        if (stack == null || stack.isEmpty() || name == null) {
            return;
        }
        String key = buildStorageKey(scope, name);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (value == null) {
                tag.remove(key);
            } else if (value instanceof Boolean b) {
                tag.putBoolean(key, b);
            } else if (value instanceof Number n) {
                tag.putDouble(key, n.doubleValue());
            } else {
                tag.putString(key, String.valueOf(value));
            }
        });
    }

    private static String buildStorageKey(@Nullable String scope, String name) {
        if (scope != null && !scope.isBlank()) {
            return "hns_" + scope + ":" + name;
        }
        return "hns_" + name;
    }
}

