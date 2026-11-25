package net.dndats.hackersandslashers.common.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Data attachment storing numeric pools and last-use timestamps for data-driven HnScript
 * {@code resource { ... }} definitions on players.
 */
public class CustomResourcesData implements INBTSerializable<CompoundTag> {

    private final Map<String, Float> values = new ConcurrentHashMap<>();
    private final Map<String, Long> lastUsageGameTimes = new ConcurrentHashMap<>();
    private boolean initialized = false;

    public CustomResourcesData() {
    }

    public boolean hasValue(@Nullable ResourceLocation id) {
        return id != null && this.values.containsKey(id.toString());
    }

    public float getValue(@Nullable ResourceLocation id, float defaultValue) {
        if (id == null) {
            return defaultValue;
        }
        return this.values.getOrDefault(id.toString(), defaultValue);
    }

    public void setValue(@Nullable ResourceLocation id, float value) {
        if (id == null) {
            return;
        }
        String key = id.toString();
        if (Float.isFinite(value)) {
            this.values.put(key, value);
        }
    }

    public long getLastUsageGameTime(@Nullable ResourceLocation id) {
        return id != null ? this.lastUsageGameTimes.getOrDefault(id.toString(), 0L) : 0L;
    }

    public void markUsage(@Nullable ResourceLocation id, long gameTime) {
        if (id != null) {
            this.lastUsageGameTimes.put(id.toString(), gameTime);
        }
    }

    public boolean isInitialized() {
        return this.initialized;
    }

    public void markInitialized() {
        this.initialized = true;
    }

    public Map<String, Float> getAllValues() {
        return Collections.unmodifiableMap(new HashMap<>(this.values));
    }

    public void replaceAllValues(@Nullable Map<String, Float> incoming) {
        this.values.clear();
        if (incoming != null) {
            this.values.putAll(incoming);
        }
        this.initialized = true;
    }

    @Override
    public @NotNull CompoundTag serializeNBT(@NotNull HolderLookup.Provider provider) {
        CompoundTag root = new CompoundTag();
        root.putBoolean("initialized", this.initialized);

        CompoundTag valTag = new CompoundTag();
        this.values.forEach(valTag::putFloat);
        root.put("values", valTag);

        CompoundTag usageTag = new CompoundTag();
        this.lastUsageGameTimes.forEach(usageTag::putLong);
        root.put("lastUsage", usageTag);
        return root;
    }

    @Override
    public void deserializeNBT(@NotNull HolderLookup.Provider provider, @NotNull CompoundTag nbt) {
        this.values.clear();
        this.lastUsageGameTimes.clear();
        this.initialized = nbt.getBoolean("initialized");

        if (nbt.contains("values")) {
            CompoundTag valTag = nbt.getCompound("values");
            for (String key : valTag.getAllKeys()) {
                this.values.put(key, valTag.getFloat(key));
            }
        }
        if (nbt.contains("lastUsage")) {
            CompoundTag usageTag = nbt.getCompound("lastUsage");
            for (String key : usageTag.getAllKeys()) {
                this.lastUsageGameTimes.put(key, usageTag.getLong(key));
            }
        }
    }
}
