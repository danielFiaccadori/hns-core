package net.dndats.hackersandslashers.impl.combat.events;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.manager.CombatCadenceManager;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.events.EventDomain;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.utils.helper.CombatEventParser;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Executes continuous tick-based AST event blocks (such as {@code onCharging} / {@code onAttackHolding}),
 * tracking per-action {@code intervalTicks} cooldown timers across ticks.
 */
public final class IntervalEventRunner {

    private IntervalEventRunner() {
    }

    /**
     * Evaluates and runs all matching {@link ScriptEventBlock} entries on a {@link ResolvedEventSource}
     * for the target domain/phase using interval cooldown timers.
     */
    public static void executeIntervalBlocks(
            Player player,
            @Nullable ItemStack activeWeapon,
            CombatContext combatContext,
            String sourceKey,
            @Nullable String publicScope,
            @Nullable Map<String, ScriptEventBlock> blocksMap,
            @Nullable Map<String, Object> staticVars,
            @Nullable Map<String, Object> initialLocalVars,
            @Nullable Map<String, Object> persistentDefaults,
            @Nullable Set<String> publicVarNames,
            EventDomain domain,
            EventPhase phase,
            Map<String, Integer> actionTimers,
            Map<String, Object> mergedParams,
            boolean isInitial,
            @Nullable BooleanSupplier stopPredicate
    ) {
        if (blocksMap == null || blocksMap.isEmpty()) {
            return;
        }
        for (Map.Entry<String, ScriptEventBlock> entry : blocksMap.entrySet()) {
            String eventKey = entry.getKey();
            CombatEventTrigger trigger = CombatEventParser.parse(eventKey);
            if (trigger == null || !trigger.matches(domain, phase)) {
                continue;
            }
            if (!CombatCadenceManager.testAndAdvance(player, sourceKey + ":" + eventKey, trigger.everyCount(), trigger.chance())) {
                continue;
            }

            ScriptExecutionContext scriptContext = new ScriptExecutionContext(
                    player,
                    null,
                    activeWeapon,
                    player.level(),
                    combatContext,
                    sourceKey,
                    publicScope,
                    mergedParams,
                    staticVars,
                    initialLocalVars,
                    persistentDefaults,
                    publicVarNames
            );

            try {
                executeStatementList(
                        entry.getValue().getStatements(),
                        scriptContext,
                        combatContext,
                        sourceKey + ":" + eventKey,
                        actionTimers,
                        isInitial,
                        stopPredicate
                );
            } finally {
                scriptContext.flushPersistentVariables();
            }
            if (stopPredicate != null && stopPredicate.getAsBoolean()) {
                return;
            }
        }
    }

    /**
     * Executes a single discrete action obeying its {@code intervalTicks} timer.
     */
    public static void executeIntervalAction(
            CombatContext combatContext,
            String timerKey,
            String actionName,
            ActionParams actionParams,
            Map<String, Integer> actionTimers,
            boolean isInitial
    ) {
        if (isInitial) {
            ActionExecutor.executeAction(combatContext, actionName, actionParams);
            actionTimers.put(timerKey, ActionExecutor.resolveActionInterval(actionParams));
            return;
        }
        int timer = actionTimers.getOrDefault(timerKey, 0) - 1;
        if (timer <= 0) {
            ActionExecutor.executeAction(combatContext, actionName, actionParams);
            timer = ActionExecutor.resolveActionInterval(actionParams);
        }
        actionTimers.put(timerKey, timer);
    }

    private static void executeStatementList(
            @Nullable List<ScriptStatement> statements,
            ScriptExecutionContext scriptContext,
            CombatContext combatContext,
            String keyPrefix,
            Map<String, Integer> actionTimers,
            boolean isInitial,
            @Nullable BooleanSupplier stopPredicate
    ) {
        if (statements == null || statements.isEmpty()) {
            return;
        }
        for (int i = 0; i < statements.size(); i++) {
            if (scriptContext.isReturned() || (stopPredicate != null && stopPredicate.getAsBoolean())) {
                return;
            }
            ScriptStatement stmt = statements.get(i);
            if (stmt instanceof ScriptStatement.ActionStatement action) {
                ActionParams actionParams = action.evaluateParams(scriptContext);
                String timerKey = "ast:" + keyPrefix + ":" + i + ":" + action.actionName();
                executeIntervalAction(combatContext, timerKey, action.actionName(), actionParams, actionTimers, isInitial);
            } else if (stmt instanceof ScriptStatement.IfStatement ifStmt) {
                executeIfStatement(ifStmt, scriptContext, combatContext, keyPrefix, i, actionTimers, isInitial, stopPredicate);
            } else {
                stmt.execute(scriptContext);
            }
        }
    }

    private static void executeIfStatement(
            ScriptStatement.IfStatement ifStmt,
            ScriptExecutionContext scriptContext,
            CombatContext combatContext,
            String keyPrefix,
            int index,
            Map<String, Integer> actionTimers,
            boolean isInitial,
            @Nullable BooleanSupplier stopPredicate
    ) {
        if (ScriptExecutionContext.toBoolean(ifStmt.condition().evaluate(scriptContext))) {
            executeStatementList(ifStmt.thenBranch(), scriptContext, combatContext, keyPrefix + ":if" + index, actionTimers, isInitial, stopPredicate);
            return;
        }
        if (ifStmt.elseIfBranches() != null) {
            for (int b = 0; b < ifStmt.elseIfBranches().size(); b++) {
                var branch = ifStmt.elseIfBranches().get(b);
                if (ScriptExecutionContext.toBoolean(branch.condition().evaluate(scriptContext))) {
                    executeStatementList(branch.statements(), scriptContext, combatContext, keyPrefix + ":ei" + index + "_" + b, actionTimers, isInitial, stopPredicate);
                    return;
                }
            }
        }
        if (ifStmt.elseBranch() != null) {
            executeStatementList(ifStmt.elseBranch(), scriptContext, combatContext, keyPrefix + ":el" + index, actionTimers, isInitial, stopPredicate);
        }
    }
}
