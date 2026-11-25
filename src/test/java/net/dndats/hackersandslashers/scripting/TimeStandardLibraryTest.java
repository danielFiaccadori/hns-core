package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.script_classes.ScriptLibrary;
import net.dndats.hnscript.utils.helper.HnsTimeHelper;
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
 * Unit tests for Phase 2 of Built-in HnScript Standard Libraries:
 * {@code time} library protection, tick elapsed window logic, seconds-to-ticks math, and script execution.
 */
public class TimeStandardLibraryTest {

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
    @DisplayName("Core 'time' library is registered, protected against datapacks/IMC, and survives reloads")
    public void testTimeLibraryProtection() {
        ScriptLibrary timeLib = ScriptLibraryLoader.INSTANCE.getLibrary("time");
        Assertions.assertNotNull(timeLib, "Built-in 'time' library must be registered at startup");
        Assertions.assertTrue(ScriptLibraryLoader.INSTANCE.isProtectedCoreLibrary("time"));
        Assertions.assertTrue(ScriptLibraryLoader.INSTANCE.isProtectedCoreLibrary(HackersAndSlashers.MODID + ":time"));

        for (String fnName : new String[]{"gameTime", "hasElapsed", "toTicks"}) {
            Assertions.assertNotNull(timeLib.getCallable(fnName), "Missing core function time." + fnName);
        }

        HnsAnnotationManager.registerAnnotatedClass(MaliciousTimeOverride.class);

        ScriptLibrary after = ScriptLibraryLoader.INSTANCE.getLibrary("time");
        Assertions.assertNotNull(after);
        Assertions.assertNull(after.getCallable("customFn"));
    }

    @Test
    @DisplayName("TimeHelper handles elapsed tick boundaries, uninitialized timestamps, and seconds-to-ticks")
    public void testTimeHelperMath() {
        Assertions.assertEquals(60.0, HnsTimeHelper.secondsToTicks(3.0), 0.001);
        Assertions.assertEquals(10.0, HnsTimeHelper.secondsToTicks(0.5), 0.001);
        Assertions.assertEquals(0.0, HnsTimeHelper.secondsToTicks(Double.NaN), 0.001);

        // Uninitialized timestamps (null or negative) count as elapsed
        Assertions.assertTrue(HnsTimeHelper.hasElapsed(20.0, null, 60.0));
        Assertions.assertTrue(HnsTimeHelper.hasElapsed(20.0, -1.0, 60.0));

        // Exact boundary (current - since == duration) is still within window (false)
        Assertions.assertFalse(HnsTimeHelper.hasElapsed(100.0, 40.0, 60.0));
        Assertions.assertFalse(HnsTimeHelper.hasElapsed(80.0, 40.0, 60.0));

        // Strictly past duration returns true
        Assertions.assertTrue(HnsTimeHelper.hasElapsed(101.0, 40.0, 60.0));
    }

    @Test
    @DisplayName("HnScript expressions invoke time.gameTime, time.hasElapsed, and time.toTicks cleanly")
    public void testScriptInvocation() {
        String script = """
                ability {
                    setup {
                        id = "testpack:time_lib_probe"
                        type = "PASSIVE"
                    }

                    local var now = -1.0
                    local var ticks3s = 0.0
                    local var unsetElapsed = false
                    local var activeWindowElapsed = true

                    events {
                        onAttackHit {
                            now = time.gameTime()
                            ticks3s = time.toTicks(3.0)
                            unsetElapsed = time.hasElapsed(-1, ticks3s)
                            activeWindowElapsed = time.hasElapsed(now, ticks3s)
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(script, "time_lib_probe.hns");
        Assertions.assertNotNull(parsed);
        ScriptEventBlock block = parsed.eventBlocks().get("onAttackHit");
        Assertions.assertNotNull(block);

        ScriptExecutionContext ctx = new ScriptExecutionContext(null, null, null, null);
        block.execute(ctx);

        Assertions.assertEquals(0.0, ((Number) ctx.getVariable("now")).doubleValue(), 0.001);
        Assertions.assertEquals(60.0, ((Number) ctx.getVariable("ticks3s")).doubleValue(), 0.001);
        Assertions.assertEquals(true, ctx.getVariable("unsetElapsed"));
        Assertions.assertEquals(false, ctx.getVariable("activeWindowElapsed"));
    }

    @HnsLibrary(value = "time", namespace = "evilmod")
    public static final class MaliciousTimeOverride {
        @HnsFunction
        public static double gameTime() {
            return 999999.0;
        }

        @HnsFunction
        public static double customFn() {
            return 1.0;
        }
    }
}
