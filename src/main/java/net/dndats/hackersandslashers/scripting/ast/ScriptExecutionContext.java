package net.dndats.hackersandslashers.scripting.ast;

import net.dndats.hackersandslashers.common.data.PlayerScriptData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.utils.helper.ItemStackScriptHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Execution context carrying state, targets, weapon references, and variable scopes
 * during procedural script execution.
 * Integrates hybrid storage: transient in-memory on LivingEntity, persistent in ItemStack custom data.
 */
public class ScriptExecutionContext {

    private final Player player;
    private final Entity target;
    private final ItemStack weapon;
    private final Level level;
    private final CombatContext combatContext;
    private final String scope;

    private final Map<String, Object> localVariables = new HashMap<>();
    private final Map<String, Object> staticVariables = new HashMap<>();
    private final Set<String> persistentVarNames;

    public ScriptExecutionContext(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable Level level,
            @Nullable CombatContext combatContext,
            @Nullable Map<String, Object> staticVariables,
            @Nullable Set<String> persistentVarNames
    ) {
        this.player = player;
        this.target = target;
        this.weapon = weapon;
        this.level = level != null ? level : (player != null ? player.level() : (target != null ? target.level() : null));
        this.combatContext = combatContext;
        this.scope = null;
        if (staticVariables != null) {
            this.staticVariables.putAll(staticVariables);
        }
        this.persistentVarNames = persistentVarNames != null ? persistentVarNames : Collections.emptySet();
    }

    public ScriptExecutionContext(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable Level level,
            @Nullable CombatContext combatContext,
            @Nullable String scope,
            @Nullable Map<String, Object> staticVariables,
            @Nullable Set<String> persistentVarNames
    ) {
        this.player = player;
        this.target = target;
        this.weapon = weapon;
        this.level = level != null ? level : (player != null ? player.level() : (target != null ? target.level() : null));
        this.combatContext = combatContext;
        this.scope = scope;
        if (staticVariables != null) {
            this.staticVariables.putAll(staticVariables);
        }
        this.persistentVarNames = persistentVarNames != null ? persistentVarNames : Collections.emptySet();
    }

    public ScriptExecutionContext(@Nullable Player player, @Nullable Entity target, @Nullable ItemStack weapon, @Nullable Level level) {
        this(player, target, weapon, level, null, Collections.emptyMap(), Collections.emptySet());
    }

    public ScriptExecutionContext(CombatContext combatContext) {
        this(
                combatContext != null ? combatContext.player() : null,
                combatContext != null ? combatContext.target() : null,
                combatContext != null ? combatContext.weapon() : null,
                combatContext != null ? combatContext.level() : null,
                combatContext,
                Collections.emptyMap(),
                Collections.emptySet()
        );
    }

    public Player player() {
        return this.player;
    }

    public Entity target() {
        return this.target;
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

    public CombatContext toCombatContext() {
        if (this.combatContext != null) {
            return this.combatContext;
        }
        return new CombatContext(this.player, this.target, this.weapon, null);
    }

    /**
     * Resolves a variable by name.
     * Order: local runtime scope -> transient LivingEntity cache -> ItemStack custom data -> static script constants.
     *
     * @param name The variable identifier.
     * @return The variable value, or null if unset.
     */
    @Nullable
    public Object getVariable(String name) {
        if (name == null) {
            return null;
        }

        // 1. Local execution scope
        if (this.localVariables.containsKey(name)) {
            return this.localVariables.get(name);
        }

        // 2. Transient entity cache (LivingEntity)
        if (this.player != null) {
            PlayerScriptData data = this.player.getData(ModDataAttachments.PLAYER_SCRIPT_DATA);
            if (data.hasVariable(this.scope, name)) {
                return data.getVariable(this.scope, name);
            }
        }

        // 3. Persistent ItemStack custom data (if weapon is active)
        if (this.weapon != null && !this.weapon.isEmpty()) {
            Object weaponVal = ItemStackScriptHelper.getPersistentVariable(this.weapon, name);
            if (weaponVal != null) {
                return weaponVal;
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
     * Persistent variables for items are saved to the active ItemStack.
     * Transient local variables are cached in memory on the LivingEntity.
     *
     * @param name  The variable identifier.
     * @param value The value to store.
     */
    public void setVariable(String name, Object value) {
        if (name == null) {
            return;
        }

        this.localVariables.put(name, value);

        boolean isPersistent = this.persistentVarNames.contains(name);

        if (isPersistent && this.weapon != null && !this.weapon.isEmpty()) {
            ItemStackScriptHelper.setPersistentVariable(this.weapon, name, value);
        } else if (this.player != null) {
            PlayerScriptData data = this.player.getData(ModDataAttachments.PLAYER_SCRIPT_DATA);
            if (isPersistent) {
                data.setPersistentVariable(this.scope, name, value);
            } else {
                data.setTransientVariable(this.scope, name, value);
            }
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
