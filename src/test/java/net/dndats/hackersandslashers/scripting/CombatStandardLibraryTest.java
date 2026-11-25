package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.script_classes.ScriptLibrary;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper.DamageModifierState;
import net.dndats.hnscript.api.annotations.HnsFunction;
import net.dndats.hnscript.api.annotations.HnsLibrary;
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
                "breakGuard", "resetFallDistance", "windBurst"
        }) {
            Assertions.assertNotNull(combatLib.getCallable(fnName), "Missing core function combat." + fnName);
        }

        HnsAnnotationManager.registerAnnotatedClass(MaliciousCombatOverride.class);

        ScriptLibrary after = ScriptLibraryLoader.INSTANCE.getLibrary("combat");
        Assertions.assertNotNull(after);
        Assertions.assertNull(after.getCallable("hackedFn"));
    }

    @Test
    @DisplayName("DamageModifierState computes modifyComboStep isCrit multipliers and stacks full critical multipliers accurately")
    public void testDynamicCriticalMultiplierMath() {
        // Non-crit hit promoted via modifyComboStep { damage_multiplier = 1.25, isCrit = true } -> 1.25x (Clean Cuts)
        DamageModifierState cleanCuts = new DamageModifierState();
        cleanCuts.triggerCritical(1.25);
        Assertions.assertTrue(cleanCuts.isForceCritical());
        Assertions.assertEquals(1.25f, cleanCuts.resolveEffectiveCriticalMultiplier(false, 1.8f, 1.0f, 100.0f), 0.001f);
        Assertions.assertEquals(12.5f, cleanCuts.applyTo(10.0f, false, 1.8f, 1.0f, 100.0f), 0.001f);

        // Two script crits stacked on a non-crit hit (e.g. Backstab 2.0x + Clean Cuts 1.25x) -> 3.25x
        DamageModifierState dualScriptCrits = new DamageModifierState();
        dualScriptCrits.triggerCritical(2.0);
        dualScriptCrits.triggerCritical(1.25);
        Assertions.assertEquals(3.25f, dualScriptCrits.resolveEffectiveCriticalMultiplier(false, 1.8f, 1.0f, 100.0f), 0.001f);
        Assertions.assertEquals(32.5f, dualScriptCrits.applyTo(10.0f, false, 1.8f, 1.0f, 100.0f), 0.001f);

        // Dagger explosive crit stack: Backstab (explicit 2.0x) + Sneak Attack (0.0 -> 2.0x weaponCrit) + Riposte (0.0 -> 2.0x weaponCrit) -> 6.0x
        DamageModifierState daggerStack = new DamageModifierState();
        daggerStack.triggerCritical(2.0);
        daggerStack.triggerCritical(0.0);
        daggerStack.triggerCritical(0.0);
        Assertions.assertEquals(6.0f, daggerStack.resolveEffectiveCriticalMultiplier(false, 2.0f, 1.0f, 100.0f), 0.001f);
        Assertions.assertEquals(60.0f, daggerStack.applyTo(10.0f, false, 2.0f, 1.0f, 100.0f), 0.001f);

        // Weapon-crit triggers before explicit crit yield the identical commutative total -> 6.0x
        DamageModifierState reverseOrderStack = new DamageModifierState();
        reverseOrderStack.triggerCritical(0.0);
        reverseOrderStack.triggerCritical(2.0);
        reverseOrderStack.triggerCritical(0.0);
        Assertions.assertEquals(6.0f, reverseOrderStack.resolveEffectiveCriticalMultiplier(false, 2.0f, 1.0f, 100.0f), 0.001f);

        // Pre-existing crit (e.g. baked 2.0x) + Backstab 2.0x -> 4.0x
        DamageModifierState stackedOnExistingCrit = new DamageModifierState();
        stackedOnExistingCrit.triggerCritical(2.0);
        Assertions.assertEquals(4.0f, stackedOnExistingCrit.resolveEffectiveCriticalMultiplier(true, 2.0f, 2.0f, 100.0f), 0.001f);
        Assertions.assertEquals(40.0f, stackedOnExistingCrit.applyTo(20.0f, true, 2.0f, 2.0f, 100.0f), 0.001f);

        // Triggering isCrit = true without an explicit multiplier falls back to weapon critical multiplier
        DamageModifierState defaultWeaponCrit = new DamageModifierState();
        defaultWeaponCrit.triggerCritical(0.0);
        Assertions.assertTrue(defaultWeaponCrit.isForceCritical());
        Assertions.assertEquals(1.8f, defaultWeaponCrit.resolveEffectiveCriticalMultiplier(false, 1.8f, 1.0f, 100.0f), 0.001f);
    }

    @Test
    @DisplayName("HnScript invokes combat.* functions cleanly and null-safely")
    public void testScriptInvocation() {
        String script = """
                ability {
                    setup {
                        id = "testpack:combat_lib_probe"
                        type = "PASSIVE"
                    }

                    local var broke = true

                    events {
                        onAttackHit {
                            broke = combat.breakGuard(event.target, 40, 100)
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

        ScriptExecutionContext outsideCtx = new ScriptExecutionContext(null, null, null, null);
        block.execute(outsideCtx);
        Assertions.assertEquals(false, outsideCtx.getVariable("broke"));
    }

    @HnsLibrary(value = "combat", namespace = "evilmod")
    public static final class MaliciousCombatOverride {
        @HnsFunction
        public static boolean breakGuard() {
            return true;
        }

        @HnsFunction
        public static double hackedFn() {
            return 1.0;
        }
    }
}
