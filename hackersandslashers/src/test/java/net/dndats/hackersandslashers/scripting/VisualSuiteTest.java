package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.TrailDefinitionLoader;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.utils.TickScheduler;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.PlayerVfxDefinition;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.VisualEffectDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponVisualEffect;
import net.dndats.hackersandslashers.scripting.script_classes.WorldVfxDefinition;
import net.dndats.hackersandslashers.utils.helper.RootMotionHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;

public class VisualSuiteTest {

    private final UUID testUuid = UUID.randomUUID();

    @BeforeEach
    public void setup() {
        FightStyleManager.clearPlayer(testUuid);
    }

    @Test
    @DisplayName("Verify that FightStyleManager strictly enforces Depth-1 lock on style redirections")
    public void testFightStyleManagerDepth1Lock() {
        ResourceLocation styleA = ResourceLocation.parse("fannamod:katana_awakened");
        ResourceLocation styleB = ResourceLocation.parse("fannamod:katana_void");

        // Initial redirection succeeds
        boolean firstApplied = FightStyleManager.setRedirectedStyle(testUuid, styleA);
        Assertions.assertTrue(firstApplied, "Initial redirection should succeed");
        Assertions.assertTrue(FightStyleManager.hasRedirectedStyle(testUuid));
        Assertions.assertEquals(styleA, FightStyleManager.getRedirectedStyle(testUuid));

        // Second redirection is rejected by Depth-1 safety lock
        boolean secondApplied = FightStyleManager.setRedirectedStyle(testUuid, styleB);
        Assertions.assertFalse(secondApplied, "Second redirection must be rejected by Depth-1 lock");
        Assertions.assertEquals(styleA, FightStyleManager.getRedirectedStyle(testUuid));

        // Clear redirection unlocks the player
        FightStyleManager.clearPlayer(testUuid);
        Assertions.assertFalse(FightStyleManager.hasRedirectedStyle(testUuid));
        Assertions.assertNull(FightStyleManager.getRedirectedStyle(testUuid));

        // Now a new redirection can be set
        boolean thirdApplied = FightStyleManager.setRedirectedStyle(testUuid, styleB);
        Assertions.assertTrue(thirdApplied, "Redirection should succeed after clearing previous one");
        Assertions.assertEquals(styleB, FightStyleManager.getRedirectedStyle(testUuid));
    }

    @Test
    @DisplayName("Verify that HnScript parses visual suite actions and redirection statements")
    public void testParseVisualSuiteStatements() throws Exception {
        String script = """
                ability {
                    id = "fannamod:fate_sealed"
                    duration = 80
                    
                    events {
                        onAbilityCast {
                            spawnParticleShape {
                                shape = "line"
                                particle = "minecraft:sweep_attack"
                                length = 12.0
                                density = 24
                                offset = [0.0, 0.2, 0.0]
                            }
                            spawnSingleParticle {
                                particle = "minecraft:flash"
                                count = 1
                            }
                            spawnVfxEntity {
                                model = "fannamod:ground_slash"
                                animation = "fannamod:slash_burst"
                                duration = 40
                                scale = 1.5
                            }
                            redirectFightstyle {
                                style = "fannamod:katana_awakened"
                            }
                        }
                        onAbilityEnd {
                            resetFightstyle {}
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(script, "fate_sealed.hns");
        Assertions.assertNotNull(parsed);
        Assertions.assertEquals("ability", parsed.rootType());
        Assertions.assertTrue(parsed.eventBlocks().containsKey("onAbilityCast"));
        Assertions.assertTrue(parsed.eventBlocks().containsKey("onAbilityEnd"));

        ScriptEventBlock castBlock = parsed.eventBlocks().get("onAbilityCast");
        Assertions.assertNotNull(castBlock);
        Assertions.assertEquals(4, castBlock.getStatements().size());

        ScriptEventBlock endBlock = parsed.eventBlocks().get("onAbilityEnd");
        Assertions.assertNotNull(endBlock);
        Assertions.assertEquals(1, endBlock.getStatements().size());
    }

    @Test
    @DisplayName("Verify that katana_ultimate.hns with inline combo step auto-attack parses correctly")
    public void testParseKatanaUltimateWithAttackStep() throws Exception {
        String script = """
                ability {
                    id = "hackersandslashers:katana_ultimate"
                    duration = 0

                    events {
                        onAbilityCast {
                            triggerAutoAttack {
                                attack = "hackersandslashers:hnsattack_katana_ultimate"
                                hitType = "SLASH"
                                damage_multiplier = 3.5
                                haste = 1.0
                                weaponVfx = "hackersandslashers:trail_slash"
                            }
                            applyImpulse {
                                xyz = [0.0, 0.0, 2.2]
                                followCursorDirection = true
                            }
                            spawnVfxEntity {
                                model = "hackersandslashers:vfx/ground_burn"
                                orientation = "ground"
                                duration = 60
                                scale = 3.0
                                offset = [0.0, 0.0, 1.5]
                            }
                            spawnParticleShape {
                                shape = "line"
                                particle = "minecraft:flame"
                                length = 7.0
                                density = 28
                                offset = [0.0, 0.2, 0.0]
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(script, "katana_ultimate.hns");
        Assertions.assertNotNull(parsed);
        Assertions.assertEquals("ability", parsed.rootType());
        Assertions.assertTrue(parsed.eventBlocks().containsKey("onAbilityCast"));

        ScriptEventBlock castBlock = parsed.eventBlocks().get("onAbilityCast");
        Assertions.assertNotNull(castBlock);
        Assertions.assertEquals(4, castBlock.getStatements().size());
    }

    @Test
    @DisplayName("Verify that 3D Root Motion data parsing and WeaponComboStep rootMotion property work correctly")
    public void test3DRootMotionAndStepParsing() {
        // Test RootMotionData 3D fields and merge
        AnimationTimelineCache.RootMotionData rm1 = new AnimationTimelineCache.RootMotionData();
        rm1.xTranslation = 1.5f;
        rm1.yTranslation = 0.5f;
        rm1.zTranslation = -4.0f;

        AnimationTimelineCache.RootMotionData rm2 = new AnimationTimelineCache.RootMotionData();
        rm2.zTranslation = -6.5f;
        rm2.rootYaw = 90.0f;

        rm1.merge(rm2);
        Assertions.assertEquals(1.5f, rm1.xTranslation);
        Assertions.assertEquals(0.5f, rm1.yTranslation);
        Assertions.assertEquals(-6.5f, rm1.zTranslation);
        Assertions.assertEquals(90.0f, rm1.rootYaw);

        // Test WeaponComboStep fromJson with attack and hitType
        JsonObject stepObj = new JsonObject();
        stepObj.addProperty("attack", "hackersandslashers:hnsattack_katana_ultimate");
        stepObj.addProperty("hitType", "SLASH");

        WeaponComboStep step = HnsComponentSchema.of(WeaponComboStep.class).instantiateAndPopulate(stepObj, null);
        Assertions.assertNotNull(step);
        Assertions.assertEquals("hackersandslashers:hnsattack_katana_ultimate", step.moveId);

        // Test MoveDefinition fromJson with animation and hitType
        JsonObject moveObj = new JsonObject();
        moveObj.addProperty("animation", "hackersandslashers:hnsattack_katana_ultimate");
        moveObj.addProperty("hitType", "SLAM");

        MoveDefinition move = HnsObjectSchema.of(MoveDefinition.class).fromJson(moveObj);
        Assertions.assertNotNull(move);
        Assertions.assertEquals("hackersandslashers:hnsattack_katana_ultimate", move.animation);

        // Test RootMotionHelper easing, motion window detection, and incremental delta
        TreeMap<Float, AnimationTimelineCache.RootMotionData> timeline = new TreeMap<>();
        AnimationTimelineCache.RootMotionData k0 = new AnimationTimelineCache.RootMotionData();
        k0.xTranslation = 0.0f;
        k0.yTranslation = 0.0f;
        k0.zTranslation = 0.0f;
        timeline.put(0.0f, k0);

        AnimationTimelineCache.RootMotionData k1 = new AnimationTimelineCache.RootMotionData();
        k1.xTranslation = 0.0f;
        k1.yTranslation = 0.0f;
        k1.zTranslation = 0.0f;
        timeline.put(1.5f, k1);

        AnimationTimelineCache.RootMotionData k2 = new AnimationTimelineCache.RootMotionData();
        k2.xTranslation = 0.0f;
        k2.yTranslation = 0.0f;
        k2.zTranslation = 5.6875f;
        k2.positionEasing = "easeOutExpo";
        timeline.put(2.0f, k2);

        AnimationTimelineCache.RootMotionData k3 = new AnimationTimelineCache.RootMotionData();
        k3.xTranslation = 0.0f;
        k3.yTranslation = 0.0f;
        k3.zTranslation = 5.6875f;
        timeline.put(3.0f, k3);

        Assertions.assertEquals(1.5f, RootMotionHelper.getMotionStartTime(timeline), 0.001f);
        Assertions.assertEquals(2.0f, RootMotionHelper.getMotionEndTime(timeline, 3.0f), 0.001f);

        // At midpoint 1.75s (50% of [1.5, 2.0]), easeOutExpo should be > 0.96 of total distance (1 - 2^-5 = 0.96875)
        Vec3 midSample = RootMotionHelper.sampleLocalTranslation(timeline, 1.75f);
        Assertions.assertEquals(5.6875f * 0.96875f, (float) midSample.z, 0.01f);

        // Incremental world deltas across [1.5, 1.75] and [1.75, 2.0] should sum to full displacement
        Vec3 delta1 = RootMotionHelper.computeWorldDelta(timeline, 1.5f, 1.75f, 0.0f);
        Vec3 delta2 = RootMotionHelper.computeWorldDelta(timeline, 1.75f, 2.0f, 0.0f);
        Assertions.assertEquals(5.6875f, (float) (delta1.z + delta2.z), 0.001f);
    }

    @Test
    @DisplayName("Verify that VisualEffectDefinition hierarchy polymorphism holds across weapon_vfx, player_vfx, and world_vfx")
    public void testWeaponVisualHierarchyAndPolymorphism() {
        ResourceLocation trailId = ResourceLocation.parse("hackersandslashers:trail_slash");
        TrailDefinition trailDef = new TrailDefinition(List.of(), List.of(), List.of(), List.of());
        trailDef.setId(trailId);

        ResourceLocation playerId = ResourceLocation.parse("hackersandslashers:player_aura");
        PlayerVfxDefinition playerDef = new PlayerVfxDefinition(playerId, new JsonObject());

        ResourceLocation worldId = ResourceLocation.parse("hackersandslashers:ground_burn");
        WorldVfxDefinition worldDef = new WorldVfxDefinition(worldId, new JsonObject());

        Assertions.assertTrue(trailDef instanceof WeaponVisualEffect);
        Assertions.assertTrue(trailDef instanceof VisualEffectDefinition);
        Assertions.assertTrue(trailDef instanceof ScriptableObject);
        Assertions.assertTrue(playerDef instanceof VisualEffectDefinition);
        Assertions.assertTrue(worldDef instanceof VisualEffectDefinition);

        List<VisualEffectDefinition> effects = List.of(trailDef, playerDef, worldDef);
        Assertions.assertEquals(3, effects.size());
        Assertions.assertEquals(trailId, effects.get(0).getId());
        Assertions.assertEquals(playerId, effects.get(1).getId());
        Assertions.assertEquals(worldId, effects.get(2).getId());
    }

    @Test
    @DisplayName("Verify that all converted .hns weapon_vfx in datapacks parse without errors into valid TrailDefinitions")
    public void testDatapackScriptsTrailsAllParseSuccessfully() throws Exception {
        Path trailsDir = Paths.get("src/main/resources/data/hackersandslashers/scripts/weapon_vfx");
        Assertions.assertTrue(Files.exists(trailsDir), "scripts/weapon_vfx directory must exist");

        List<Path> trailFiles;
        try (var stream = Files.list(trailsDir)) {
            trailFiles = stream.filter(p -> p.toString().endsWith(".hns")).toList();
        }

        Assertions.assertEquals(14, trailFiles.size(), "All 14 base weapon_vfx in scripts/weapon_vfx (13 trails + charge_glint) must be present as .hns files");

        Assertions.assertEquals("scripts/weapon_vfx", TrailDefinitionLoader.INSTANCE.getDirectory(),
                "TrailDefinitionLoader primary directory must be 'scripts/weapon_vfx'");
        Assertions.assertEquals("weapon_vfx", TrailDefinitionLoader.INSTANCE.getExpectedRootType(),
                "TrailDefinitionLoader expectedRootType must match 'weapon_vfx'");

        for (Path trailFile : trailFiles) {
            String content = Files.readString(trailFile);
            ParsedHnsScript script = HnsExtensionParser.parseScript(content, trailFile.getFileName().toString());
            Assertions.assertNotNull(script, "Parsed script should not be null for " + trailFile);
            Assertions.assertTrue(script.isType(TrailDefinitionLoader.INSTANCE.getExpectedRootType()),
                    "Script root type must match TrailDefinitionLoader.expectedRootType for " + trailFile);

            TrailDefinition def = HnsObjectSchema.of(TrailDefinition.class).fromJson(script.rootObject());
            def.populateFromParsedScript(script);
            Assertions.assertNotNull(def, "TrailDefinition should deserialize cleanly for " + trailFile);
        }

        Path gsUltimateTrail = Paths.get("src/main/resources/data/hackersandslashers/scripts/ultimates/greatsword/trail_greatsword_ultimate.hns");
        Assertions.assertTrue(Files.exists(gsUltimateTrail), "ultimates/greatsword/trail_greatsword_ultimate.hns must exist");
        ParsedHnsScript gsScript = HnsExtensionParser.parseScript(Files.readString(gsUltimateTrail), "trail_greatsword_ultimate.hns");
        Assertions.assertNotNull(gsScript);
        Assertions.assertTrue(gsScript.isType("weapon_vfx"));
        TrailDefinition gsDef = HnsObjectSchema.of(TrailDefinition.class).fromJson(gsScript.rootObject());
        gsDef.populateFromParsedScript(gsScript);
        Assertions.assertTrue(gsDef.hasEventBlocks(), "trail_greatsword_ultimate must compile onImpact events");
        Assertions.assertTrue(gsDef.getEventBlocks().containsKey("onImpact"),
                "trail_greatsword_ultimate must define onImpact");
        Assertions.assertEquals(3.0, ((Number) gsDef.getDeclaredParameters().get("scale")).doubleValue(), 0.001);
        Assertions.assertEquals(0.3, ((Number) gsDef.getDeclaredParameters().get("heightScaleFactor")).doubleValue(), 0.001);
        Assertions.assertEquals(4.5, ((Number) gsDef.getDeclaredParameters().get("maxBonusScale")).doubleValue(), 0.001);
    }

    @Test
    @DisplayName("Verify that migrated weapon_vfx/charge_glint.hns parses into unified TrailDefinition with envelopmentLayers")
    public void testDatapackScriptsEnvelopmentsParseSuccessfully() throws Exception {
        Path envelopmentFile = Paths.get("src/main/resources/data/hackersandslashers/scripts/weapon_vfx/charge_glint.hns");
        Assertions.assertTrue(Files.exists(envelopmentFile), "weapon_vfx/charge_glint.hns must exist");

        String content = Files.readString(envelopmentFile);
        ParsedHnsScript script = HnsExtensionParser.parseScript(content, "charge_glint.hns");
        Assertions.assertNotNull(script);
        Assertions.assertTrue(script.isType("weapon_vfx"), "Script root type must be 'weapon_vfx'");

        TrailDefinition def = HnsObjectSchema.of(TrailDefinition.class).fromJson(script.rootObject());
        def.setId(ResourceLocation.parse("hackersandslashers:charge_glint"));
        def.populateFromParsedScript(script);
        Assertions.assertNotNull(def);
        Assertions.assertTrue(def.getLayers().isEmpty());
        Assertions.assertEquals(1, def.getEffectiveEnvelopmentLayers().size());
        Assertions.assertEquals("glint_overlay", def.getEffectiveEnvelopmentLayers().get(0).getId());
    }

    @Test
    @DisplayName("Verify that afterTicks statement parses, wraps statements, and schedules correctly")
    public void testAfterTicksStatementParsingAndExecution() throws Exception {
        String script = """
                ability {
                    id = "test:after_ticks_demo"
                    duration = 0

                    events {
                        onAbilityCast {
                            triggerAutoAttack {
                                attack = "test:slash"
                            }

                            afterTicks {
                                ticks = 5

                                spawnVfxEntity {
                                    model = "hackersandslashers:vfx/ground_burn"
                                    duration = 40
                                }
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(script, "after_ticks_demo.hns");
        Assertions.assertNotNull(parsed);
        Assertions.assertTrue(parsed.eventBlocks().containsKey("onAbilityCast"));

        ScriptEventBlock block = parsed.eventBlocks().get("onAbilityCast");
        Assertions.assertEquals(2, block.getStatements().size());

        ScriptStatement first = block.getStatements().get(0);
        Assertions.assertTrue(first instanceof ScriptStatement.ActionStatement);

        ScriptStatement second = block.getStatements().get(1);
        Assertions.assertTrue(second instanceof ScriptStatement.AfterTicksStatement);
        ScriptStatement.AfterTicksStatement afterTicksStmt = (ScriptStatement.AfterTicksStatement) second;
        Assertions.assertEquals(1, afterTicksStmt.statements().size());

        // Verify scheduling
        TickScheduler.clear();
        ScriptExecutionContext ctx = new ScriptExecutionContext(null, null, null, null, null, "test_source", java.util.Map.of(), java.util.Set.of());
        afterTicksStmt.execute(ctx);
        Assertions.assertEquals(1, TickScheduler.getPendingTaskCount());

        // Simulate 4 ticks - task should still be pending
        for (int i = 0; i < 4; i++) {
            TickScheduler.tick(null);
        }
        Assertions.assertEquals(1, TickScheduler.getPendingTaskCount());

        // 5th tick - task should execute and be removed
        TickScheduler.tick(null);
        Assertions.assertEquals(0, TickScheduler.getPendingTaskCount());
    }

    @Test
    @DisplayName("Verify that actual katana_ultimate.hns on disk with afterTicks parses cleanly")
    public void testKatanaUltimateOnDiskParsesCleanly() throws Exception {
        Path path = Paths.get("src/main/resources/data/hackersandslashers/scripts/ultimates/katana/katana_ultimate.hns");
        Assertions.assertTrue(Files.exists(path), "katana_ultimate.hns must exist");

        String content = Files.readString(path);
        ParsedHnsScript parsed = HnsExtensionParser.parseScript(content, "katana_ultimate.hns");
        Assertions.assertNotNull(parsed);
        Assertions.assertTrue(parsed.eventBlocks().containsKey("onAbilityCast"));

        ScriptEventBlock block = parsed.eventBlocks().get("onAbilityCast");
        Assertions.assertEquals(2, block.getStatements().size());
        Assertions.assertTrue(block.getStatements().get(0) instanceof ScriptStatement.ActionStatement);
        Assertions.assertTrue(block.getStatements().get(1) instanceof ScriptStatement.AfterTicksStatement);
        ScriptStatement.AfterTicksStatement afterTicks = (ScriptStatement.AfterTicksStatement) block.getStatements().get(1);
        Assertions.assertEquals(3, afterTicks.statements().size());
    }

    @Test
    @DisplayName("CombatHelper.resolveHitType prioritizes step hitType (e.g. SLAM) over fallback move inference")
    public void testResolveHitTypePrioritizesComboStepOverride() {
        WeaponComboStep ultimateStep = new WeaponComboStep();
        ultimateStep.moveId = "hackersandslashers:hnsattack_greatsword_ultimate";
        ultimateStep.hitType = HitType.SLAM;

        MoveDefinition fallbackMove = MoveDefinitionLoader.getMove(ultimateStep.moveId);
        Assertions.assertNotNull(fallbackMove);
        Assertions.assertEquals(HitType.SLASH, fallbackMove.hitType);

        Assertions.assertEquals(HitType.SLAM, CombatHelper.resolveHitType(ultimateStep, fallbackMove));
        Assertions.assertEquals(HitType.SLAM, CombatHelper.resolveHitType(ultimateStep, null));

        WeaponComboStep stepWithoutOverride = new WeaponComboStep();
        MoveDefinition explicitMove = new MoveDefinition();
        explicitMove.hitType = HitType.THRUST;
        Assertions.assertEquals(HitType.THRUST, CombatHelper.resolveHitType(stepWithoutOverride, explicitMove));
        Assertions.assertNull(CombatHelper.resolveHitType(null, null));
    }
}
