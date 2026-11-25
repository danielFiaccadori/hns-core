package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientScriptActionBridge;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hnscript.api.annotations.HnsContext;
import net.dndats.hnscript.api.annotations.HnsFunction;
import net.dndats.hnscript.api.annotations.HnsLibrary;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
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

public class ScriptLibraryTest {

    private Map<ResourceLocation, ScriptLibrary> savedLibraries;
    private static final List<String> CAPTURED_SOUNDS = new ArrayList<>();

    @HnsLibrary(value = "combatUtils", namespace = "hackersandslashers")
    public static final class AnnotatedCombatUtilsHelper {

        private static final String BASE_SOUND = "hackersandslashers:base_whoosh";
        private static final double SCALE = 2.0;

        @HnsFunction("playScaledSound")
        public static void playScaledSound(
                @HnsParam(value = "soundId", defaultString = BASE_SOUND) String soundId,
                @HnsParam(value = "volume", defaultDouble = 1.0) double volume,
                @HnsContext("isCrit") boolean isCrit
        ) {
            if (isCrit) {
                CAPTURED_SOUNDS.add(soundId + "@" + (volume * SCALE));
            }
        }

        @HnsFunction("computeHeightBonus")
        public static double computeHeightBonus(
                @HnsParam(value = "height", defaultDouble = 0.0) double height,
                @HnsParam(value = "cap", defaultDouble = 20.0) double cap
        ) {
            if (height <= 1.0) {
                return 0.0;
            }
            return Math.min(height * SCALE, cap);
        }
    }

    @BeforeEach
    public void saveLibraries() {
        CAPTURED_SOUNDS.clear();
        this.savedLibraries = new HashMap<>(ScriptLibraryLoader.INSTANCE.getAllLibraries());
        ScriptLibraryLoader.INSTANCE.clearNativeLibraries();
        ScriptLibraryLoader.INSTANCE.replaceAll(Map.of());
        ClientScriptActionBridge.Holder.register(null);
    }

    @AfterEach
    public void restoreLibraries() {
        ScriptLibraryLoader.INSTANCE.clearNativeLibraries();
        ScriptLibraryLoader.INSTANCE.replaceAll(this.savedLibraries);
        ClientScriptActionBridge.Holder.register(null);
    }

    @Test
    @DisplayName("Libraries are exclusively Java-backed and .hns library blocks are rejected")
    public void testJavaOnlyLibraryContractsAndRejectionOfDatapackLibrary() {
        String datapackLibrary = """
                library {
                    setup {
                        id = "combatUtils"
                    }
                }
                """;
        Assertions.assertNull(
                HnsExtensionInterpreter.interpretScript(datapackLibrary, "combat_utils.hns"),
                "Datapack .hns library declarations must be rejected now that libraries are Java-annotation only"
        );

        HnsAnnotationManager.registerAnnotatedClass(AnnotatedCombatUtilsHelper.class);

        ScriptLibrary registered = ScriptLibraryLoader.INSTANCE.getLibrary("combatUtils");
        Assertions.assertNotNull(registered);
        Assertions.assertEquals("combatUtils", registered.getCallAlias());
        Assertions.assertEquals(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "combatutils"), registered.getId());
        Assertions.assertNotNull(registered.getCallable("playScaledSound"));
        Assertions.assertNotNull(registered.getCallable("computeHeightBonus"));
    }

    @Test
    @DisplayName("param var inside event blocks and calls on reserved 'event' namespace are rejected")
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
                "param var must fail inside procedural event blocks"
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
    @DisplayName("Java-backed library calls support named blocks, positional arguments, event.*, and expressions")
    public void testJavaLibraryInvocationScopingAndArguments() {
        HnsAnnotationManager.registerAnnotatedClass(AnnotatedCombatUtilsHelper.class);

        ScriptLibrary lib = ScriptLibraryLoader.INSTANCE.getLibrary("combatUtils");
        Assertions.assertNotNull(lib);

        // Native programmatic callback alongside @HnsFunction helper methods
        ScriptLibrary hybrid = new ScriptLibrary(
                ResourceLocation.fromNamespaceAndPath("hackersandslashers", "hybridtools"),
                "hybridTools"
        );
        hybrid.registerNativeFunction("nativeBoost", List.of("value", "bonus"), call -> {
            double val = ScriptExecutionContext.toDouble(call.get("value"));
            double bonus = ScriptExecutionContext.toDouble(call.get("bonus"));
            @SuppressWarnings("unchecked")
            Map<String, Object> eventMap = (Map<String, Object>) call.get("event");
            double critScale = Boolean.TRUE.equals(eventMap.get("isCrit")) ? 2.0 : 1.0;
            return (val + bonus) * critScale;
        });
        ScriptLibraryLoader.INSTANCE.registerLibrary(hybrid);

        String callerScript = """
                combat_item {
                    local var callerPreserved = 0
                    local var outSmall = 0.0
                    local var outNamed = 0.0
                    local var outNativePos = 0.0
                    local var outNativeNamed = 0.0
                    local var afterBareReturnRan = false

                    events {
                        onAttackHit {
                            local var localTemp = 999
                            local var callerVol = 0.75

                            // Named call overriding one param and keeping @HnsParam default for the other
                            combatUtils.playScaledSound {
                                volume = callerVol
                            }

                            // Positional call
                            combatUtils.playScaledSound("hackersandslashers:player_parry", 0.5)

                            callerPreserved = localTemp
                            outSmall = combatUtils.computeHeightBonus(0.5, 20.0)
                            outNamed = combatUtils.computeHeightBonus {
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

        ParsedHnsScript parsedCaller = HnsExtensionInterpreter.interpretScript(callerScript, "caller.hns");
        Assertions.assertNotNull(parsedCaller);
        ScriptEventBlock block = parsedCaller.eventBlocks().get("onAttackHit");
        Assertions.assertNotNull(block);

        List<ScriptStatement> stmts = block.getStatements();
        Assertions.assertInstanceOf(ScriptStatement.LibraryCallStatement.class, stmts.get(2));
        Assertions.assertInstanceOf(ScriptStatement.LibraryCallStatement.class, stmts.get(3));

        ScriptExecutionContext execCtx = new ScriptExecutionContext(
                null, null, null, null, null, "test",
                Map.of("isCrit", true), null, null
        );
        block.execute(execCtx);

        Assertions.assertEquals(
                List.of(
                        "hackersandslashers:base_whoosh@1.5",
                        "hackersandslashers:player_parry@1.0"
                ),
                CAPTURED_SOUNDS
        );
        Assertions.assertEquals(999.0, ((Number) execCtx.getVariable("callerPreserved")).doubleValue(), 0.001);
        Assertions.assertEquals(0.0, ((Number) execCtx.getVariable("outSmall")).doubleValue(), 0.001);
        Assertions.assertEquals(12.0, ((Number) execCtx.getVariable("outNamed")).doubleValue(), 0.001);
        Assertions.assertEquals(10.0, ((Number) execCtx.getVariable("outNativePos")).doubleValue(), 0.001);
        Assertions.assertEquals(100.0, ((Number) execCtx.getVariable("outNativeNamed")).doubleValue(), 0.001);
        Assertions.assertNotEquals(Boolean.TRUE, execCtx.getVariable("afterBareReturnRan"));
        Assertions.assertNull(execCtx.getVariable("volume"), "Library parameter must not leak into caller locals");
    }

    @Test
    @DisplayName("Missing library calls and direct Java helper usage preserve safety contracts")
    public void testDirectHelperReuseAndMissingLibraryHandling() {
        ActionExecutor.register("noopAction", (CombatContext ctx, JsonObject params) -> {});

        // Same @HnsLibrary helper method can be called directly in pure Java without wrapping
        Assertions.assertEquals(12.0, AnnotatedCombatUtilsHelper.computeHeightBonus(6.0, 15.0), 0.001);
        Assertions.assertEquals(0.0, AnnotatedCombatUtilsHelper.computeHeightBonus(0.5, 15.0), 0.001);

        String missingCall = """
                combat_item {
                    local var survived = false
                    events {
                        onAttackHit {
                            optional unknownMod.ping(1)
                            survived = true
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(missingCall, "optional_missing.hns");
        Assertions.assertNotNull(parsed);
        ScriptExecutionContext ctx = new ScriptExecutionContext(null, null, null, null);
        Assertions.assertDoesNotThrow(() -> parsed.eventBlocks().get("onAttackHit").execute(ctx));
        Assertions.assertEquals(true, ctx.getVariable("survived"));
    }
}
