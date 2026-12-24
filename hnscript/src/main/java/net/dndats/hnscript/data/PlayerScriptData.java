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

public class PlayerScriptData implements INBTSerializable<CompoundTag> {

    private final Map<String, Object> persistentVariables = new ConcurrentHashMap<>();
    private final Map<String, Object> transientVariables = new ConcurrentHashMap<>();

    public PlayerScriptData() {
    }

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

    public boolean hasVariable(String name) {
        return name != null && (this.transientVariables.containsKey(name) || this.persistentVariables.containsKey(name));
    }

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

    public static String scopedKey(@Nullable String scope, @NotNull String name) {
        return (scope != null && !scope.isEmpty()) ? scope + ":" + name : name;
    }

    public void setTransientVariable(@Nullable String scope, @NotNull String name, @Nullable Object value) {
        if (name == null) {
            return;
        }
        setTransientVariable(scopedKey(scope, name), value);
    }

    public void setPersistentVariable(@Nullable String scope, @NotNull String name, @Nullable Object value) {
        if (name == null) {
            return;
        }
        setPersistentVariable(scopedKey(scope, name), value);
    }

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

    public boolean isPersistent(String name) {
        return name != null && this.persistentVariables.containsKey(name);
    }

    public void clearTransient() {
        this.transientVariables.clear();
    }

    public void clear() {
        this.transientVariables.clear();
        this.persistentVariables.clear();
    }

    public Map<String, Object> getPersistentVariables() {
        return Collections.unmodifiableMap(this.persistentVariables);
    }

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
