package net.dndats.hnscript.data;

import net.dndats.hnscript.network.S2C_PacketSyncScriptVars;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Data attachment component storing dynamic script variables per entity (players or mobs).
 * Separates transient in-memory variables (local var) from persistent variables (persistent var).
 */
public class PlayerScriptData implements INBTSerializable<CompoundTag> {

    private final Map<String, Object> persistentVariables = new ConcurrentHashMap<>();
    private final Map<String, Object> transientVariables = new ConcurrentHashMap<>();

    public PlayerScriptData() {
    }

    /**
     * Gets a variable value by name, searching transient local memory first, then persistent.
     *
     * @param name The variable identifier.
     * @return The stored value, or null if absent.
     */
    @Nullable
    public Object getVariable(String name) {
        if (name == null) {
            return null;
        }
        if (this.transientVariables.containsKey(name)) {
            return this.transientVariables.get(name);
        }
        return this.persistentVariables.get(name);
    }

    /**
     * Sets a transient (in-memory only) variable.
     *
     * @param name  The variable identifier.
     * @param value The value to store.
     */
    public void setTransientVariable(String name, Object value) {
        if (name == null) {
            return;
        }
        if (value == null) {
            this.transientVariables.remove(name);
        } else {
            this.transientVariables.put(name, value);
        }
    }

    /**
     * Sets a persistent variable that survives across saves and relogs.
     *
     * @param name  The variable identifier.
     * @param value The value to store.
     */
    public void setPersistentVariable(String name, Object value) {
        if (name == null) {
            return;
        }
        if (value == null) {
            this.persistentVariables.remove(name);
        } else {
            this.persistentVariables.put(name, value);
        }
    }

    /**
     * Default setter: defaults to transient memory unless variable already exists in persistent memory.
     *
     * @param name  The variable identifier.
     * @param value The value to store.
     */
    public void setVariable(String name, Object value) {
        if (name == null) {
            return;
        }
        if (this.persistentVariables.containsKey(name)) {
            setPersistentVariable(name, value);
        } else {
            setTransientVariable(name, value);
        }
    }

    /**
     * Checks if a variable exists in either transient or persistent storage.
     *
     * @param name The variable identifier.
     * @return True if the variable is defined.
     */
    public boolean hasVariable(String name) {
        return name != null && (this.transientVariables.containsKey(name) || this.persistentVariables.containsKey(name));
    }

    /**
     * Resolves a variable value by scoped name first, then by unscoped name.
     *
     * @param scope Optional scope prefix (e.g. sourceKey).
     * @param name  The variable identifier.
     * @return The stored value, or null if absent.
     */
    @Nullable
    public Object getVariable(@Nullable String scope, @NotNull String name) {
        if (name == null) {
            return null;
        }
        if (scope != null && !scope.isEmpty()) {
            Object scopedVal = getVariable(scope + ":" + name);
            if (scopedVal != null) {
                return scopedVal;
            }
        }
        return getVariable(name);
    }

    /**
     * Formats the scoped storage key for a variable name.
     */
    public static String scopedKey(@Nullable String scope, @NotNull String name) {
        return (scope != null && !scope.isEmpty()) ? scope + ":" + name : name;
    }

    /**
     * Sets a transient variable under a specific scope.
     *
     * @param scope Optional scope prefix.
     * @param name  The variable identifier.
     * @param value The value to store.
     */
    public void setTransientVariable(@Nullable String scope, @NotNull String name, @Nullable Object value) {
        if (name == null) {
            return;
        }
        setTransientVariable(scopedKey(scope, name), value);
    }

    /**
     * Sets a persistent variable under a specific scope.
     *
     * @param scope Optional scope prefix.
     * @param name  The variable identifier.
     * @param value The value to store.
     */
    public void setPersistentVariable(@Nullable String scope, @NotNull String name, @Nullable Object value) {
        if (name == null) {
            return;
        }
        setPersistentVariable(scopedKey(scope, name), value);
    }

    /**
     * Applies a full snapshot or incremental delta synced from the server onto this client attachment.
     */
    public void applySync(boolean fullSnapshot, @Nullable List<S2C_PacketSyncScriptVars.VarEntry> entries) {
        if (fullSnapshot) {
            clear();
        }
        if (entries == null || entries.isEmpty()) {
            return;
        }
        for (S2C_PacketSyncScriptVars.VarEntry entry : entries) {
            if (entry == null || entry.key() == null || entry.key().isEmpty()) {
                continue;
            }
            if (entry.persistent()) {
                setPersistentVariable(entry.key(), entry.value());
            } else {
                setTransientVariable(entry.key(), entry.value());
            }
        }
    }

    /**
     * Checks if a variable exists in either scoped or unscoped storage.
     *
     * @param scope Optional scope prefix.
     * @param name  The variable identifier.
     * @return True if variable is present.
     */
    public boolean hasVariable(@Nullable String scope, @NotNull String name) {
        if (name == null) {
            return false;
        }
        if (scope != null && !scope.isEmpty()) {
            if (hasVariable(scope + ":" + name)) {
                return true;
            }
        }
        return hasVariable(name);
    }

    /**
     * Checks if a variable is specifically persistent.
     *
     * @param name The variable identifier.
     * @return True if stored in persistent variables.
     */
    public boolean isPersistent(String name) {
        return name != null && this.persistentVariables.containsKey(name);
    }

    /**
     * Clears all transient in-memory variables (e.g. on unequip or combat reset).
     */
    public void clearTransient() {
        this.transientVariables.clear();
    }

    /**
     * Clears all variables (both transient and persistent).
     */
    public void clear() {
        this.transientVariables.clear();
        this.persistentVariables.clear();
    }

    /**
     * Retrieves an unmodifiable view of all persistent variables.
     *
     * @return Unmodifiable map of persistent variables.
     */
    public Map<String, Object> getPersistentVariables() {
        return Collections.unmodifiableMap(this.persistentVariables);
    }

    /**
     * Retrieves an unmodifiable view of all transient variables.
     *
     * @return Unmodifiable map of transient variables.
     */
    public Map<String, Object> getTransientVariables() {
        return Collections.unmodifiableMap(this.transientVariables);
    }

    @Override
    public @NotNull CompoundTag serializeNBT(HolderLookup.@NotNull Provider provider) {
        CompoundTag tag = new CompoundTag();
        for (Map.Entry<String, Object> entry : this.persistentVariables.entrySet()) {
            String key = entry.getKey();
            Object val = entry.getValue();
            if (val instanceof Number n) {
                tag.putDouble(key, n.doubleValue());
            } else if (val instanceof Boolean b) {
                tag.putBoolean(key, b);
            } else if (val != null) {
                tag.putString(key, String.valueOf(val));
            }
        }
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, @NotNull CompoundTag tag) {
        this.persistentVariables.clear();
        for (String key : tag.getAllKeys()) {
            if (tag.contains(key, CompoundTag.TAG_DOUBLE)) {
                this.persistentVariables.put(key, tag.getDouble(key));
            } else if (tag.contains(key, CompoundTag.TAG_BYTE) && (tag.getByte(key) == 0 || tag.getByte(key) == 1)) {
                this.persistentVariables.put(key, tag.getBoolean(key));
            } else if (tag.contains(key, CompoundTag.TAG_STRING)) {
                this.persistentVariables.put(key, tag.getString(key));
            } else if (tag.contains(key, CompoundTag.TAG_INT)) {
                this.persistentVariables.put(key, tag.getInt(key));
            } else if (tag.contains(key, CompoundTag.TAG_FLOAT)) {
                this.persistentVariables.put(key, tag.getFloat(key));
            }
        }
    }
}
