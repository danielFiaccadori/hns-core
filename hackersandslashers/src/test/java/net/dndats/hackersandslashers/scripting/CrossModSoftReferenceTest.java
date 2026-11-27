package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hnscript.scripting.script_classes.ScriptLibrary;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tests for Phase 2 HnScript Universality features:
 * {@code optional} calls/expressions, {@code ??} null-coalescing, {@code |} ability fallback chains,
 * and runtime introspection built-ins ({@code modLoaded}, {@code hasLibrary}, {@code hasFunction}, {@code hasAbility}, {@code hasResource}).
 */
public class CrossModSoftReferenceTest {

    private Map<ResourceLocation, ScriptLibrary> savedLibraries;
    private Map<ResourceLocation, Ability> savedAbilities;

    @BeforeEach
    public void saveState() {
        this.savedLibraries = new HashMap<>(ScriptLibraryLoader.INSTANCE.getAllLibraries());
        this.savedAbilities = new HashMap<>(AbilityLoader.INSTANCE.getAllAbilities());
        ScriptLibraryLoader.INSTANCE.replaceAll(Map.of());
    }

    @AfterEach
    public void restoreState() {
        ScriptLibraryLoader.INSTANCE.replaceAll(this.savedLibraries);
        AbilityLoader.INSTANCE.abilities.clear();
        AbilityLoader.INSTANCE.abilities.putAll(this.savedAbilities);
    }

    @Test
    @DisplayName("optional calls and actions compile cleanly and fall back via ?? when absent")
    public void testOptionalCallsAndNullCoalescing() {
        List<String> actionCalls = new ArrayList<>();

        String scriptHns = """
                combat_item {
                    local var fallbackNum = 0.0
                    local var expressionChain = 0.0
                    local var localVarNamedOptionalStillWorks = false
                    local var hasMod = false
                    local var hasLibBefore = false
                    local var hasFnBefore = false
                    local var hasResEnergy = false
                    local var hasParryAbility = false

                    events {
                        onAttackHit {
                            local var optional = true
                            localVarNamedOptionalStillWorks = optional

                            optional mod_x.missingProcedure { power = 2.0 }
                            optional "mod_x:unregistered_action" { power = 3.0 }

                            fallbackNum = optional mod_x.missingValue(5) ?? 42.0
                            expressionChain = optional mod_x.missingValue { x = 1 } ?? 2.0 * 3.0

                            hasMod = modLoaded("nonexistent_mod_xyz")
                            hasLibBefore = hasLibrary("mod_x")
                            hasFnBefore = hasFunction("mod_x.missingValue")
                            hasResEnergy = hasResource("energy")
                            hasParryAbility = hasAbility("hackersandslashers:parry")
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(scriptHns, "soft_ref_test.hns");
        Assertions.assertNotNull(parsed);
        ScriptEventBlock block = parsed.eventBlocks().get("onAttackHit");
        Assertions.assertNotNull(block);

        // Execute when mod_x does NOT exist
        ScriptExecutionContext ctxBefore = new ScriptExecutionContext(null, null, null, null);
        Assertions.assertDoesNotThrow(() -> block.execute(ctxBefore));
        Assertions.assertEquals(true, ctxBefore.getVariable("localVarNamedOptionalStillWorks"));
        Assertions.assertEquals(42.0, ((Number) ctxBefore.getVariable("fallbackNum")).doubleValue(), 0.001);
        Assertions.assertEquals(6.0, ((Number) ctxBefore.getVariable("expressionChain")).doubleValue(), 0.001);
        Assertions.assertEquals(false, ctxBefore.getVariable("hasMod"));
        Assertions.assertEquals(false, ctxBefore.getVariable("hasLibBefore"));
        Assertions.assertEquals(false, ctxBefore.getVariable("hasFnBefore"));
        Assertions.assertEquals(true, ctxBefore.getVariable("hasResEnergy"));
        Assertions.assertEquals(true, ctxBefore.getVariable("hasParryAbility"));

        // Now register mod_x dynamically and verify the exact same compiled block uses live implementations
        ScriptLibrary modXLib = new ScriptLibrary(ResourceLocation.fromNamespaceAndPath("mod_x", "mod_x"), "mod_x");
        modXLib.registerNativeFunction("missingProcedure", call -> {
            actionCalls.add("proc:" + call.get("power"));
            return null;
        });
        modXLib.registerNativeFunction("missingValue", List.of("v"), call -> {
            Object v = call.containsKey("x") ? call.get("x") : call.get("v");
            return ((Number) v).doubleValue() * 10.0;
        });
        ScriptLibraryLoader.INSTANCE.registerLibrary(modXLib);

        ActionExecutor.register("mod_x:unregistered_action", (CombatContext ctx, ActionParams params) ->
                actionCalls.add("action:" + params.getDouble("power", 0.0)));

        ScriptExecutionContext ctxAfter = new ScriptExecutionContext(null, null, null, null);
        block.execute(ctxAfter);

        Assertions.assertEquals(List.of("proc:2.0", "action:3.0"), actionCalls);
        Assertions.assertEquals(50.0, ((Number) ctxAfter.getVariable("fallbackNum")).doubleValue(), 0.001);
        Assertions.assertEquals(10.0, ((Number) ctxAfter.getVariable("expressionChain")).doubleValue(), 0.001);
        Assertions.assertEquals(true, ctxAfter.getVariable("hasLibBefore"));
        Assertions.assertEquals(true, ctxAfter.getVariable("hasFnBefore"));

        // Strictly reject optional on non-library expression tokens
        String invalidOptionalExpr = """
                combat_item {
                    events {
                        onAttackHit {
                            local var bad = optional clamp(1, 0, 2)
                        }
                    }
                }
                """;
        Assertions.assertNull(HnsExtensionInterpreter.interpretScript(invalidOptionalExpr, "invalid_opt_expr.hns"));
    }

    @Test
    @DisplayName("AbilitiesComponent parses '|' fallback chains, syncs them across JSON, and picks first loaded ability")
    public void testAbilityFallbackChains() throws Exception {
        String combatItemHns = """
                combat_item {
                    setup {
                        fightstyle = sword
                        applyTo { byKeywords = ["test_blade"] }
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }

                    abilities = [
                        "mod_x:super_parry" | parry {
                            parry_animation = "mod_x:custom_clash"
                        },
                        mod_x:void_edge | ignition_strike,
                        "mod_y:completely_missing_only"
                    ]
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(combatItemHns, "fallback_blade.hns");
        Assertions.assertNotNull(parsed);

        AbilitiesComponent original = HnsComponentSchema.of(AbilitiesComponent.class)
                .instantiateFromElement(parsed.rootObject().get("abilities"), null, null);
        Assertions.assertNotNull(original);
        Assertions.assertEquals(3, original.getEntries().size());

        // Round-trip via JSON array (simulating multiplayer sync serialization)
        AbilitiesComponent synced = HnsComponentSchema.of(AbilitiesComponent.class)
                .instantiateFromElement(original.toJsonArray(), null, null);
        Assertions.assertNotNull(synced);

        AbilitiesComponent.AbilityEntry parryOrFallback = synced.getEntries().get(0);
        Assertions.assertEquals(2, parryOrFallback.candidateIds().size());
        Assertions.assertEquals("mod_x:super_parry | hackersandslashers:parry", parryOrFallback.formatCandidateIds());
        Assertions.assertEquals("mod_x:custom_clash", parryOrFallback.parameters().get("parry_animation"));

        // mod_x is absent: resolves to hackersandslashers:parry
        Ability resolvedWithoutModX = parryOrFallback.resolveActiveAbility();
        Assertions.assertNotNull(resolvedWithoutModX);
        Assertions.assertEquals(
                ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "parry"),
                resolvedWithoutModX.getId()
        );

        // Missing single optional ability safely resolves to null
        Assertions.assertNull(synced.getEntries().get(2).resolveActiveAbility());

        // Register mod_x:super_parry -> primary wins automatically!
        Ability superParry = new Ability();
        superParry.setId(ResourceLocation.fromNamespaceAndPath("mod_x", "super_parry"));
        AbilityLoader.INSTANCE.registerAbility(superParry);

        Ability resolvedWithModX = parryOrFallback.resolveActiveAbility();
        Assertions.assertNotNull(resolvedWithModX);
        Assertions.assertEquals(ResourceLocation.fromNamespaceAndPath("mod_x", "super_parry"), resolvedWithModX.getId());
    }
}
