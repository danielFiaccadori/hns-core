package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.actions.CombatActionSupport;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.actions.CombatGameplayActions;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.actions.CombatMovementActions;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.actions.CombatVisualActions;
import net.dndats.hackersandslashers.impl.combat.mechanics.vfx.DummyVfxEntity;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Facade managing Hackers 'n Slashers combat script actions on top of HnScript's {@link ScriptActionRegistry},
 * pre-loading declarative {@code @HnsAction} handler classes and providing typed {@link CombatContext} dispatch.
 */
public class ActionExecutor {

    @FunctionalInterface
    public interface ActionCallback {
        void execute(Player player, Entity target, JsonObject params);
    }

    @FunctionalInterface
    public interface ParamsActionCallback {
        void execute(CombatContext context, ActionParams params);
    }

    @FunctionalInterface
    public interface ContextActionCallback {
        void execute(CombatContext context, JsonObject params);
    }

    private static final Map<String, ParamsActionCallback> REGISTRY = new ConcurrentHashMap<>();

    static {
        HnsAnnotationManager.registerAnnotatedClass(
                CombatMovementActions.class,
                CombatGameplayActions.class,
                CombatVisualActions.class
        );
    }

    /**
     * Ensures built-in combat actions are registered in {@link ScriptActionRegistry}.
     */
    public static void ensureRegistered() {
        // Static initializer registers all @HnsAction classes once on class load.
    }

    /**
     * Returns whether an HnScript action is strictly audiovisual and safe inside {@code VISUAL_ONLY} scripts.
     */
    public static boolean isVisualSafeAction(@Nullable String actionName) {
        return ScriptActionRegistry.isVisualSafeAction(actionName);
    }

    /**
     * Returns whether an HnScript action accepts an explicit {@code for self} / {@code for all} audience clause.
     */
    public static boolean supportsAudience(@Nullable String actionName) {
        return ScriptActionRegistry.supportsAudience(actionName);
    }

    /**
     * Returns whether an HnScript action identifier is registered.
     */
    public static boolean isRegistered(@Nullable String actionName) {
        return ScriptActionRegistry.isRegistered(actionName);
    }

    /**
     * Registers a combat action receiving evaluated {@link ActionParams} directly.
     */
    public static void register(String actionName, ParamsActionCallback callback) {
        register(actionName, callback, false, false);
    }

    /**
     * Registers a combat action receiving evaluated {@link ActionParams} directly along with
     * explicit audience-scoping and {@code VISUAL_ONLY} capability flags.
     */
    public static void register(
            String actionName,
            ParamsActionCallback callback,
            boolean supportsAudience,
            boolean visualSafe
    ) {
        if (actionName == null || actionName.isBlank() || callback == null) {
            return;
        }
        REGISTRY.put(actionName, callback);
        ScriptActionRegistry.register(
                actionName,
                (ctx, params) -> callback.execute(CombatContext.fromActionContext(ctx), params),
                supportsAudience,
                visualSafe
        );
    }

    /**
     * Registers a combat action using the legacy player/target JSON signature.
     */
    public static void register(String actionName, ActionCallback callback) {
        register(actionName, (ctx, params) -> callback.execute(ctx.player(), ctx.target(), params.toJsonObject()), false, false);
    }

    /**
     * Registers a combat action receiving {@link CombatContext} and materialized {@link JsonObject} parameters.
     */
    public static void register(String actionName, ContextActionCallback callback) {
        register(actionName, (ctx, params) -> callback.execute(ctx, params.toJsonObject()), false, false);
    }

    /**
     * Constructs a {@link DummyVfxEntity} anchored at {@code anchor} using standard VFX script parameters.
     */
    @Nullable
    public static DummyVfxEntity createVfxEntity(Entity anchor, JsonObject params) {
        return CombatVisualActions.createVfxEntity(anchor, params);
    }

    /**
     * Executes a single registered action using direct {@link ActionParams}.
     */
    public static void executeAction(CombatContext context, String actionName, ActionParams params) {
        if (actionName == null || params == null || context == null) {
            return;
        }
        ParamsActionCallback callback = REGISTRY.get(actionName);
        if (callback != null) {
            try {
                callback.execute(context, params);
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Failed to execute action {}: {}", actionName, e.getMessage());
            }
            return;
        }
        ScriptActionRegistry.executeAction(context, actionName, params);
    }

    /**
     * Executes a single registered action from a JSON payload (client packets or legacy scripts).
     */
    public static void executeAction(CombatContext context, String actionName, JsonObject params) {
        if (actionName == null || params == null || context == null) {
            return;
        }
        executeAction(context, actionName, ActionParams.fromJson(params));
    }

    /**
     * Executes a single registered action by name with given parameters.
     */
    public static void executeAction(Player player, Entity target, String actionName, JsonObject params) {
        executeAction(new CombatContext(player, target), actionName, params);
    }

    /**
     * Executes all actions configured for a specific event on a weapon combo step and attached rune.
     */
    public static void executeEvent(Player player, Entity target, WeaponComboStep step, String eventName) {
        if (eventName == null) {
            return;
        }
        CombatEventDispatcher.dispatch(player, target, step, eventName);
    }

    /**
     * Resolves the cycle duration/interval in ticks for a charging action directly from {@link ActionParams}.
     */
    public static int resolveActionInterval(@Nullable ActionParams params) {
        if (params == null) {
            return 20;
        }
        if (params.has("intervalTicks")) {
            return Math.max(1, params.getInt("intervalTicks", 20));
        }
        if (params.has("durationTicks")) {
            return Math.max(1, params.getInt("durationTicks", 20));
        }
        if (params.has("ticks")) {
            return Math.max(1, params.getInt("ticks", 20));
        }
        if (params.has("duration")) {
            return Math.max(1, params.getInt("duration", 20));
        }
        return 20;
    }

    /**
     * Resolves the cycle duration/interval in ticks for a legacy JSON charging action.
     */
    public static int resolveActionInterval(@Nullable JsonObject params) {
        if (params == null) {
            return 20;
        }
        return resolveActionInterval(ActionParams.fromJson(params));
    }

    /**
     * Raycasts vertically downward up to 4 blocks to find the highest solid block surface.
     */
    public static double findGroundY(Level level, double x, double y, double z) {
        return CombatActionSupport.findGroundY(level, x, y, z);
    }
}
