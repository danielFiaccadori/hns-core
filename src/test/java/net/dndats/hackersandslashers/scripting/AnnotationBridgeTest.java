package net.dndats.hackersandslashers.scripting;

import net.dndats.hnscript.api.events.HnsScriptingRegisterEvent;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hnscript.scripting.script_classes.ScriptLibrary;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.dndats.hnscript.api.annotations.HnsAction;
import net.dndats.hnscript.api.annotations.HnsContext;
import net.dndats.hnscript.api.annotations.HnsFunction;
import net.dndats.hnscript.api.annotations.HnsLibrary;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.dndats.hnscript.api.annotations.HnsResource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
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

/**
 * Tests for Phase 2 of HnScript modularization:
 * Declarative {@link HnsLibrary}, {@link HnsFunction}, {@link HnsAction}, {@link HnsParam},
 * {@link HnsContext}, {@link HnsResource} binding, core protection, and reload survival.
 */
public class AnnotationBridgeTest {

    private Map<ResourceLocation, ScriptLibrary> savedLibraries;
    private Map<ResourceLocation, Ability> savedAbilities;
    private final List<ResourceLocation> tempResourceIds = new ArrayList<>();

    @BeforeEach
    public void saveState() {
        this.savedLibraries = new HashMap<>(ScriptLibraryLoader.INSTANCE.getAllLibraries());
        this.savedAbilities = new HashMap<>(AbilityLoader.INSTANCE.getAllAbilities());
        ScriptLibraryLoader.INSTANCE.clearNativeLibraries();
        ScriptLibraryLoader.INSTANCE.replaceAll(Map.of());
    }

    @AfterEach
    public void restoreState() {
        for (ResourceLocation id : this.tempResourceIds) {
            CombatResourceRegistry.unregisterNativeProvider(id);
        }
        this.tempResourceIds.clear();
        ScriptLibraryLoader.INSTANCE.clearNativeLibraries();
        ScriptLibraryLoader.INSTANCE.replaceAll(this.savedLibraries);
        AbilityLoader.INSTANCE.abilities.clear();
        AbilityLoader.INSTANCE.abilities.putAll(this.savedAbilities);
    }

    @HnsLibrary(value = "anno_math", namespace = "externalmod")
    public static final class SampleMathLibrary {

        @HnsFunction
        public static double scale(
                @HnsParam("value") double value,
                @HnsParam(value = "factor", aliases = {"mult"}, defaultDouble = 2.0) double factor
        ) {
            return value * factor;
        }

        @HnsFunction("greet")
        public static String buildGreeting(
                @HnsParam(value = "name", defaultString = "Adventurer") String name,
                @HnsParam(value = "loud", defaultBoolean = false) boolean loud
        ) {
            String msg = "Hello, " + name + "!";
            return loud ? msg.toUpperCase() : msg;
        }

        @HnsFunction
        public static double pickLevelAndContext(
                @HnsParam(value = "level", defaultInt = 3) int level,
                @HnsContext("level") Object worldLevel,
                @HnsContext("customSlot") double bonus
        ) {
            return level + bonus + (worldLevel == null ? 0.0 : 100.0);
        }
    }

    @HnsLibrary(value = "requires_missing_mod", requiredMod = "definitely_not_loaded_mod_xyz")
    public static final class ConditionalModLibrary {
        @HnsFunction
        public static double ping() {
            return 1.0;
        }
    }

    public static final class SampleActions {
        static final AtomicReference<Map<String, Object>> CAPTURED = new AtomicReference<>();

        @HnsAction(value = "annoBurst", supportsAudience = true, visualSafe = true)
        public static void executeBurst(
                @HnsParam(value = "power", aliases = {"strength"}, defaultDouble = 5.0) double power,
                @HnsParam(value = "label", defaultString = "defaultTag") String label,
                @HnsContext("weapon") Object weapon,
                @HnsContext("subject") Entity subject
        ) {
            Map<String, Object> record = new HashMap<>();
            record.put("power", power);
            record.put("label", label);
            record.put("weapon", weapon);
            record.put("subject", subject);
            CAPTURED.set(record);
        }
    }

    @HnsResource
    public static final class SampleAnnotatedResource implements ICombatResourceProvider {
        @Override
        public ResourceLocation getId() {
            return ResourceLocation.fromNamespaceAndPath("annomod", "spirit");
        }

        @Override
        public List<String> getAliases() {
            return List.of("spirit");
        }

        @Override
        public double getCurrent(LivingEntity entity) {
            return 0.0;
        }

        @Override
        public double getMax(LivingEntity entity) {
            return 150.0;
        }

        @Override
        public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
            return false;
        }

        @Override
        public double restore(LivingEntity entity, double amount) {
            return 0.0;
        }

        @Override
        public void set(LivingEntity entity, double value) {
        }
    }

    @Test
    @DisplayName("@HnsLibrary binds functions, parameter aliases, defaults, and survives datapack sync")
    public void testAnnotatedLibraryAndReloadSurvival() {
        HnsAnnotationManager.registerAnnotatedClass(SampleMathLibrary.class, ConditionalModLibrary.class);

        // Conditional library requiring unloaded mod must be skipped
        Assertions.assertNull(ScriptLibraryLoader.INSTANCE.getLibrary("requires_missing_mod"));

        String weaponHns = """
                combat_item {
                    local var a = 0.0
                    local var b = 0.0
                    local var c = ""
                    local var d = 0.0
                    events {
                        onAttackHit {
                            a = anno_math.scale(10)
                            b = anno_math.scale {
                                value = 10
                                mult = 3.5
                            }
                            c = anno_math.greet("Hero", true)
                            d = anno_math.pickLevelAndContext()
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(weaponHns, "anno_math_test.hns");
        Assertions.assertNotNull(parsed);

        ScriptEventBlock block = parsed.eventBlocks().values().iterator().next();
        CombatContext combatCtx = new CombatContext(null, null, null, null, null, Map.of("customSlot", 4.5));
        ScriptExecutionContext execCtx = new ScriptExecutionContext(combatCtx);
        block.execute(execCtx);

        Assertions.assertEquals(20.0, ScriptExecutionContext.toDouble(execCtx.getVariable("a")), 0.001);
        Assertions.assertEquals(35.0, ScriptExecutionContext.toDouble(execCtx.getVariable("b")), 0.001);
        Assertions.assertEquals("HELLO, HERO!", execCtx.getVariable("c"));
        // Default level=3 + context bonus=4.5 (not poisoned by worldLevel=null!)
        Assertions.assertEquals(7.5, ScriptExecutionContext.toDouble(execCtx.getVariable("d")), 0.001);

        // Native libraries survive datapack reload & compressed sync bundles
        ScriptSyncHelper.SyncBundle emptyBundle = new ScriptSyncHelper.SyncBundle();
        ScriptSyncHelper.applySyncedBundle(ScriptSyncHelper.decompressBundle(ScriptSyncHelper.compressBundle(emptyBundle)));
        Assertions.assertNotNull(ScriptLibraryLoader.INSTANCE.getLibrary("externalmod:anno_math"));
        Assertions.assertNotNull(ScriptLibraryLoader.INSTANCE.getLibrary("anno_math"));
    }

    @Test
    @DisplayName("@HnsAction binds metadata, aliases, defaults, and @HnsContext without lambdas")
    public void testAnnotatedActionBinding() {
        SampleActions.CAPTURED.set(null);
        HnsAnnotationManager.registerAnnotatedClass(SampleActions.class);

        Assertions.assertTrue(ActionExecutor.isRegistered("annoBurst"));
        Assertions.assertTrue(ActionExecutor.supportsAudience("annoBurst"));
        Assertions.assertTrue(ActionExecutor.isVisualSafeAction("annoBurst"));

        ActionExecutor.executeAction(new CombatContext(null, null), "annoBurst", ActionParams.of(Map.of("strength", 12.5)));
        Map<String, Object> captured = SampleActions.CAPTURED.get();
        Assertions.assertNotNull(captured);
        Assertions.assertEquals(12.5, (Double) captured.get("power"), 0.001);
        Assertions.assertEquals("defaultTag", captured.get("label"));
    }

    @Test
    @DisplayName("@HnsResource registers ICombatResourceProvider automatically")
    public void testAnnotatedResourceProvider() {
        ResourceLocation spiritId = ResourceLocation.fromNamespaceAndPath("annomod", "spirit");
        this.tempResourceIds.add(spiritId);

        HnsAnnotationManager.registerAnnotatedClass(SampleAnnotatedResource.class);

        Assertions.assertEquals(spiritId, CombatResourceRegistry.resolveResourceId("spirit"));
        CombatResourceRegistry.ResolvedTarget resolved = CombatResourceRegistry.resolveFirstAvailable("spirit");
        Assertions.assertNotNull(resolved);
        Assertions.assertEquals(150.0, resolved.provider().getMax(null), 0.001);
        Assertions.assertEquals(0.0, CombatResourceHelper.getMax(null, "spirit"), 0.001);
    }

    @Test
    @DisplayName("HnsScriptingRegisterEvent programmatic bridge remains compatible")
    public void testTypedRegistrationEvent() {
        HnsScriptingRegisterEvent event = new HnsScriptingRegisterEvent();
        event.registerLibraryFunction("typedlib", null, "triple", List.of("n"),
                args -> ScriptExecutionContext.toDouble(args.get("n")) * 3.0);

        Assertions.assertNotNull(ScriptLibraryLoader.INSTANCE.getLibrary("typedlib"));
    }
}
