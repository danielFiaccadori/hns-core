package net.dndats.hnscript.scripting.ast;

import net.dndats.hnscript.data.PlayerScriptData;
import net.dndats.hnscript.network.S2C_PacketSyncScriptVars;
import net.dndats.hnscript.scripting.execution.PublicScriptRegistry;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.setup.HnsDataAttachments;
import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.api.SimpleHnsContext;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.helper.ItemStackScriptHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class ScriptExecutionContext {

    public static final int MAX_CALL_DEPTH = 32;
    private static final Object MISSING_CACHE_ENTRY = new Object();

    private final Player player;
    private final Entity target;
    @Nullable
    private final Entity subject;
    private final ItemStack weapon;
    private final Level level;
    private final HnsActionContext hostContext;
    private final String scope;
    @Nullable
    private final String publicScope;

    private final Map<String, Object> localVariables;
    private final Set<String> frameLocalVarNames;
    private final Map<String, Object> persistentCache;
    private final Set<String> dirtyPersistentVars;
    private final Map<String, S2C_PacketSyncScriptVars.VarEntry> dirtyEntityVars;
    private final boolean[] returnFlag;
    private final Object[] returnValue;
    private final Map<String, Object> eventParameters;
    private final Map<String, Object> staticVariables;
    private final Set<String> persistentVarNames;
    private final Set<String> publicVarNames;
    private final Map<String, Object> initialLocalDefaults;
    private final Map<String, Object> persistentDefaults;
    private final Map<String, Object> headlessQualifiedVars;
    private final int callDepth;

    public ScriptExecutionContext(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable Level level,
            @Nullable HnsActionContext hostContext,
            @Nullable Map<String, Object> staticVariables,
            @Nullable Set<String> persistentVarNames
    ) {
        this(player, target, null, weapon, level, hostContext, null, null,
                new HashMap<>(), new HashSet<>(), new HashMap<>(), new HashSet<>(), new LinkedHashMap<>(),
                new boolean[]{false}, new Object[]{null},
                hostContext != null ? hostContext.parameters() : Collections.emptyMap(),
                staticVariables, persistentVarNames, Collections.emptySet(),
                Collections.emptyMap(), Collections.emptyMap(), new HashMap<>(), 0);
    }

    public ScriptExecutionContext(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable Level level,
            @Nullable HnsActionContext hostContext,
            @Nullable String scope,
            @Nullable Map<String, Object> staticVariables,
            @Nullable Set<String> persistentVarNames
    ) {
        this(player, target, null, weapon, level, hostContext, scope, null,
                new HashMap<>(), new HashSet<>(), new HashMap<>(), new HashSet<>(), new LinkedHashMap<>(),
                new boolean[]{false}, new Object[]{null},
                hostContext != null ? hostContext.parameters() : Collections.emptyMap(),
                staticVariables, persistentVarNames, Collections.emptySet(),
                Collections.emptyMap(), Collections.emptyMap(), new HashMap<>(), 0);
    }

    public ScriptExecutionContext(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable Level level,
            @Nullable HnsActionContext hostContext,
            @Nullable String scope,
            @Nullable Map<String, Object> eventParameters,
            @Nullable Map<String, Object> staticVariables,
            @Nullable Set<String> persistentVarNames
    ) {
        this(player, target, hostContext != null ? hostContext.subject() : null,
                weapon, level, hostContext, scope, null,
                new HashMap<>(), new HashSet<>(), new HashMap<>(), new HashSet<>(), new LinkedHashMap<>(),
                new boolean[]{false}, new Object[]{null},
                eventParameters, staticVariables, persistentVarNames, Collections.emptySet(),
                Collections.emptyMap(), Collections.emptyMap(), new HashMap<>(), 0);
    }

    public ScriptExecutionContext(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable Level level,
            @Nullable HnsActionContext hostContext,
            @Nullable String scope,
            @Nullable String publicScope,
            @Nullable Map<String, Object> eventParameters,
            @Nullable Map<String, Object> staticVariables,
            @Nullable Map<String, Object> initialLocalDefaults,
            @Nullable Map<String, Object> persistentDefaults,
            @Nullable Set<String> publicVarNames
    ) {
        this(player, target, hostContext != null ? hostContext.subject() : null,
                weapon, level, hostContext, scope, publicScope,
                new HashMap<>(), new HashSet<>(), new HashMap<>(), new HashSet<>(), new LinkedHashMap<>(),
                new boolean[]{false}, new Object[]{null},
                eventParameters, staticVariables,
                persistentDefaults != null ? persistentDefaults.keySet() : Collections.emptySet(),
                publicVarNames, initialLocalDefaults, persistentDefaults, new HashMap<>(), 0);
    }

    private ScriptExecutionContext(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable Entity subject,
            @Nullable ItemStack weapon,
            @Nullable Level level,
            @Nullable HnsActionContext hostContext,
            @Nullable String scope,
            @Nullable String publicScope,
            Map<String, Object> sharedLocalVariables,
            @Nullable Set<String> frameLocalVarNames,
            @Nullable Map<String, Object> persistentCache,
            @Nullable Set<String> dirtyPersistentVars,
            @Nullable Map<String, S2C_PacketSyncScriptVars.VarEntry> dirtyEntityVars,
            @Nullable boolean[] returnFlag,
            @Nullable Object[] returnValue,
            @Nullable Map<String, Object> eventParameters,
            @Nullable Map<String, Object> staticVariables,
            @Nullable Set<String> persistentVarNames,
            @Nullable Set<String> publicVarNames,
            @Nullable Map<String, Object> initialLocalDefaults,
            @Nullable Map<String, Object> persistentDefaults,
            @Nullable Map<String, Object> headlessQualifiedVars,
            int callDepth
    ) {
        this.player = player;
        this.target = target;
        this.subject = subject;
        this.weapon = weapon;
        this.level = level != null ? level : (player != null ? player.level() : (target != null ? target.level() : null));
        this.hostContext = hostContext;
        this.scope = scope;
        this.publicScope = publicScope;
        this.localVariables = sharedLocalVariables != null ? sharedLocalVariables : new HashMap<>();
        this.frameLocalVarNames = frameLocalVarNames != null ? frameLocalVarNames : new HashSet<>();
        this.persistentCache = persistentCache != null ? persistentCache : new HashMap<>();
        this.dirtyPersistentVars = dirtyPersistentVars != null ? dirtyPersistentVars : new HashSet<>();
        this.dirtyEntityVars = dirtyEntityVars != null ? dirtyEntityVars : new LinkedHashMap<>();
        this.returnFlag = returnFlag != null ? returnFlag : new boolean[]{false};
        this.returnValue = returnValue != null ? returnValue : new Object[]{null};
        this.eventParameters = eventParameters != null ? new HashMap<>(eventParameters) : Collections.emptyMap();
        this.staticVariables = new HashMap<>();
        if (staticVariables != null) {
            this.staticVariables.putAll(staticVariables);
        }
        this.persistentVarNames = persistentVarNames != null ? persistentVarNames : Collections.emptySet();
        this.publicVarNames = publicVarNames != null ? publicVarNames : Collections.emptySet();
        this.initialLocalDefaults = initialLocalDefaults != null ? initialLocalDefaults : Collections.emptyMap();
        this.persistentDefaults = persistentDefaults != null ? persistentDefaults : Collections.emptyMap();
        this.headlessQualifiedVars = headlessQualifiedVars != null ? headlessQualifiedVars : new HashMap<>();
        this.callDepth = callDepth;
    }

    public ScriptExecutionContext(@Nullable Player player, @Nullable Entity target, @Nullable ItemStack weapon, @Nullable Level level) {
        this(player, target, weapon, level, null, Collections.emptyMap(), Collections.emptySet());
    }

    public ScriptExecutionContext(HnsActionContext hostContext) {
        this(
                hostContext != null ? hostContext.player() : null,
                hostContext != null ? hostContext.target() : null,
                hostContext != null ? hostContext.weapon() : null,
                hostContext != null ? hostContext.level() : null,
                hostContext,
                null,
                hostContext != null ? hostContext.parameters() : Collections.emptyMap(),
                Collections.emptyMap(),
                Collections.emptySet()
        );
    }

    public boolean canDescendCallStack() {
        return this.callDepth < MAX_CALL_DEPTH;
    }

    public ScriptExecutionContext enterLibraryFrame(
            Map<String, Object> frameLocals,
            @Nullable Map<String, Object> libraryStaticVars
    ) {
        Set<String> frameNames = new HashSet<>();
        if (frameLocals != null) {
            frameNames.addAll(frameLocals.keySet());
        }
        return new ScriptExecutionContext(
                this.player,
                this.target,
                this.subject,
                this.weapon,
                this.level,
                this.hostContext,
                this.scope,
                this.publicScope,
                frameLocals,
                frameNames,
                new HashMap<>(),
                new HashSet<>(),
                new LinkedHashMap<>(),
                new boolean[]{false},
                new Object[]{null},
                this.eventParameters,
                libraryStaticVars,
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptyMap(),
                Collections.emptyMap(),
                this.headlessQualifiedVars,
                this.callDepth + 1
        );
    }

    public void requestReturn() {
        requestReturn(null);
    }

    public void requestReturn(@Nullable Object value) {
        this.returnValue[0] = value;
        this.returnFlag[0] = true;
    }

    public boolean isReturned() {
        return this.returnFlag[0];
    }

    @Nullable
    public Object getReturnValue() {
        return this.returnValue[0];
    }

    public ScriptExecutionContext withSubject(@Nullable Entity newSubject) {
        HnsActionContext scopedCombat = this.hostContext != null
                ? this.hostContext.withSubject(newSubject)
                : new SimpleHnsContext(this.player, this.target, newSubject, this.weapon, this.eventParameters);
        Map<String, S2C_PacketSyncScriptVars.VarEntry> scopedDirtyEntityVars =
                (newSubject != null && newSubject != this.player)
                        ? new LinkedHashMap<>()
                        : this.dirtyEntityVars;
        return new ScriptExecutionContext(
                this.player,
                this.target,
                newSubject,
                this.weapon,
                this.level,
                scopedCombat,
                this.scope,
                this.publicScope,
                this.localVariables,
                this.frameLocalVarNames,
                this.persistentCache,
                this.dirtyPersistentVars,
                scopedDirtyEntityVars,
                this.returnFlag,
                this.returnValue,
                this.eventParameters,
                this.staticVariables,
                this.persistentVarNames,
                this.publicVarNames,
                this.initialLocalDefaults,
                this.persistentDefaults,
                this.headlessQualifiedVars,
                this.callDepth
        );
    }

    public Player player() {
        return this.player;
    }

    public Entity target() {
        return this.target;
    }

    @Nullable
    public Entity subject() {
        return this.subject;
    }

    public ItemStack weapon() {
        return this.weapon != null ? this.weapon : ItemStack.EMPTY;
    }

    public Level level() {
        return this.level;
    }

    @Nullable
    public String scope() {
        return this.scope;
    }

    public Map<String, Object> eventParameters() {
        return Collections.unmodifiableMap(this.eventParameters);
    }

    public HnsActionContext toActionContext() {
        if (this.hostContext != null) {
            return this.hostContext.subject() == this.subject
                    ? this.hostContext
                    : this.hostContext.withSubject(this.subject);
        }
        return new SimpleHnsContext(this.player, this.target, this.subject, this.weapon, this.eventParameters);
    }

    @Nullable
    public Entity resolveEntity(@Nullable String paramName) {
        if (paramName == null || paramName.isBlank()) {
            return null;
        }
        String key = paramName.trim();
        if (key.startsWith("event.")) {
            key = key.substring("event.".length()).trim();
        }
        if ("self".equalsIgnoreCase(key) || "subject".equalsIgnoreCase(key)) {
            return this.subject != null ? this.subject : this.player;
        }
        Object direct = this.eventParameters.get(key);
        if (direct instanceof Entity entity) {
            return entity;
        }
        String lower = key.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, Object> entry : this.eventParameters.entrySet()) {
            if (entry.getKey().toLowerCase(Locale.ROOT).equals(lower) && entry.getValue() instanceof Entity entity) {
                return entity;
            }
        }
        if ("player".equals(lower)) {
            return this.player;
        }
        if ("target".equals(lower)) {
            return this.target;
        }
        if ("subject".equals(lower)) {
            return this.subject != null ? this.subject : this.player;
        }
        return null;
    }

    @Nullable
    public Object getEventParameter(@Nullable String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        if (this.eventParameters.containsKey(name)) {
            return this.eventParameters.get(name);
        }
        if ("player".equals(name)) {
            return this.player;
        }
        if ("target".equals(name)) {
            return this.target;
        }
        if ("subject".equals(name)) {
            return this.subject != null ? this.subject : this.player;
        }
        return null;
    }

    public void declareFrameVariable(@Nullable String name, @Nullable Object value) {
        if (name == null) {
            return;
        }
        this.frameLocalVarNames.add(name);
        this.localVariables.put(name, value);
    }

    @Nullable
    private Entity resolveStorageEntity() {
        return this.subject != null ? this.subject : this.player;
    }

    @Nullable
    private String effectiveScope(String varName) {
        if (this.publicScope != null && this.publicVarNames.contains(varName)) {
            return this.publicScope;
        }
        return this.scope;
    }

    @Nullable
    private PlayerScriptData getScriptData(@Nullable Entity entity) {
        return entity != null ? entity.getData(HnsDataAttachments.PLAYER_SCRIPT_DATA) : null;
    }

    private void writeEntityScriptVar(
            PlayerScriptData data,
            @Nullable String targetScope,
            String name,
            boolean isPersistent,
            @Nullable Object value
    ) {
        String scopedKey = PlayerScriptData.scopedKey(targetScope, name);
        Object previous = isPersistent
                ? data.getPersistentVariables().get(scopedKey)
                : data.getTransientVariables().get(scopedKey);
        if (isPersistent) {
            data.setPersistentVariable(targetScope, name, value);
        } else {
            data.setTransientVariable(targetScope, name, value);
        }
        if (!Objects.equals(previous, value)) {
            this.dirtyEntityVars.put(scopedKey, new S2C_PacketSyncScriptVars.VarEntry(scopedKey, isPersistent, value));
        }
    }

    @Nullable
    private ScriptableObject resolvePublicTarget(String targetScriptId, String variableName, String operation) {
        ScriptableObject targetObj = PublicScriptRegistry.resolve(targetScriptId);
        if (targetObj == null) {
            FancyLogger.recordDatapackError(
                    "SCRIPT_PUBLIC_VAR",
                    targetScriptId + "." + variableName,
                    "Unknown script target '" + targetScriptId + "' during " + operation,
                    "Verify the target script ID exists and is loaded."
            );
            return null;
        }
        if (!targetObj.getPublicVariables().contains(variableName)) {
            String targetIdStr = targetObj.getId() != null ? targetObj.getId().toString() : targetScriptId;
            FancyLogger.recordDatapackError(
                    "SCRIPT_VISIBILITY",
                    targetIdStr + "." + variableName,
                    "Variable '" + variableName + "' on '" + targetIdStr + "' is private and cannot be accessed externally.",
                    "Declare it with the 'public' modifier (e.g. 'public local var " + variableName + " = ...') to allow cross-script access."
            );
            return null;
        }
        return targetObj;
    }

    @Nullable
    public Object getQualifiedVariable(String targetScriptId, String variableName) {
        if (targetScriptId == null || variableName == null) {
            return null;
        }
        ScriptableObject targetObj = resolvePublicTarget(targetScriptId, variableName, "read");
        if (targetObj == null) {
            return null;
        }
        String targetScope = targetObj.getId() != null ? targetObj.getId().toString() : targetScriptId;
        Entity storageEntity = resolveStorageEntity();
        PlayerScriptData data = getScriptData(storageEntity);
        if (data != null) {
            String exactKey = PlayerScriptData.scopedKey(targetScope, variableName);
            if (data.hasVariable(exactKey)) {
                return data.getVariable(exactKey);
            }
        } else {
            String fallbackKey = PlayerScriptData.scopedKey(targetScope, variableName);
            if (this.headlessQualifiedVars.containsKey(fallbackKey)) {
                return this.headlessQualifiedVars.get(fallbackKey);
            }
        }

        if (targetObj.getPersistentVariables().containsKey(variableName)
                && this.subject == null && this.weapon != null && !this.weapon.isEmpty()) {
            Object weaponVal = ItemStackScriptHelper.getPersistentVariable(this.weapon, targetScope, variableName);
            if (weaponVal != null) {
                return weaponVal;
            }
        }

        if (targetObj.getInitialLocalVariables().containsKey(variableName)) {
            return targetObj.getInitialLocalVariables().get(variableName);
        }
        if (targetObj.getPersistentVariables().containsKey(variableName)) {
            return targetObj.getPersistentVariables().get(variableName);
        }
        if (targetObj.getDeclaredParameters().containsKey(variableName)) {
            return targetObj.getDeclaredParameters().get(variableName);
        }
        return targetObj.getStaticVariables().get(variableName);
    }

    public void setQualifiedVariable(String targetScriptId, String variableName, @Nullable Object value) {
        if (targetScriptId == null || variableName == null) {
            return;
        }
        ScriptableObject targetObj = resolvePublicTarget(targetScriptId, variableName, "assignment");
        if (targetObj == null) {
            return;
        }
        String targetScope = targetObj.getId() != null ? targetObj.getId().toString() : targetScriptId;
        boolean isPersistent = targetObj.getPersistentVariables().containsKey(variableName);
        boolean isMutableLocal = targetObj.getInitialLocalVariables().containsKey(variableName);
        if (!isPersistent && !isMutableLocal) {
            FancyLogger.recordDatapackError(
                    "SCRIPT_IMMUTABLE_VAR",
                    targetScope + "." + variableName,
                    "Cannot assign to immutable public variable '" + variableName + "' on '" + targetScope + "'",
                    "Only 'public local var' and 'public persistent var' can be reassigned externally."
            );
            return;
        }

        Entity storageEntity = resolveStorageEntity();
        if (isPersistent && this.subject == null && this.weapon != null && !this.weapon.isEmpty()) {
            ItemStackScriptHelper.setPersistentVariable(this.weapon, targetScope, variableName, value);
            return;
        }

        PlayerScriptData data = getScriptData(storageEntity);
        if (data != null) {
            writeEntityScriptVar(data, targetScope, variableName, isPersistent, value);
        } else {
            this.headlessQualifiedVars.put(PlayerScriptData.scopedKey(targetScope, variableName), value);
        }
    }

    @Nullable
    public Object getVariable(String name) {
        if (name == null) {
            return null;
        }

        if (this.frameLocalVarNames.contains(name)) {
            return this.localVariables.get(name);
        }

        Entity storageEntity = resolveStorageEntity();
        String effScope = effectiveScope(name);
        PlayerScriptData data = getScriptData(storageEntity);

        // Entity storage (LivingEntity: subject inside 'at', or owning player)
        if (data != null) {
            String exactKey = PlayerScriptData.scopedKey(effScope, name);
            if (data.hasVariable(exactKey)) {
                return data.getVariable(exactKey);
            }
        } else if (this.localVariables.containsKey(name)) {
            // Headless unit test fallback when no attached entity exists
            return this.localVariables.get(name);
        }

        // Cached persistent ItemStack custom data (only when operating on caster/weapon, not inside foreign 'at' scope)
        if (this.subject == null && this.weapon != null && !this.weapon.isEmpty()) {
            if (this.persistentCache.containsKey(name)) {
                Object cached = this.persistentCache.get(name);
                if (cached != MISSING_CACHE_ENTRY) {
                    return cached;
                }
            } else {
                Object weaponVal = ItemStackScriptHelper.getPersistentVariable(this.weapon, effScope, name);
                this.persistentCache.put(name, weaponVal != null ? weaponVal : MISSING_CACHE_ENTRY);
                if (weaponVal != null) {
                    return weaponVal;
                }
            }
        }

        // Declared initial local / persistent / static defaults
        if (this.initialLocalDefaults.containsKey(name)) {
            return this.initialLocalDefaults.get(name);
        }
        if (this.persistentDefaults.containsKey(name)) {
            return this.persistentDefaults.get(name);
        }
        if (this.staticVariables.containsKey(name)) {
            return this.staticVariables.get(name);
        }

        return null;
    }

    public void setVariable(String name, Object value) {
        if (name == null) {
            return;
        }

        if (this.frameLocalVarNames.contains(name)) {
            this.localVariables.put(name, value);
            return;
        }

        boolean isPersistent = this.persistentVarNames.contains(name);
        Entity storageEntity = resolveStorageEntity();
        String effScope = effectiveScope(name);

        if (isPersistent && this.subject == null && this.weapon != null && !this.weapon.isEmpty()) {
            this.persistentCache.put(name, value != null ? value : MISSING_CACHE_ENTRY);
            this.dirtyPersistentVars.add(name);
        } else {
            PlayerScriptData data = getScriptData(storageEntity);
            if (data != null) {
                writeEntityScriptVar(data, effScope, name, isPersistent, value);
            } else {
                this.localVariables.put(name, value);
                if (this.publicScope != null && this.publicVarNames.contains(name)) {
                    this.headlessQualifiedVars.put(PlayerScriptData.scopedKey(this.publicScope, name), value);
                }
            }
        }
    }

    public List<S2C_PacketSyncScriptVars.VarEntry> drainDirtyEntityVars() {
        if (this.dirtyEntityVars.isEmpty()) {
            return List.of();
        }
        List<S2C_PacketSyncScriptVars.VarEntry> drained = List.copyOf(this.dirtyEntityVars.values());
        this.dirtyEntityVars.clear();
        return drained;
    }

    public void flushPersistentVariables() {
        if (!this.dirtyPersistentVars.isEmpty() && this.weapon != null && !this.weapon.isEmpty()) {
            for (String name : this.dirtyPersistentVars) {
                Object cached = this.persistentCache.get(name);
                Object valToWrite = (cached == MISSING_CACHE_ENTRY) ? null : cached;
                ItemStackScriptHelper.setPersistentVariable(this.weapon, effectiveScope(name), name, valToWrite);
            }
        }
        this.dirtyPersistentVars.clear();

        List<S2C_PacketSyncScriptVars.VarEntry> entityDeltas = drainDirtyEntityVars();
        Entity syncTarget = resolveStorageEntity();
        if (!entityDeltas.isEmpty() && syncTarget instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            PacketDistributor.sendToPlayer(serverPlayer, S2C_PacketSyncScriptVars.delta(entityDeltas));
        }
    }

    public static double toDouble(@Nullable Object obj) {
        if (obj instanceof Number n) {
            return n.doubleValue();
        }
        if (obj instanceof Boolean b) {
            return b ? 1.0 : 0.0;
        }
        if (obj != null) {
            try {
                return Double.parseDouble(String.valueOf(obj));
            } catch (NumberFormatException ignored) {
            }
        }
        return 0.0;
    }

    public static boolean toBoolean(@Nullable Object obj) {
        if (obj instanceof Boolean b) {
            return b;
        }
        if (obj instanceof Number n) {
            return n.doubleValue() != 0.0;
        }
        if (obj != null) {
            String str = String.valueOf(obj).trim();
            return !str.isEmpty() && !str.equalsIgnoreCase("false") && !str.equals("0");
        }
        return false;
    }
}
