package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatEventDispatcher;
import net.dndats.hackersandslashers.scripting.ast.ActionParams;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.events.EventPhase;
import net.dndats.hackersandslashers.scripting.events.ScriptEventCapability;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.loaders.EventEmitterLoader;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.EventEmitterDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptLibrary;
import net.dndats.hackersandslashers.scripting.sync.ScriptSyncHelper;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.InactiveProfiler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Verifies Phase 3 runtime performance optimizations and HnScript ergonomic/functional features:
 * constant folding with {@link ActionParams}, compound assignments, switch/match, return guard clauses,
 * parameterless actions without braces, built-in math/random functions, spatial AoE selectors, and global {@code event_emitter}.
 */
public class Phase3FeaturesTest {

    private Map<ResourceLocation, EventEmitterDefinition> savedEmitters;
    private Map<ResourceLocation, ScriptLibrary> savedLibraries;

    @BeforeEach
    public void saveState() {
        this.savedEmitters = new HashMap<>(EventEmitterLoader.INSTANCE.getAllEmitters());
        this.savedLibraries = new HashMap<>(ScriptLibraryLoader.INSTANCE.getAllLibraries());
        EventEmitterLoader.INSTANCE.replaceAll(Map.of());
    }

    @AfterEach
    public void restoreState() {
        EventEmitterLoader.INSTANCE.replaceAll(this.savedEmitters);
        ScriptLibraryLoader.INSTANCE.replaceAll(this.savedLibraries);
    }

    @Test
    @DisplayName("ActionStatement folds constant parameters into ActionParams cache and executes directly")
    public void testActionParamsConstantFoldingAndDirectExecution() throws Exception {
        List<ActionParams> captured = new ArrayList<>();
        ActionExecutor.register("testParamsCapture", (CombatContext ctx, ActionParams params) -> captured.add(params));

        String script = """
                ability {
                    setup { id = "testpack:const_fold" }
                    events {
                        onAttackHit {
                            playSound {
                                sound = "hackersandslashers:impact"
                                volume = clamp(1.2, 0.5, 1.0)
                                pitch = 1.0 + 0.25
                            }
                            testParamsCapture {
                                label = "dynamic"
                                amount = event.damage * 2
                            }
                            testParamsCapture {
                                label = "static"
                                vec = [1.0, 2.0, 3.0]
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(script, "const_fold.hns");
        ScriptEventBlock block = parsed.eventBlocks().get("onAttackHit");
        Assertions.assertNotNull(block);

        ScriptStatement.ActionStatement soundStmt = Assertions.assertInstanceOf(
                ScriptStatement.ActionStatement.class, block.getStatements().get(0));
        ScriptStatement.ActionStatement dynStmt = Assertions.assertInstanceOf(
                ScriptStatement.ActionStatement.class, block.getStatements().get(1));
        ScriptStatement.ActionStatement statStmt = Assertions.assertInstanceOf(
                ScriptStatement.ActionStatement.class, block.getStatements().get(2));

        Assertions.assertTrue(soundStmt.hasConstantParams(), "Pure literal + deterministic builtin args must constant-fold");
        Assertions.assertFalse(dynStmt.hasConstantParams(), "event.* dependency must evaluate per invocation");
        Assertions.assertTrue(statStmt.hasConstantParams(), "Literal array vector must constant-fold");

        ScriptExecutionContext ctx = new ScriptExecutionContext(
                null, null, null, null, null, "test", Map.of("damage", 10.0), Map.of(), Set.of());
        Assertions.assertSame(soundStmt.evaluateParams(ctx), soundStmt.evaluateParams(ctx),
                "Constant-folded ActionParams must reuse cached instance across executions");

        block.execute(ctx);
        Assertions.assertEquals(2, captured.size());
        Assertions.assertEquals(20.0, captured.get(0).getDouble("amount", 0.0), 0.001);
        Assertions.assertNotNull(captured.get(1).getVec3("vec"));
        Assertions.assertEquals(2.0, captured.get(1).getVec3("vec").y, 0.001);

        // Verify DamageModificationHelper works directly with ActionParams without constructing JsonObject upfront
        DamageModificationHelper.DamageModifierState modState = new DamageModificationHelper.DamageModifierState();
        DamageModificationHelper.applyParamsToState(modState, ActionParams.of(Map.of("add", 5.0, "multiplier", 2.0)));
        Assertions.assertEquals(30.0f, modState.applyTo(10.0f), 0.001f);
    }

    @Test
    @DisplayName("Compound assignments, switch/match, return guard clauses, and braceless actions execute accurately")
    public void testCompoundAssignSwitchReturnAndBracelessActions() throws Exception {
        List<String> eventsLog = new ArrayList<>();
        ActionExecutor.register("testStepLog", (CombatContext ctx, ActionParams params) ->
                eventsLog.add(params.getString("msg", "")));

        String libScript = """
                library {
                    setup { id = "guardLib" }
                    action earlyHelper {
                        param var abortEarly = false
                        testStepLog { msg = "lib_enter" }
                        if abortEarly {
                            return
                        }
                        testStepLog { msg = "lib_after" }
                    }
                }
                """;
        ParsedHnsScript parsedLib = HnsExtensionParser.parseScript(libScript, "guard_lib.hns");
        ScriptLibraryLoader.INSTANCE.registerLibrary(
                ScriptLibrary.fromParsedScript(parsedLib, ResourceLocation.parse("testpack:guard_lib")));

        String script = """
                ability {
                    setup { id = "testpack:ergonomics" }
                    local var counter = 10
                    local var text = "Hit"
                    local var branch = ""
                    local var afterReturnRan = false

                    events {
                        onAttackHit {
                            counter += 5
                            counter -= 3
                            counter *= 2
                            counter /= 4
                            counter %= 4
                            text += "!"

                            switch event.hitType {
                                "SLASH", "THRUST" {
                                    branch = "edged"
                                }
                                "SLAM" {
                                    branch = "heavy"
                                }
                                default {
                                    branch = "other"
                                }
                            }

                            resetFightstyle
                            resetFightstyle()

                            guardLib.earlyHelper(true)
                            testStepLog { msg = "caller_continued" }

                            if event.isCrit {
                                return
                            }
                            afterReturnRan = true
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(script, "ergonomics.hns");
        ScriptEventBlock block = parsed.eventBlocks().get("onAttackHit");
        Assertions.assertNotNull(block);

        // (((10 + 5) - 3) * 2) / 4 % 4 = (12 * 2 / 4) % 4 = 6 % 4 = 2.0
        ScriptExecutionContext ctx = new ScriptExecutionContext(
                null, null, null, null, null, "test",
                Map.of("hitType", "THRUST", "isCrit", true),
                parsed.staticVariables(), Set.of()
        );
        ctx.setVariable("counter", 10.0);
        ctx.setVariable("text", "Hit");
        ctx.setVariable("branch", "");
        ctx.setVariable("afterReturnRan", false);

        block.execute(ctx);

        Assertions.assertEquals(2.0, ((Number) ctx.getVariable("counter")).doubleValue(), 0.001);
        Assertions.assertEquals("Hit!", ctx.getVariable("text"));
        Assertions.assertEquals("edged", ctx.getVariable("branch"));
        Assertions.assertEquals(Boolean.FALSE, ctx.getVariable("afterReturnRan"),
                "return inside event must skip trailing statements");
        Assertions.assertEquals(List.of("lib_enter", "caller_continued"), eventsLog,
                "return inside library action must exit only the library frame and preserve caller execution");

        // Reject compound assign to static var
        String badCompoundStatic = """
                static var LIMIT = 10
                ability {
                    setup { id = "testpack:bad_comp" }
                    events {
                        onAttackHit {
                            LIMIT += 1
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(badCompoundStatic, "bad_comp.hns"));
    }

    @Test
    @DisplayName("Built-in math/random functions evaluate cleanly and reject invalid function names or arity")
    public void testBuiltinMathAndRandomFunctions() throws Exception {
        String script = """
                ability {
                    setup { id = "testpack:builtins" }
                    local var vMin = min(10, 4)
                    local var vMax = max(10, 4)
                    local var vClamp = clamp(25, 0, 10)
                    local var vAbs = abs(-7.5)
                    local var vFloor = floor(3.9)
                    local var vCeil = ceil(3.1)
                    local var vRound = round(3.6)
                    local var vSqrt = sqrt(16)
                    local var vLerp = lerp(10, 20, 0.25)
                    local var vRand = random(1.0, 2.0)
                    local var vRandInt = randomInt(5, 5)
                    local var vChance = chance(1.0)

                    events {
                        onAttackHit {
                            vMin = min(event.damage, 4)
                            vMax = max(10, 4)
                            vClamp = clamp(event.damage, 0, 10)
                            vAbs = abs(-7.5)
                            vFloor = floor(3.9)
                            vCeil = ceil(3.1)
                            vRound = round(3.6)
                            vSqrt = sqrt(16)
                            vLerp = lerp(10, 20, 0.25)
                            vRand = random(1.0, 2.0)
                            vRandInt = randomInt(5, 5)
                            vChance = chance(1.0)
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(script, "builtins.hns");
        ScriptExecutionContext ctx = new ScriptExecutionContext(
                null, null, null, null, null, "test",
                Map.of("damage", 25.0), parsed.staticVariables(), Set.of()
        );
        parsed.eventBlocks().get("onAttackHit").execute(ctx);

        Assertions.assertEquals(4.0, ((Number) ctx.getVariable("vMin")).doubleValue(), 0.001);
        Assertions.assertEquals(10.0, ((Number) ctx.getVariable("vMax")).doubleValue(), 0.001);
        Assertions.assertEquals(10.0, ((Number) ctx.getVariable("vClamp")).doubleValue(), 0.001);
        Assertions.assertEquals(7.5, ((Number) ctx.getVariable("vAbs")).doubleValue(), 0.001);
        Assertions.assertEquals(3.0, ((Number) ctx.getVariable("vFloor")).doubleValue(), 0.001);
        Assertions.assertEquals(4.0, ((Number) ctx.getVariable("vCeil")).doubleValue(), 0.001);
        Assertions.assertEquals(4.0, ((Number) ctx.getVariable("vRound")).doubleValue(), 0.001);
        Assertions.assertEquals(4.0, ((Number) ctx.getVariable("vSqrt")).doubleValue(), 0.001);
        Assertions.assertEquals(12.5, ((Number) ctx.getVariable("vLerp")).doubleValue(), 0.001);
        double rand = ((Number) ctx.getVariable("vRand")).doubleValue();
        Assertions.assertTrue(rand >= 1.0 && rand <= 2.0);
        Assertions.assertEquals(5.0, ((Number) ctx.getVariable("vRandInt")).doubleValue(), 0.001);
        Assertions.assertEquals(Boolean.TRUE, ctx.getVariable("vChance"));

        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript("""
                        ability {
                            setup { id = "testpack:bad_fn" }
                            local var x = 0
                            events { onAttackHit { x = clamp(1, 2) } }
                        }
                        """, "bad_arity.hns"));
    }

    @Test
    @DisplayName("Spatial selectors parse into SpatialScopeStatement and respect VISUAL_ONLY guard")
    public void testSpatialSelectorsParsingAndCapabilityGuard() throws Exception {
        String validSpatial = """
                ability {
                    setup { id = "testpack:spatial_aoe" }
                    events {
                        onAbilityCast {
                            at entitiesInRadius(4.5) {
                                playSound { sound = "hackersandslashers:impact" }
                            }
                            at hostilesInRadius(3.0) {
                                dealDamage { amount = 6.0 }
                            }
                            at alliesInRadius(6.0) {
                                heal { amount = 4.0 }
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionParser.parseScript(validSpatial, "spatial_aoe.hns");
        List<ScriptStatement> stmts = parsed.eventBlocks().get("onAbilityCast").getStatements();
        Assertions.assertEquals(3, stmts.size());

        ScriptStatement.SpatialScopeStatement all = Assertions.assertInstanceOf(
                ScriptStatement.SpatialScopeStatement.class, stmts.get(0));
        ScriptStatement.SpatialScopeStatement hostiles = Assertions.assertInstanceOf(
                ScriptStatement.SpatialScopeStatement.class, stmts.get(1));
        ScriptStatement.SpatialScopeStatement allies = Assertions.assertInstanceOf(
                ScriptStatement.SpatialScopeStatement.class, stmts.get(2));

        Assertions.assertEquals(ScriptStatement.SpatialFilter.ALL_LIVING, all.filter());
        Assertions.assertEquals(ScriptStatement.SpatialFilter.HOSTILES, hostiles.filter());
        Assertions.assertEquals(ScriptStatement.SpatialFilter.ALLIES, allies.filter());

        // Ensure null/safe execution when no world/level is present
        ScriptExecutionContext nullCtx = new ScriptExecutionContext(null, null, null, null);
        Assertions.assertDoesNotThrow(() -> parsed.eventBlocks().get("onAbilityCast").execute(nullCtx));

        // VISUAL_ONLY capability must still block gameplay actions nested inside spatial selector
        String visualViolation = """
                weapon_vfx {
                    setup { id = "testpack:bad_spatial_vfx", layers = [] }
                    events {
                        onImpact {
                            at hostilesInRadius(4.0) {
                                dealDamage { amount = 5.0 }
                            }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(visualViolation, "bad_spatial_vfx.hns"));
    }

    @Test
    @DisplayName("Global event_emitter loads with priority order, syncs across GZIP, and dispatches globally")
    public void testGlobalEventEmitterLoaderSyncAndDispatch(@TempDir Path tempPackRoot) throws Exception {
        List<String> dispatchOrder = new ArrayList<>();
        ActionExecutor.register("testEmitterRecord", (CombatContext ctx, ActionParams params) ->
                dispatchOrder.add(params.getString("tag", "")));

        Path lowPath = tempPackRoot.resolve("data/custompack/event_emitters/low_priority.hns");
        Files.createDirectories(lowPath.getParent());
        Files.writeString(lowPath, """
                event_emitter {
                    setup {
                        id = "custompack:low_priority"
                        priority = 5
                    }
                    events {
                        onAttackHit {
                            testEmitterRecord { tag = "low" }
                        }
                    }
                }
                """, StandardCharsets.UTF_8);

        Path highPath = tempPackRoot.resolve("data/custompack/event_emitters/high_priority.hns");
        Files.writeString(highPath, """
                event_emitter {
                    setup {
                        id = "custompack:high_priority"
                        priority = 20
                    }
                    events {
                        onAttackHit {
                            testEmitterRecord { tag = "high" }
                        }
                    }
                }
                """, StandardCharsets.UTF_8);

        TestableEmitterLoader loader = new TestableEmitterLoader();
        PackLocationInfo packInfo = new PackLocationInfo("temp_pack", Component.literal("Temp"), PackSource.WORLD, Optional.empty());
        try (PathPackResources pack = new PathPackResources(packInfo, tempPackRoot);
             MultiPackResourceManager resourceManager = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(pack))) {
            loader.runReload(resourceManager);
        }

        List<EventEmitterDefinition> ordered = loader.getOrderedEmitters();
        Assertions.assertEquals(2, ordered.size());
        Assertions.assertEquals("high_priority", ordered.get(0).getId().getPath());
        Assertions.assertEquals("low_priority", ordered.get(1).getId().getPath());
        Assertions.assertEquals(ScriptEventCapability.COMBAT_AND_VISUAL, ordered.get(0).getEventCapability());

        // Verify ScriptSyncHelper round-trip and live EventEmitterLoader dispatch
        ScriptSyncHelper.SyncBundle bundle = new ScriptSyncHelper.SyncBundle();
        Map<String, String> hnsSources = new HashMap<>();
        loader.getRawHnsSourcesSnapshot().forEach((id, src) -> hnsSources.put(id.toString(), src));
        bundle.categories.put(ScriptSyncHelper.CATEGORY_EVENT_EMITTERS,
                new ScriptSyncHelper.CategorySyncData(hnsSources, Map.of()));

        ScriptSyncHelper.SyncBundle decoded = ScriptSyncHelper.decompressBundle(ScriptSyncHelper.compressBundle(bundle));
        ScriptSyncHelper.applySyncedBundle(decoded);

        Assertions.assertEquals(2, EventEmitterLoader.INSTANCE.getOrderedEmitters().size());

        CombatEventDispatcher.dispatch(null, null, null, null, CombatEventRegistry.ATTACK, EventPhase.HIT);
        Assertions.assertEquals(List.of("high", "low"), dispatchOrder,
                "Global event_emitters must fire in descending priority order");
    }

    private static final class TestableEmitterLoader extends EventEmitterLoader {
        void runReload(ResourceManager resourceManager) {
            Map<ResourceLocation, JsonElement> prepared = prepare(resourceManager, InactiveProfiler.INSTANCE);
            apply(prepared, resourceManager, InactiveProfiler.INSTANCE);
        }
    }
}

