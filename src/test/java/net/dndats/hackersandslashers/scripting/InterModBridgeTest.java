package net.dndats.hackersandslashers.scripting;

import net.dndats.api.scripting.HnsScriptingRegisterEvent;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.HnsInterModBridgeManager;
import net.dndats.hackersandslashers.scripting.ast.ActionParams;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptLibrary;
import net.dndats.hackersandslashers.scripting.sync.ScriptSyncHelper;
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
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Tests for Phase 3 HnScript Universality:
 * Zero-dependency {@code InterModComms} library/action registration, {@code bind_bridge} handshake,
 * {@link HnsScriptingRegisterEvent}, and native library preservation across datapack reloads/syncs.
 */
public class InterModBridgeTest {

    private Map<ResourceLocation, ScriptLibrary> savedLibraries;
    private Map<ResourceLocation, Ability> savedAbilities;

    @BeforeEach
    public void saveState() {
        this.savedLibraries = new HashMap<>(ScriptLibraryLoader.INSTANCE.getAllLibraries());
        this.savedAbilities = new HashMap<>(AbilityLoader.INSTANCE.getAllAbilities());
        ScriptLibraryLoader.INSTANCE.clearNativeLibraries();
        ScriptLibraryLoader.INSTANCE.replaceAll(Map.of());
    }

    @AfterEach
    public void restoreState() {
        ScriptLibraryLoader.INSTANCE.clearNativeLibraries();
        ScriptLibraryLoader.INSTANCE.replaceAll(this.savedLibraries);
        AbilityLoader.INSTANCE.abilities.clear();
        AbilityLoader.INSTANCE.abilities.putAll(this.savedAbilities);
    }

    @Test
    @DisplayName("IMC register_library and register_action integrate cleanly and survive datapack sync/reloads")
    public void testImcRegistrationAndReloadPreservation() {
        List<String> log = new ArrayList<>();

        // 1. Register native library methods via pure JDK types (no HnS imports required in external mods)
        HnsInterModBridgeManager.handleMessage("mod_x", HnsInterModBridgeManager.METHOD_REGISTER_LIBRARY, Map.of(
                "id", "tools",
                "functions", Map.of(
                        "computeArcane", Map.of(
                                "params", List.of("base", "scale"),
                                "callback", (Function<Map<String, Object>, Object>) call -> {
                                    double base = ScriptExecutionContext.toDouble(call.get("base"));
                                    double scale = ScriptExecutionContext.toDouble(call.get("scale"));
                                    return base * scale;
                                }
                        ),
                        "recordHit", (Consumer<Map<String, Object>>) call ->
                                log.add("native_hit:" + call.get("tag"))
                )
        ));

        // 2. Register visual-safe, multi-audience action via IMC
        HnsInterModBridgeManager.handleMessage("mod_x", HnsInterModBridgeManager.METHOD_REGISTER_ACTION, Map.of(
                "id", "spark_pulse",
                "supportsAudience", true,
                "visualSafe", true,
                "callback", (Consumer<Map<String, Object>>) call ->
                        log.add("action:" + call.get("color") + ":" + call.get("audience"))
        ));

        // 3. Simulate datapack reload/sync loading a datapack 'tools.hns' library with the SAME alias
        String datapackTools = """
                library {
                    setup {
                        id = "tools"
                    }

                    func hnsOffset {
                        param var x = 0.0
                        return x + 10.0
                    }
                }
                """;
        ScriptSyncHelper.SyncBundle bundle = new ScriptSyncHelper.SyncBundle();
        bundle.categories.put(
                ScriptSyncHelper.CATEGORY_LIBRARIES,
                new ScriptSyncHelper.CategorySyncData(Map.of("hnstoolexpansion:tools", datapackTools), Map.of())
        );
        ScriptSyncHelper.applySyncedBundle(ScriptSyncHelper.decompressBundle(ScriptSyncHelper.compressBundle(bundle)));

        // Both datapack HnS functions AND IMC native Java functions coexist under 'tools'!
        ScriptLibrary mergedTools = ScriptLibraryLoader.INSTANCE.getLibrary("tools");
        Assertions.assertNotNull(mergedTools);
        Assertions.assertNotNull(mergedTools.getCallable("hnsOffset"), "Datapack function must remain present");
        Assertions.assertNotNull(mergedTools.getCallable("computeArcane"), "Native IMC function must survive reload");

        String scriptHns = """
                combat_item {
                    local var combined = 0.0
                    events {
                        onAttackHit {
                            local var fromHns = tools.hnsOffset(5.0)
                            combined = tools.computeArcane(fromHns, 2.0)
                            tools.recordHit { tag = "fire_slash" }
                            "mod_x:spark_pulse" for self { color = "gold" }
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(scriptHns, "hybrid_imc_caller.hns");
        Assertions.assertNotNull(parsed);
        ScriptEventBlock block = parsed.eventBlocks().get("onAttackHit");
        Assertions.assertNotNull(block);

        ScriptExecutionContext execCtx = new ScriptExecutionContext(null, null, null, null);
        block.execute(execCtx);

        Assertions.assertEquals(30.0, ((Number) execCtx.getVariable("combined")).doubleValue(), 0.001);
        Assertions.assertEquals(List.of("native_hit:fire_slash", "action:gold:self"), log);

        // Visual-only VFX script must accept the visualSafe bridged action too
        String vfxHns = """
                weapon_vfx {
                    setup { layers = [] }
                    events {
                        onImpact {
                            "mod_x:spark_pulse" for all { color = "cyan" }
                        }
                    }
                }
                """;
        Assertions.assertNotNull(HnsExtensionInterpreter.interpretScript(vfxHns, "imc_vfx_test.hns"));
    }

    @Test
    @DisplayName("IMC bind_bridge and HnsScriptingRegisterEvent enable bidirectional zero-dependency calls")
    @SuppressWarnings("unchecked")
    public void testBindBridgeAndTypedEvent() {
        String datapackLib = """
                library {
                    setup {
                        id = "expansionTools"
                    }

                    func tripleValue {
                        param var amount = 0.0
                        return amount * 3.0
                    }
                }
                """;
        ParsedHnsScript parsedLib = HnsExtensionInterpreter.interpretScript(datapackLib, "expansion_tools.hns");
        Assertions.assertNotNull(parsedLib);
        ScriptLibrary lib = ScriptLibrary.fromParsedScript(
                parsedLib, ResourceLocation.fromNamespaceAndPath("hnstoolexpansion", "expansion_tools")
        );
        ScriptLibraryLoader.INSTANCE.registerLibrary(lib);

        List<String> typedCalls = new ArrayList<>();
        HnsScriptingRegisterEvent registerEvent = new HnsScriptingRegisterEvent();
        registerEvent.registerLibraryFunction("typedAddon", "hackersandslashers", "echoNumber", List.of("v"), call ->
                ScriptExecutionContext.toDouble(call.get("v")) + 1.0);
        registerEvent.registerAction("typedaddon:ping", (CombatContext ctx, ActionParams params) ->
                typedCalls.add("ping:" + params.getString("msg", "")));

        AtomicReference<Map<String, Object>> capturedBridge = new AtomicReference<>();
        HnsInterModBridgeManager.handleMessage(
                "external_mod",
                HnsInterModBridgeManager.METHOD_BIND_BRIDGE,
                (Consumer<Map<String, Object>>) capturedBridge::set
        );

        Map<String, Object> bridge = capturedBridge.get();
        Assertions.assertNotNull(bridge);

        Predicate<String> hasLibrary = (Predicate<String>) bridge.get("hasLibrary");
        Predicate<String> hasFunction = (Predicate<String>) bridge.get("hasFunction");
        Predicate<String> hasAbility = (Predicate<String>) bridge.get("hasAbility");
        Predicate<String> hasResource = (Predicate<String>) bridge.get("hasResource");
        Function<Map<String, Object>, Object> callLibrary =
                (Function<Map<String, Object>, Object>) bridge.get("callLibrary");
        Consumer<Map<String, Object>> dispatchAction =
                (Consumer<Map<String, Object>>) bridge.get("dispatchAction");

        Ability testAbility = new Ability();
        ResourceLocation testAbilityId = ResourceLocation.fromNamespaceAndPath("mod_x", "test_parry");
        testAbility.setId(testAbilityId);
        AbilityLoader.INSTANCE.abilities.put(testAbilityId, testAbility);

        Assertions.assertTrue(hasLibrary.test("expansionTools"));
        Assertions.assertTrue(hasLibrary.test("typedAddon"));
        Assertions.assertTrue(hasFunction.test("expansionTools.tripleValue"));
        Assertions.assertTrue(hasFunction.test("typedAddon.echoNumber"));
        Assertions.assertTrue(hasAbility.test("mod_x:test_parry"));
        Assertions.assertFalse(hasAbility.test("mod_x:nonexistent_ability"));
        Assertions.assertTrue(hasResource.test("energy"));

        // External Java mod invokes an HnScript datapack function by named or positional args
        Object datapackResult = callLibrary.apply(Map.of(
                "call", "expansionTools.tripleValue",
                "args", Map.of("amount", 7.0)
        ));
        Assertions.assertEquals(21.0, ScriptExecutionContext.toDouble(datapackResult), 0.001);

        Object typedResult = callLibrary.apply(Map.of(
                "library", "typedAddon",
                "function", "echoNumber",
                "args", List.of(9.0)
        ));
        Assertions.assertEquals(10.0, ScriptExecutionContext.toDouble(typedResult), 0.001);

        dispatchAction.accept(Map.of(
                "action", "typedaddon:ping",
                "params", Map.of("msg", "hello_bridge")
        ));
        Assertions.assertEquals(List.of("ping:hello_bridge"), typedCalls);
    }
}
