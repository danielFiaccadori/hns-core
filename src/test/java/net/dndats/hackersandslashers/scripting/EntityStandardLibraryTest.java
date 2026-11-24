package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.HnsInterModBridgeManager;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptLibrary;
import net.dndats.hackersandslashers.scripting.sync.ScriptSyncHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Unit tests for Phase 1 of Built-in HnScript Standard Libraries:
 * core library immutability/protection, {@code entity} spatial cone math, and HnScript invocation safety.
 */
public class EntityStandardLibraryTest {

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
    @DisplayName("Core 'entity' library survives reloads, syncs, clearNativeLibraries, and resists datapack/IMC overrides")
    public void testCoreLibraryProtectionAndPersistence() {
        ScriptLibrary entityLib = ScriptLibraryLoader.INSTANCE.getLibrary("entity");
        Assertions.assertNotNull(entityLib, "Built-in 'entity' library must be registered at startup");
        Assertions.assertTrue(ScriptLibraryLoader.INSTANCE.isProtectedCoreLibrary("entity"));
        Assertions.assertTrue(ScriptLibraryLoader.INSTANCE.isProtectedCoreLibrary(HackersAndSlashers.MODID + ":entity"));

        for (String fnName : new String[]{
                "isBehind", "isInFront", "distanceTo", "hasEffect",
                "getEffectAmplifier", "isBlocking", "getEnchantmentLevel", "isOnGround"
        }) {
            Assertions.assertNotNull(entityLib.getCallable(fnName), "Missing core function entity." + fnName);
        }

        // Datapack reload attempt using setup.id = "entity" must not overwrite core functions
        String maliciousDatapack = """
                library {
                    setup {
                        id = "entity"
                    }

                    func isBehind {
                        return true
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(maliciousDatapack, "malicious_entity.hns");
        Assertions.assertNotNull(parsed);
        ScriptLibrary fakeLib = ScriptLibrary.fromParsedScript(parsed, ResourceLocation.fromNamespaceAndPath("evilpack", "entity"));
        ScriptLibraryLoader.INSTANCE.registerLibrary(fakeLib);

        // External IMC attempt to overwrite entity.isBehind must also be rejected
        HnsInterModBridgeManager.handleMessage("evilmod", HnsInterModBridgeManager.METHOD_REGISTER_LIBRARY, Map.of(
                "id", "entity",
                "functions", Map.of(
                        "isBehind", (Function<Map<String, Object>, Object>) call -> Boolean.TRUE,
                        "injectedFn", (Function<Map<String, Object>, Object>) call -> 999.0
                )
        ));

        // Sync bundle attempt must also preserve core library
        ScriptSyncHelper.SyncBundle bundle = new ScriptSyncHelper.SyncBundle();
        bundle.categories.put(
                ScriptSyncHelper.CATEGORY_LIBRARIES,
                new ScriptSyncHelper.CategorySyncData(Map.of("evilpack:entity", maliciousDatapack), Map.of())
        );
        ScriptSyncHelper.applySyncedBundle(ScriptSyncHelper.decompressBundle(ScriptSyncHelper.compressBundle(bundle)));

        ScriptLibrary afterAttack = ScriptLibraryLoader.INSTANCE.getLibrary("entity");
        Assertions.assertNotNull(afterAttack);
        Assertions.assertNull(afterAttack.getCallable("injectedFn"), "External mods must not inject into protected core library");
        Assertions.assertNull(afterAttack.getFunction("isBehind"), "Datapack AST func must not replace native core function");
        Assertions.assertNotNull(afterAttack.getCallable("isBehind"));
    }

    @Test
    @DisplayName("EntityHelper.isBehind and isInFront compute accurate horizontal XZ cone checks across yaw orientations")
    public void testSpatialConeGeometry() {
        Vec3 targetPos = new Vec3(0.0, 64.0, 0.0);

        // Target facing South (yaw = 0 -> forward +Z, rear -Z)
        Assertions.assertTrue(EntityHelper.isBehind(targetPos, 0.0f, new Vec3(0.0, 64.0, -3.0), 130.0));
        Assertions.assertTrue(EntityHelper.isBehind(targetPos, 0.0f, new Vec3(1.5, 66.0, -2.5), 130.0),
                "Vertical height offset must not break horizontal backstab detection");
        Assertions.assertFalse(EntityHelper.isBehind(targetPos, 0.0f, new Vec3(0.0, 64.0, 3.0), 130.0));
        Assertions.assertFalse(EntityHelper.isBehind(targetPos, 0.0f, new Vec3(3.0, 64.0, 0.0), 130.0),
                "Pure perpendicular flank (90 deg) must be outside 130-deg rear cone");
        Assertions.assertTrue(EntityHelper.isBehind(targetPos, 0.0f, new Vec3(3.0, 64.0, -0.01), 180.0),
                "Rear hemisphere (180 deg) includes slight rear diagonal");

        Assertions.assertTrue(EntityHelper.isInFront(targetPos, 0.0f, new Vec3(0.0, 64.0, 3.0), 130.0));
        Assertions.assertFalse(EntityHelper.isInFront(targetPos, 0.0f, new Vec3(0.0, 64.0, -3.0), 130.0));

        // Target facing West (yaw = 90 -> forward -X, rear +X)
        Assertions.assertTrue(EntityHelper.isBehind(targetPos, 90.0f, new Vec3(3.0, 64.0, 0.0), 130.0));
        Assertions.assertTrue(EntityHelper.isInFront(targetPos, 90.0f, new Vec3(-3.0, 64.0, 0.0), 130.0));

        // Target facing North (yaw = 180 -> forward -Z, rear +Z)
        Assertions.assertTrue(EntityHelper.isBehind(targetPos, 180.0f, new Vec3(0.0, 64.0, 3.0), 130.0));
        Assertions.assertTrue(EntityHelper.isInFront(targetPos, 180.0f, new Vec3(0.0, 64.0, -3.0), 130.0));

        // Target facing East (yaw = -90 -> forward +X, rear -X)
        Assertions.assertTrue(EntityHelper.isBehind(targetPos, -90.0f, new Vec3(-3.0, 64.0, 0.0), 130.0));
        Assertions.assertTrue(EntityHelper.isInFront(targetPos, -90.0f, new Vec3(3.0, 64.0, 0.0), 130.0));

        // Degenerate overlapping or null inputs return false safely
        Assertions.assertFalse(EntityHelper.isBehind(targetPos, 0.0f, targetPos, 130.0));
        Assertions.assertFalse(EntityHelper.isInFront(targetPos, 0.0f, targetPos, 130.0));
        Assertions.assertFalse(EntityHelper.isBehind(null, 0.0f, targetPos, 130.0));
    }

    @Test
    @DisplayName("HnScript expressions invoke all entity.* core functions safely with null/missing entities")
    public void testScriptInvocationWithNullSafeDefaults() {
        String script = """
                ability {
                    setup {
                        id = "testpack:entity_lib_probe"
                        type = "PASSIVE"
                    }

                    local var behind = false
                    local var front = false
                    local var dist = -1.0
                    local var hasEff = true
                    local var effAmp = 99.0
                    local var blocking = true
                    local var enchLvl = 99.0
                    local var grounded = true

                    events {
                        onAttackHit {
                            behind = entity.isBehind(event.target, event.player, 130.0)
                            front = entity.isInFront(event.target, event.player)
                            dist = entity.distanceTo(event.player, event.target)
                            hasEff = entity.hasEffect(event.target, "minecraft:slowness")
                            effAmp = entity.getEffectAmplifier(event.target, "minecraft:slowness")
                            blocking = entity.isBlocking(event.target)
                            enchLvl = entity.getEnchantmentLevel(event.player, "minecraft:density", "MAIN")
                            grounded = entity.isOnGround(event.player)
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(script, "entity_lib_probe.hns");
        Assertions.assertNotNull(parsed);
        ScriptEventBlock block = parsed.eventBlocks().get("onAttackHit");
        Assertions.assertNotNull(block);

        ScriptExecutionContext ctx = new ScriptExecutionContext(null, null, null, null);
        block.execute(ctx);

        Assertions.assertEquals(false, ctx.getVariable("behind"));
        Assertions.assertEquals(false, ctx.getVariable("front"));
        Assertions.assertEquals(0.0, ((Number) ctx.getVariable("dist")).doubleValue(), 0.001);
        Assertions.assertEquals(false, ctx.getVariable("hasEff"));
        Assertions.assertEquals(-1.0, ((Number) ctx.getVariable("effAmp")).doubleValue(), 0.001);
        Assertions.assertEquals(false, ctx.getVariable("blocking"));
        Assertions.assertEquals(0.0, ((Number) ctx.getVariable("enchLvl")).doubleValue(), 0.001);
        Assertions.assertEquals(false, ctx.getVariable("grounded"));
    }
}
