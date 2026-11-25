package net.dndats.hnscript.scripting.ast;

import net.dndats.hnscript.data.PlayerScriptData;
import net.dndats.hnscript.network.S2C_PacketSyncScriptVars;
import net.dndats.hnscript.setup.HnsDataAttachments;
import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.api.SimpleHnsContext;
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

/**
 * Execution context carrying state, targets, weapon references, named event parameters,
 * active scoped subject, and variable scopes during procedural script execution.
 * Integrates hybrid storage: transient in-memory on LivingEntity, persistent in ItemStack custom data.
 */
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
        this(player, target, null, weapon, level, hostContext, null,
                new HashMap<>(), new HashSet<>(), new HashMap<>(), new HashSet<>(), new LinkedHashMap<>(),
                new boolean[]{false}, new Object[]{null},
                hostContext != null ? hostContext.parameters() : Collections.emptyMap(),
                staticVariables, persistentVarNames, 0);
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
        this(player, target, null, weapon, level, hostContext, scope,
                new HashMap<>(), new HashSet<>(), new HashMap<>(), new HashSet<>(), new LinkedHashMap<>(),
                new boolean[]{false}, new Object[]{null},
                hostContext != null ? hostContext.parameters() : Collections.emptyMap(),
                staticVariables, persistentVarNames, 0);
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
                weapon, level, hostContext, scope,
                new HashMap<>(), new HashSet<>(), new HashMap<>(), new HashSet<>(), new LinkedHashMap<>(),
                new boolean[]{false}, new Object[]{null},
                eventParameters, staticVariables, persistentVarNames, 0);
    }

    private ScriptExecutionContext(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable Entity subject,
            @Nullable ItemStack weapon,
            @Nullable Level level,
            @Nullable HnsActionContext hostContext,
            @Nullable String scope,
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
            int callDepth
    ) {
        this.player = player;
        this.target = target;
        this.subject = subject;
        this.weapon = weapon;
        this.level = level != null ? level : (player != null ? player.level() : (target != null ? target.level() : null));
        this.hostContext = hostContext;
        this.scope = scope;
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

    /**
     * Checks whether another nested library invocation can proceed without exceeding {@link #MAX_CALL_DEPTH}.
     */
    public boolean canDescendCallStack() {
        return this.callDepth < MAX_CALL_DEPTH;
    }

    /**
     * Creates an isolated child execution frame for a {@code library} function invocation.
     * Local variables belong solely to the frame while preserving the caller's target subject,
     * active combat context, and read-only event parameters.
     *
     * @param frameLocals       Mutable frame-local map receiving {@code param var} bindings and local declarations.
     * @param libraryStaticVars Static variables declared by the invoked library.
     * @return Isolated frame execution context.
     */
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
                this.callDepth + 1
        );
    }

    /**
     * Signals an early exit ({@code return}) with no value from the current frame.
     */
    public void requestReturn() {
        requestReturn(null);
    }

    /**
     * Signals a {@code return} with an optional result value from the current library function or event frame.
     *
     * @param value Evaluated return value, or {@code null}.
     */
    public void requestReturn(@Nullable Object value) {
        this.returnValue[0] = value;
        this.returnFlag[0] = true;
    }

    /**
     * Checks whether an early {@code return} has been triggered inside the current execution frame.
     */
    public boolean isReturned() {
        return this.returnFlag[0];
    }

    /**
     * Returns the value supplied by {@link #requestReturn(Object)} in this frame, or {@code null}.
     */
    @Nullable
    public Object getReturnValue() {
        return this.returnValue[0];
    }

    /**
     * Creates a scoped execution view that shares local/static state while rebinding the active target subject.
     *
     * @param newSubject Entity to target inside an {@code at <param> { ... }} block.
     * @return Scoped execution context sharing the same variable maps.
     */
    public ScriptExecutionContext withSubject(@Nullable Entity newSubject) {
        HnsActionContext scopedCombat = this.hostContext != null
                ? this.hostContext.withSubject(newSubject)
                : new SimpleHnsContext(this.player, this.target, newSubject, this.weapon, this.eventParameters);
        return new ScriptExecutionContext(
                this.player,
                this.target,
                newSubject,
                this.weapon,
                this.level,
                scopedCombat,
                this.scope,
                this.localVariables,
                this.frameLocalVarNames,
                this.persistentCache,
                this.dirtyPersistentVars,
                this.dirtyEntityVars,
                this.returnFlag,
                this.returnValue,
                this.eventParameters,
                this.staticVariables,
                this.persistentVarNames,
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

    /**
     * Resolves an entity reference from event parameters or built-in context roles.
     *
     * @param paramName Parameter identifier (e.g. {@code defender}, {@code attacker}, {@code breaker}, {@code player}, {@code target}, {@code self}).
     * @return Resolved {@link Entity}, or {@code null} if absent or not an entity.
     */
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
        return null;
    }

    /**
     * Resolves a read-only event parameter emitted by the active combat event ({@code event.<param>}).
     *
     * @param name The parameter name without the {@code event.} prefix.
     * @return The parameter value, or null if absent.
     */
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
        return null;
    }

    /**
     * Binds a block-scoped local variable exclusively to the current execution frame
     * without writing to persistent {@code ItemStack} or entity {@code PlayerScriptData} caches.
     *
     * @param name  The variable identifier.
     * @param value The initial value.
     */
    public void declareFrameVariable(@Nullable String name, @Nullable Object value) {
        if (name == null) {
            return;
        }
        this.frameLocalVarNames.add(name);
        this.localVariables.put(name, value);
    }

    /**
     * Resolves a script variable by name.
     * Frame-local declarations are isolated strictly to {@code localVariables}; object-scoped
     * variables resolve via local frame -> transient LivingEntity cache -> ItemStack custom data -> static constants.
     *
     * @param name The variable identifier.
     * @return The variable value, or null if unset.
     */
    @Nullable
    public Object getVariable(String name) {
        if (name == null) {
            return null;
        }

        if (this.frameLocalVarNames.contains(name)) {
            return this.localVariables.get(name);
        }

        // 1. Local execution scope
        if (this.localVariables.containsKey(name)) {
            return this.localVariables.get(name);
        }

        // 2. Transient entity cache (LivingEntity)
        if (this.player != null) {
            PlayerScriptData data = this.player.getData(HnsDataAttachments.PLAYER_SCRIPT_DATA);
            if (data.hasVariable(this.scope, name)) {
                return data.getVariable(this.scope, name);
            }
        }

        // 3. Cached persistent ItemStack custom data (if weapon is active)
        if (this.weapon != null && !this.weapon.isEmpty()) {
            if (this.persistentCache.containsKey(name)) {
                Object cached = this.persistentCache.get(name);
                if (cached != MISSING_CACHE_ENTRY) {
                    return cached;
                }
            } else {
                Object weaponVal = ItemStackScriptHelper.getPersistentVariable(this.weapon, this.scope, name);
                this.persistentCache.put(name, weaponVal != null ? weaponVal : MISSING_CACHE_ENTRY);
                if (weaponVal != null) {
                    return weaponVal;
                }
            }
        }

        // 4. Static script constants
        if (this.staticVariables.containsKey(name)) {
            return this.staticVariables.get(name);
        }

        return null;
    }

    /**
     * Sets a variable value according to its scoping rule.
     * Frame-local declarations remain isolated in memory for the current execution;
     * persistent object variables update an in-memory cache flushed to ItemStack NBT on completion.
     *
     * @param name  The variable identifier.
     * @param value The value to store.
     */
    public void setVariable(String name, Object value) {
        if (name == null) {
            return;
        }

        this.localVariables.put(name, value);
        if (this.frameLocalVarNames.contains(name)) {
            return;
        }

        boolean isPersistent = this.persistentVarNames.contains(name);

        if (isPersistent && this.weapon != null && !this.weapon.isEmpty()) {
            this.persistentCache.put(name, value != null ? value : MISSING_CACHE_ENTRY);
            this.dirtyPersistentVars.add(name);
        } else if (this.player != null) {
            PlayerScriptData data = this.player.getData(HnsDataAttachments.PLAYER_SCRIPT_DATA);
            String scopedKey = PlayerScriptData.scopedKey(this.scope, name);
            Object previous = isPersistent
                    ? data.getPersistentVariables().get(scopedKey)
                    : data.getTransientVariables().get(scopedKey);
            if (isPersistent) {
                data.setPersistentVariable(this.scope, name, value);
            } else {
                data.setTransientVariable(this.scope, name, value);
            }
            if (!Objects.equals(previous, value)) {
                this.dirtyEntityVars.put(scopedKey, new S2C_PacketSyncScriptVars.VarEntry(scopedKey, isPersistent, value));
            }
        }
    }

    /**
     * Drains and returns all pending entity variable changes recorded in this context, clearing the dirty buffer.
     */
    public List<S2C_PacketSyncScriptVars.VarEntry> drainDirtyEntityVars() {
        if (this.dirtyEntityVars.isEmpty()) {
            return List.of();
        }
        List<S2C_PacketSyncScriptVars.VarEntry> drained = List.copyOf(this.dirtyEntityVars.values());
        this.dirtyEntityVars.clear();
        return drained;
    }

    /**
     * Flushes any modified {@code persistent var} values cached for the active weapon {@link ItemStack}
     * and synchronizes any changed {@link PlayerScriptData} variables to the owning remote client.
     */
    public void flushPersistentVariables() {
        if (!this.dirtyPersistentVars.isEmpty() && this.weapon != null && !this.weapon.isEmpty()) {
            for (String name : this.dirtyPersistentVars) {
                Object cached = this.persistentCache.get(name);
                Object valToWrite = (cached == MISSING_CACHE_ENTRY) ? null : cached;
                ItemStackScriptHelper.setPersistentVariable(this.weapon, this.scope, name, valToWrite);
            }
        }
        this.dirtyPersistentVars.clear();

        List<S2C_PacketSyncScriptVars.VarEntry> entityDeltas = drainDirtyEntityVars();
        if (!entityDeltas.isEmpty() && this.player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            PacketDistributor.sendToPlayer(serverPlayer, S2C_PacketSyncScriptVars.delta(entityDeltas));
        }
    }

    /**
     * Safely converts any Object into a double precision number.
     *
     * @param obj The object to convert.
     * @return Converted double value, or 0.0 if not numeric.
     */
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

    /**
     * Safely converts any Object into a boolean value.
     *
     * @param obj The object to convert.
     * @return Converted boolean value.
     */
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
