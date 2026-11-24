package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientScriptActionBridge;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.ast.ScriptLibraryFunction;
import net.dndats.hackersandslashers.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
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

public class ScriptLibraryTest {

    private Map<ResourceLocation, ScriptLibrary> savedLibraries;

    @BeforeEach
    public void saveLibraries() {
        this.savedLibraries = new HashMap<>(ScriptLibraryLoader.INSTANCE.getAllLibraries());
        ScriptLibraryLoader.INSTANCE.replaceAll(Map.of());
        ClientScriptActionBridge.Holder.register(null);
    }

    @AfterEach
    public void restoreLibraries() {
        ScriptLibraryLoader.INSTANCE.replaceAll(this.savedLibraries);
        ClientScriptActionBridge.Holder.register(null);
    }

    @Test
    @DisplayName("Library parses actions, param var defaults, static vars, and enforces setup.id contract")
    public void testLibraryParsingAndContracts() {
        String libScript = """
                static var LIB_MULTIPLIER = 2.5

                library {
                    setup {
                        id = "combatUtils"
                    }

                    action computeScaling {
                        param var baseDamage = 4.0
                        param var bonus
                        local var internalStep = baseDamage * LIB_MULTIPLIER
                    }

                    func quickPing {
                        param var label = "ping"
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(libScript, "combat_utils.hns");
        Assertions.assertNotNull(parsed);
        Assertions.assertTrue(parsed.isType("library"));

        ScriptLibrary library = ScriptLibrary.fromParsedScript(parsed, ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "combat_utils"));
        Assertions.assertEquals("combatUtils", library.getCallAlias());
        Assertions.assertEquals(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "combatutils"), library.getId());

        ScriptLibraryFunction computeScaling = library.getFunction("computeScaling");
        Assertions.assertNotNull(computeScaling);
        Assertions.assertEquals(2, computeScaling.getParameters().size());
        Assertions.assertEquals("baseDamage", computeScaling.getParameters().get(0).name());
        Assertions.assertNotNull(computeScaling.getParameters().get(0).defaultExpression());
        Assertions.assertEquals("bonus", computeScaling.getParameters().get(1).name());
        Assertions.assertNull(computeScaling.getParameters().get(1).defaultExpression());

        ScriptLibraryFunction quickPing = library.getFunction("quickPing");
        Assertions.assertNotNull(quickPing);
        Assertions.assertEquals(1, quickPing.getParameters().size());

        JsonObject missingSetup = HnsExtensionInterpreter.interpret("""
                library {
                    action helper {
                        param var x = 1
                    }
                }
                """, "missing_setup_library.hns");
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> ScriptLibrary.fromJson(missingSetup, ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "bad")));

        JsonObject reservedEventAlias = HnsExtensionInterpreter.interpret("""
                library {
                    setup {
                        id = "event"
                    }
                }
                """, "reserved_event_library.hns");
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> ScriptLibrary.fromJson(reservedEventAlias, ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "event")));
    }

    @Test
    @DisplayName("param var declarations outside top-level library actions and invalid library calls are rejected")
    public void testParamValidationAndNamespaceSafety() {
        String paramInAbility = """
                ability {
                    setup {
                        id = "hackersandslashers:invalid_param"
                    }
                    events {
                        onAttackHit {
                            param var bad = 1
                        }
                    }
                }
                """;
        Assertions.assertNull(
                HnsExtensionInterpreter.interpretScript(paramInAbility, "param_in_ability.hns"),
                "param var must fail outside library actions"
        );

        String paramNestedInIf = """
                library {
                    setup {
                        id = "badLib"
                    }
                    action broken {
                        if (true) {
                            param var nested = 5
                        }
                    }
                }
                """;
        Assertions.assertNull(
                HnsExtensionInterpreter.interpretScript(paramNestedInIf, "param_nested_in_if.hns"),
                "param var must fail when nested inside an if block"
        );

        String callOnReservedEvent = """
                combat_item {
                    events {
                        onAttackHit {
                            event.someHelper { x = 1 }
                        }
                    }
                }
                """;
        Assertions.assertNull(
                HnsExtensionInterpreter.interpretScript(callOnReservedEvent, "call_on_event.hns"),
                "Calling functions on reserved event namespace must fail at parse time"
        );
    }

    @Test
    @DisplayName("Library calls support named blocks, positional arguments, isolated frames, event.*, and nested calls")
    public void testLibraryInvocationScopingAndArguments() {
        List<String> capturedSounds = new ArrayList<>();
        ActionExecutor.register("testCaptureSound", (CombatContext ctx, JsonObject params) -> {
            capturedSounds.add(params.get("sound").getAsString() + "@" + params.get("volume").getAsDouble());
        });

        String libHns = """
                static var BASE_SOUND = "hackersandslashers:base_whoosh"

                library {
                    setup {
                        id = "combatUtils"
                    }

                    action playScaledSound {
                        param var soundId = BASE_SOUND
                        param var volume = 1.0
                        local var localTemp = volume * 2.0

                        if (event.isMelee) {
                            testCaptureSound {
                                sound = soundId
                                volume = localTemp
                            }
                        }
                    }

                    action delegateCall {
                        param var vol = 0.25
                        combatUtils.playScaledSound("hackersandslashers:player_parry", vol)
                    }
                }
                """;

        ParsedHnsScript parsedLib = HnsExtensionInterpreter.interpretScript(libHns, "combat_utils.hns");
        Assertions.assertNotNull(parsedLib);
        ScriptLibrary library = ScriptLibrary.fromParsedScript(parsedLib, ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "combat_utils"));
        ScriptLibraryLoader.INSTANCE.registerLibrary(library);

        String callerScript = """
                combat_item {
                    local var callerPreserved = 0
                    events {
                        onDefenseHit {
                            local var localTemp = 999
                            local var callerVol = 0.75

                            // Named call overriding one param and keeping default for the other
                            combatUtils.playScaledSound {
                                volume = callerVol
                            }

                            // Positional call + nested library forwarding
                            combatUtils.delegateCall(0.5)

                            // Verify localTemp inside library did not overwrite caller's localTemp
                            callerPreserved = localTemp
                        }
                    }
                }
                """;

        ParsedHnsScript parsedCaller = HnsExtensionInterpreter.interpretScript(callerScript, "caller.hns");
        Assertions.assertNotNull(parsedCaller);
        ScriptEventBlock block = parsedCaller.eventBlocks().get("onDefenseHit");
        Assertions.assertNotNull(block);

        List<ScriptStatement> stmts = block.getStatements();
        Assertions.assertInstanceOf(ScriptStatement.LibraryCallStatement.class, stmts.get(2));
        Assertions.assertInstanceOf(ScriptStatement.LibraryCallStatement.class, stmts.get(3));

        ScriptExecutionContext execCtx = new ScriptExecutionContext(
                null, null, null, null, null, "test",
                Map.of("isMelee", true), null, null
        );
        block.execute(execCtx);

        Assertions.assertEquals(
                List.of(
                        "hackersandslashers:base_whoosh@1.5",
                        "hackersandslashers:player_parry@1.0"
                ),
                capturedSounds
        );
        Assertions.assertEquals(999.0, ((Number) execCtx.getVariable("callerPreserved")).doubleValue(), 0.001);
        Assertions.assertEquals(999.0, ((Number) execCtx.getVariable("localTemp")).doubleValue(), 0.001);
        Assertions.assertNull(execCtx.getVariable("volume"), "Library parameter must not leak into caller locals");
    }

    @Test
    @DisplayName("Recursive library calls abort cleanly at MAX_CALL_DEPTH and ScriptSyncHelper syncs libraries")
    public void testRecursionSafetyAndMultiplayerSync() {
        String recursiveLib = """
                library {
                    setup {
                        id = "loopUtils"
                    }

                    action pingLoop {
                        param var depth = 0
                        loopUtils.pingLoop(depth + 1)
                    }
                }
                """;

        ScriptSyncHelper.SyncBundle bundle = new ScriptSyncHelper.SyncBundle();
        bundle.categories.put(ScriptSyncHelper.CATEGORY_LIBRARIES,
                new ScriptSyncHelper.CategorySyncData(Map.of("testpack:loop_utils", recursiveLib), Map.of()));

        byte[] compressed = ScriptSyncHelper.compressBundle(bundle);
        ScriptSyncHelper.SyncBundle decoded = ScriptSyncHelper.decompressBundle(compressed);
        ScriptSyncHelper.applySyncedBundle(decoded);

        ScriptLibrary synced = ScriptLibraryLoader.INSTANCE.getLibrary("loopUtils");
        Assertions.assertNotNull(synced, "ScriptSyncHelper must reconstruct synced libraries by alias");
        Assertions.assertNotNull(synced.getFunction("pingLoop"));

        String caller = """
                combat_item {
                    local var survived = false
                    events {
                        onAttackHit {
                            loopUtils.pingLoop(1)
                            survived = true
                        }
                    }
                }
                """;
        ParsedHnsScript parsedCaller = HnsExtensionInterpreter.interpretScript(caller, "loop_caller.hns");
        Assertions.assertNotNull(parsedCaller);
        ScriptExecutionContext ctx = new ScriptExecutionContext(null, null, null, null);
        Assertions.assertDoesNotThrow(() -> parsedCaller.eventBlocks().get("onAttackHit").execute(ctx));
        Assertions.assertEquals(true, ctx.getVariable("survived"));
    }

    @Test
    @DisplayName("Library func supports return expressions, expression calls, bare returns, and native Java functions")
    public void testValueReturningAndHybridLibraryFunctions() {
        String mathLibHns = """
                static var SCALE = 2.0

                library {
                    setup {
                        id = "hybridTools"
                    }

                    func computeHeightBonus {
                        param var height = 0.0
                        param var cap = 20.0
                        if height <= 1.0 {
                            return 0.0
                        }
                        return min(height * SCALE, cap)
                    }

                    func forwardSum {
                        param var x = 1.0
                        local var base = hybridTools.computeHeightBonus(x, 12.0)
                        return base + 3.0
                    }
                }
                """;

        ParsedHnsScript parsedLib = HnsExtensionInterpreter.interpretScript(mathLibHns, "hybrid_tools.hns");
        Assertions.assertNotNull(parsedLib);
        ScriptLibrary lib = ScriptLibrary.fromParsedScript(
                parsedLib,
                ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "hybrid_tools")
        );

        // Attach a native Java bridge function directly onto the same hybrid library
        lib.registerNativeFunction("nativeBoost", List.of("value", "bonus"), call -> {
            double val = ScriptExecutionContext.toDouble(call.get("value"));
            double bonus = ScriptExecutionContext.toDouble(call.get("bonus"));
            @SuppressWarnings("unchecked")
            Map<String, Object> eventMap = (Map<String, Object>) call.get("event");
            double critScale = Boolean.TRUE.equals(eventMap.get("isCrit")) ? 2.0 : 1.0;
            return (val + bonus) * critScale;
        });

        ScriptLibraryLoader.INSTANCE.registerLibrary(lib);

        String callerHns = """
                combat_item {
                    local var outSmall = 0.0
                    local var outCap = 0.0
                    local var outNamed = 0.0
                    local var outNativePos = 0.0
                    local var outNativeNamed = 0.0
                    local var afterBareReturnRan = false

                    events {
                        onAttackHit {
                            outSmall = hybridTools.computeHeightBonus(0.5, 20.0)
                            outCap = hybridTools.forwardSum(10.0)
                            outNamed = hybridTools.computeHeightBonus {
                                height = 6.0
                                cap = 15.0
                            }
                            outNativePos = hybridTools.nativeBoost(4.0, 1.0)
                            if (hybridTools.nativeBoost { value = 3.0, bonus = 2.0 } >= 10.0) {
                                outNativeNamed = 100.0
                            }
                            if !event.isCrit {
                                return
                            }
                            return
                            afterBareReturnRan = true
                        }
                    }
                }
                """;

        ParsedHnsScript parsedCaller = HnsExtensionInterpreter.interpretScript(callerHns, "hybrid_caller.hns");
        Assertions.assertNotNull(parsedCaller);
        ScriptEventBlock onAttackHit = parsedCaller.eventBlocks().get("onAttackHit");
        Assertions.assertNotNull(onAttackHit);

        ScriptExecutionContext ctx = new ScriptExecutionContext(
                null, null, null, null, null, "test_hybrid",
                Map.of("isCrit", true), null, null
        );
        onAttackHit.execute(ctx);

        Assertions.assertEquals(0.0, ((Number) ctx.getVariable("outSmall")).doubleValue(), 0.001);
        Assertions.assertEquals(15.0, ((Number) ctx.getVariable("outCap")).doubleValue(), 0.001);
        Assertions.assertEquals(12.0, ((Number) ctx.getVariable("outNamed")).doubleValue(), 0.001);
        Assertions.assertEquals(10.0, ((Number) ctx.getVariable("outNativePos")).doubleValue(), 0.001);
        Assertions.assertEquals(100.0, ((Number) ctx.getVariable("outNativeNamed")).doubleValue(), 0.001);
        Assertions.assertNotEquals(Boolean.TRUE, ctx.getVariable("afterBareReturnRan"),
                "Bare return must stop remaining statements without swallowing next-line statements during parsing");
    }
}

