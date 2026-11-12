package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.utils.helper.RootMotionHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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

        // 1. Initial redirection succeeds
        boolean firstApplied = FightStyleManager.setRedirectedStyle(testUuid, styleA);
        Assertions.assertTrue(firstApplied, "Initial redirection should succeed");
        Assertions.assertTrue(FightStyleManager.hasRedirectedStyle(testUuid));
        Assertions.assertEquals(styleA, FightStyleManager.getRedirectedStyle(testUuid));

        // 2. Second redirection is rejected by Depth-1 safety lock
        boolean secondApplied = FightStyleManager.setRedirectedStyle(testUuid, styleB);
        Assertions.assertFalse(secondApplied, "Second redirection must be rejected by Depth-1 lock");
        Assertions.assertEquals(styleA, FightStyleManager.getRedirectedStyle(testUuid));

        // 3. Clear redirection unlocks the player
        FightStyleManager.clearPlayer(testUuid);
        Assertions.assertFalse(FightStyleManager.hasRedirectedStyle(testUuid));
        Assertions.assertNull(FightStyleManager.getRedirectedStyle(testUuid));

        // 4. Now a new redirection can be set
        boolean thirdApplied = FightStyleManager.setRedirectedStyle(testUuid, styleB);
        Assertions.assertTrue(thirdApplied, "Redirection should succeed after clearing previous one");
        Assertions.assertEquals(styleB, FightStyleManager.getRedirectedStyle(testUuid));
    }

    @Test
    @DisplayName("Verify that HnScript parses visual suite actions and redirection statements")
    public void testParseVisualSuiteStatements() throws Exception {
        String script = """
                ultimate {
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
                                damage = 20.0
                                radius = 4.0
                                pull = true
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
        Assertions.assertEquals("ultimate", parsed.rootType());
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
                ultimate {
                    id = "hackersandslashers:katana_ultimate"
                    duration = 0

                    events {
                        onAbilityCast {
                            triggerAutoAttack {
                                attack = "hackersandslashers:hnsattack_katana_ultimate"
                                hitType = "SLASH"
                                damage_multiplier = 3.5
                                haste = 1.0
                                trailParticle = "hackersandslashers:trail_slash"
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
                                damage = 25.0
                                radius = 3.5
                                knockback = 1.5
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
        Assertions.assertEquals("ultimate", parsed.rootType());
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

        // Test WeaponComboStep fromJson with rootMotion
        JsonObject stepObj = new JsonObject();
        stepObj.addProperty("attack", "hackersandslashers:hnsattack_katana_ultimate");
        stepObj.addProperty("rootMotion", true);

        WeaponComboStep step = WeaponComboStep.fromJson(stepObj);
        Assertions.assertNotNull(step);
        Assertions.assertEquals(Boolean.TRUE, step.isRootMotion);

        // Test MoveDefinition fromJson with rootMotion
        JsonObject moveObj = new JsonObject();
        moveObj.addProperty("animation", "hackersandslashers:hnsattack_katana_ultimate");
        moveObj.addProperty("rootMotion", true);

        MoveDefinition move = MoveDefinition.fromJson(moveObj);
        Assertions.assertNotNull(move);
        Assertions.assertTrue(move.isRootMotion);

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
}
