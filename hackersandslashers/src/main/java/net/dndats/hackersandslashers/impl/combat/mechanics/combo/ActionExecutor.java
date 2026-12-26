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
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry;
import net.dndats.hnscript.utils.helper.CombatEventParser;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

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

    public static void ensureRegistered() {
        // Static initializer registers all @HnsAction classes once on class load.
    }

    public static boolean isVisualSafeAction(@Nullable String actionName) {
        return ScriptActionRegistry.isVisualSafeAction(actionName);
    }

    public static boolean supportsAudience(@Nullable String actionName) {
        return ScriptActionRegistry.supportsAudience(actionName);
    }

    public static boolean isRegistered(@Nullable String actionName) {
        return ScriptActionRegistry.isRegistered(actionName);
    }

    public static void register(String actionName, ParamsActionCallback callback) {
        register(actionName, callback, false, false);
    }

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

    public static void register(String actionName, ActionCallback callback) {
        register(actionName, (ctx, params) -> callback.execute(ctx.player(), ctx.target(), params.toJsonObject()), false, false);
    }

    public static void register(String actionName, ContextActionCallback callback) {
        register(actionName, (ctx, params) -> callback.execute(ctx, params.toJsonObject()), false, false);
    }

    @Nullable
    public static DummyVfxEntity createVfxEntity(Entity anchor, JsonObject params) {
        return CombatVisualActions.createVfxEntity(anchor, params);
    }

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

    public static void executeAction(CombatContext context, String actionName, JsonObject params) {
        if (actionName == null || params == null || context == null) {
            return;
        }
        executeAction(context, actionName, ActionParams.fromJson(params));
    }

    public static void executeAction(Player player, Entity target, String actionName, JsonObject params) {
        executeAction(new CombatContext(player, target), actionName, params);
    }

    public static void executeEvent(Player player, Entity target, WeaponComboStep step, String eventName) {
        if (eventName == null) {
            return;
        }
        CombatEventTrigger parsed = CombatEventParser.parse(eventName);
        if (parsed == null) {
            return;
        }
        CombatEventDispatcher.dispatch(player, target, step, parsed.domain(), parsed.phase());
    }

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

    public static int resolveActionInterval(@Nullable JsonObject params) {
        if (params == null) {
            return 20;
        }
        return resolveActionInterval(ActionParams.fromJson(params));
    }

    public static double findGroundY(Level level, double x, double y, double z) {
        return CombatActionSupport.findGroundY(level, x, y, z);
    }
}
