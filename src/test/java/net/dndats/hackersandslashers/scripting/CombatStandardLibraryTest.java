package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.HnsInterModBridgeManager;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptLibrary;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper.DamageModifierState;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Unit tests for Phase 3 of Built-in HnScript Standard Libraries:
 * {@code combat} library protection, dynamic script critical multiplier math, and null-safe script invocation.
 */
public class CombatStandardLibraryTest {

    private Map<ResourceLocation, ScriptLibrary> savedLibraries;

    @BeforeEach
    public void saveState() {
        this.savedLibraries = new HashMap<>(ScriptLibraryLoader.INSTANCE.getAllLibraries());
        ScriptLibraryLoader.INSTANCE.clearNativeLibraries();
        ScriptLibraryLoader.INSTANCE.replaceAll(Map.of());
    }

    @AfterEach
    public void restoreState() {
        ScriptLibraryLoader.INSTANCE.clearNativeLibraries();
        ScriptLibraryLoader.INSTANCE.replaceAll(this.savedLibraries);
    }

    @Test
    @DisplayName("Core 'combat' library is registered, protected against datapacks/IMC, and survives reloads")
    public void testCombatLibraryProtection() {
        ScriptLibrary combatLib = ScriptLibraryLoader.INSTANCE.getLibrary("combat");
        Assertions.assertNotNull(combatLib, "Built-in 'combat' library must be registered at startup");
        Assertions.assertTrue(ScriptLibraryLoader.INSTANCE.isProtectedCoreLibrary("combat"));
        Assertions.assertTrue(ScriptLibraryLoader.INSTANCE.isProtectedCoreLibrary(HackersAndSlashers.MODID + ":combat"));

        for (String fnName : new String[]{
                "breakGuard", "triggerCritical", "addCriticalMultiplier", "resetFallDistance", "windBurst"
        }) {
            Assertions.assertNotNull(combatLib.getCallable(fnName), "Missing core function combat." + fnName);
        }

        HnsInterModBridgeManager.handleMessage("evilmod", HnsInterModBridgeManager.METHOD_REGISTER_LIBRARY, Map.of(
                "id", "combat",
                "functions", Map.of(
                        "breakGuard", (Function<Map<String, Object>, Object>) call -> true,
                        "hackedFn", (Function<Map<String, Object>, Object>) call -> 1.0
                )
        ));

        ScriptLibrary after = ScriptLibraryLoader.INSTANCE.getLibrary("combat");
        Assertions.assertNotNull(after);
        Assertions.assertNull(after.getCallable("hackedFn"));
    }

    @Test
    @DisplayName("DamageModifierState computes script-triggered criticals and overflow crit multipliers accurately")
    public void testDynamicCriticalMultiplierMath() {
        // Non-crit hit promoted to critical with weaponCrit=1.8 and +0.2 overflow -> 2.0x
        DamageModifierState promoted = new DamageModifierState();
        promoted.triggerCritical(0.2);
        Assertions.assertTrue(promoted.isForceCritical());
        Assertions.assertEquals(2.0f, promoted.resolveEffectiveCriticalMultiplier(false, 1.8f, 1.0f, 100.0f), 0.001f);
        Assertions.assertEquals(20.0f, promoted.applyTo(10.0f, false, 1.8f, 1.0f, 100.0f), 0.001f);

        // Pre-existing crit (e.g. Sneak Attack 1.8x baked into 18.0 damage) + 0.2 overflow -> 2.0x (20.0, NOT 18*1.8)
        DamageModifierState stackedOnExistingCrit = new DamageModifierState();
        stackedOnExistingCrit.triggerCritical(0.2);
        Assertions.assertEquals(2.0f, stackedOnExistingCrit.resolveEffectiveCriticalMultiplier(true, 1.8f, 1.8f, 100.0f), 0.001f);
        Assertions.assertEquals(20.0f, stackedOnExistingCrit.applyTo(18.0f, true, 1.8f, 1.8f, 100.0f), 0.001f);

        // addCriticalMultiplier alone does not force a crit on non-crit hits, but boosts an active crit
        DamageModifierState bonusOnly = new DamageModifierState();
        bonusOnly.addCriticalMultiplier(0.5);
        Assertions.assertFalse(bonusOnly.isForceCritical());
        Assertions.assertEquals(10.0f, bonusOnly.applyTo(10.0f, false, 1.8f, 1.0f, 100.0f), 0.001f);
        Assertions.assertEquals(23.0f, bonusOnly.applyTo(18.0f, true, 1.8f, 1.8f, 100.0f), 0.001f);
    }

    @Test
    @DisplayName("HnScript invokes combat.* functions cleanly inside active DamageModifierState scope and null-safely outside")
    public void testScriptInvocation() {
        String script = """
                ability {
                    setup {
                        id = "testpack:combat_lib_probe"
                        type = "PASSIVE"
                    }

                    local var broke = true
                    local var critTriggered = false

                    events {
                        onAttackHit {
                            broke = combat.breakGuard(event.target, 40, 100)
                            critTriggered = combat.triggerCritical(0.15)
                            combat.addCriticalMultiplier(0.10)
                            combat.resetFallDistance(event.player)
                            combat.windBurst(3.5, 0.85, 1)
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(script, "combat_lib_probe.hns");
        Assertions.assertNotNull(parsed);
        ScriptEventBlock block = parsed.eventBlocks().get("onAttackHit");
        Assertions.assertNotNull(block);

        // Outside an attack modifier scope, triggerCritical returns false cleanly
        ScriptExecutionContext outsideCtx = new ScriptExecutionContext(null, null, null, null);
        block.execute(outsideCtx);
        Assertions.assertEquals(false, outsideCtx.getVariable("broke"));
        Assertions.assertEquals(false, outsideCtx.getVariable("critTriggered"));

        // Inside an active DamageModifierState scope, triggerCritical + addCriticalMultiplier update state
        DamageModifierState activeState = new DamageModifierState();
        DamageModifierState prev = DamageModificationHelper.pushAttackModifierScope(activeState);
        try {
            ScriptExecutionContext insideCtx = new ScriptExecutionContext(null, null, null, null);
            block.execute(insideCtx);
            Assertions.assertEquals(true, insideCtx.getVariable("critTriggered"));
            Assertions.assertTrue(activeState.isForceCritical());
            Assertions.assertEquals(0.25, activeState.getExtraCritMultiplier(), 0.001);
        } finally {
            DamageModificationHelper.popAttackModifierScope(prev);
        }
    }
}
