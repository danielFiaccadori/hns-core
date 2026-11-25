package net.dndats.hnscript;

import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.api.SimpleHnsContext;
import net.dndats.hnscript.api.annotations.HnsAction;
import net.dndats.hnscript.api.annotations.HnsContext;
import net.dndats.hnscript.api.annotations.HnsFunction;
import net.dndats.hnscript.api.annotations.HnsLibrary;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.events.EventDomain;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.events.ScriptEventRegistry;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.execution.HnsEventDispatcher;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.loaders.EventEmitterLoader;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.registry.ScriptDomainRegistry;
import net.dndats.hnscript.scripting.script_classes.EventEmitterDefinition;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Verifies the standalone HnScript engine in {@code :hnscript} works without any host combat mod.
 */
public class HnScriptStandaloneEngineTest {

    @HnsLibrary("standalone_math")
    public static final class StandaloneMathLib {
        @HnsFunction
        public static double multiply(
                @HnsParam("a") double a,
                @HnsParam(value = "b", defaultDouble = 2.0) double b
        ) {
            return a * b;
        }
    }

    public static final class StandaloneActionHolder {
        static final AtomicReference<Double> CAPTURED = new AtomicReference<>();

        @HnsAction("standalonePing")
        public static void ping(
                @HnsParam(value = "power", defaultDouble = 1.0) double power,
                @HnsContext("bonus") double bonus
        ) {
            CAPTURED.set(power + bonus);
        }
    }

    @Test
    @DisplayName("Standalone :hnscript executes libraries, core entity/time builtins, and @HnsAction independently")
    public void testStandaloneEngineExecution() {
        StandaloneActionHolder.CAPTURED.set(null);
        HnsAnnotationManager.registerAnnotatedClass(StandaloneMathLib.class, StandaloneActionHolder.class);

        Assertions.assertNotNull(ScriptLibraryLoader.INSTANCE.getLibrary("entity"));
        Assertions.assertNotNull(ScriptLibraryLoader.INSTANCE.getLibrary("time"));
        Assertions.assertNull(ScriptDomainRegistry.canonicalizeRootType("library"));
        Assertions.assertTrue(ScriptDomainRegistry.getAllDescriptors().stream()
                .anyMatch(d -> "event_emitter".equals(d.canonicalRootType())));

        String emitterHns = """
                event_emitter {
                    setup {
                        id = "standalone:test_emitter"
                    }
                    local var ticks = 0.0
                    local var scaled = 0.0
                    events {
                        onCustomPing {
                            ticks = time.toTicks(2.5)
                            scaled = standalone_math.multiply(4.0, 3.0)
                            standalonePing {
                                power = 7.5
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(emitterHns, "standalone_emitter.hns");
        Assertions.assertNotNull(parsed);
        ScriptEventBlock block = parsed.eventBlocks().get("onCustomPing");
        Assertions.assertNotNull(block);

        HnsActionContext ctx = new SimpleHnsContext(null, null, null, null, Map.of("bonus", 2.5));
        ScriptExecutionContext execCtx = new ScriptExecutionContext(
                null, null, null, null, ctx, null, ctx.parameters(), parsed.staticVariables(), parsed.persistentVariables().keySet()
        );
        block.execute(execCtx);

        Assertions.assertEquals(50.0, ScriptExecutionContext.toDouble(execCtx.getVariable("ticks")), 0.001);
        Assertions.assertEquals(12.0, ScriptExecutionContext.toDouble(execCtx.getVariable("scaled")), 0.001);
        Assertions.assertEquals(10.0, StandaloneActionHolder.CAPTURED.get(), 0.001);

        ScriptSyncHelper.SyncBundle bundle = new ScriptSyncHelper.SyncBundle();
        byte[] compressed = ScriptSyncHelper.compressBundle(bundle);
        Assertions.assertNotNull(ScriptSyncHelper.decompressBundle(compressed));
    }

    @Test
    @DisplayName("Standalone HnsEventDispatcher executes event_emitter scripts and respects detected mod namespaces")
    public void testStandaloneEventDispatcherAndModNamespaceFallback() {
        StandaloneActionHolder.CAPTURED.set(null);
        HnsEventDispatcher.clearStandaloneCadences();
        HnsAnnotationManager.registerAnnotatedClass(StandaloneActionHolder.class);
        HnsAnnotationManager.registerLibraryClass(ScriptLibraryLoader.INSTANCE, StandaloneMathLib.class, "myaddon");

        Assertions.assertNotNull(ScriptLibraryLoader.INSTANCE.getLibrary("myaddon:standalone_math"));

        EventDomain pingDomain = ScriptEventRegistry.register("StandalonePing")
                .supports(EventPhase.HIT);

        String emitterHns = """
                event_emitter {
                    setup {
                        id = "myaddon:periodic_ping"
                    }
                    events {
                        on2StandalonePingHit {
                            standalonePing {
                                power = standalone_math.multiply(3.0, 2.0)
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(emitterHns, "periodic_ping.hns");
        Assertions.assertNotNull(parsed);
        EventEmitterDefinition emitter = EventEmitterDefinition.fromParsedScript(
                parsed, ResourceLocation.fromNamespaceAndPath("myaddon", "periodic_ping"));

        EventEmitterLoader.INSTANCE.replaceAll(Map.of(emitter.getId(), emitter));
        try {
            HnsActionContext ctx = new SimpleHnsContext(null, null, null, null, Map.of("bonus", 4.0));
            HnsEventDispatcher.dispatchEventEmitters(null, null, null, ctx, pingDomain, EventPhase.HIT);
            Assertions.assertNull(StandaloneActionHolder.CAPTURED.get(), "every 2 cadence must skip first trigger");

            HnsEventDispatcher.dispatchEventEmitters(null, null, null, ctx, pingDomain, EventPhase.HIT);
            Assertions.assertEquals(10.0, StandaloneActionHolder.CAPTURED.get(), 0.001);
        } finally {
            EventEmitterLoader.INSTANCE.replaceAll(Map.of());
            HnsEventDispatcher.clearStandaloneCadences();
        }
    }
}
