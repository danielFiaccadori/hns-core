package net.dndats.hnscript.utils.helper;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

public final class ItemStackScriptHelper {

    private ItemStackScriptHelper() {
    }

    @Nullable
    public static Object getPersistentVariable(ItemStack stack, String name) {
        return getPersistentVariable(stack, null, name);
    }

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

    public static void setPersistentVariable(ItemStack stack, String name, @Nullable Object value) {
        setPersistentVariable(stack, null, name, value);
    }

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

