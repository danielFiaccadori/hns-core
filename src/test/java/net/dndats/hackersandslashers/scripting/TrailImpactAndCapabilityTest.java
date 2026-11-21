package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.client.effects.vfx.BedrockVfxRenderHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.events.CombatEventTrigger;
import net.dndats.hackersandslashers.scripting.events.EventPhase;
import net.dndats.hackersandslashers.scripting.events.ScriptEventCapability;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.EnvelopmentDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hackersandslashers.scripting.script_classes.PassiveAbility;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptLibrary;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.UltimateAbility;
import net.dndats.hackersandslashers.utils.helper.CombatEventParser;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

public class TrailImpactAndCapabilityTest {

    @Test
    @DisplayName("ScriptableObject subclasses expose accurate ScriptEventCapability badges")
    public void testCapabilityBadges() {
        Assertions.assertEquals(ScriptEventCapability.NONE, new ScriptLibrary().getEventCapability());
        Assertions.assertEquals(ScriptEventCapability.NONE, new MobModifiersOverride().getEventCapability());
        Assertions.assertEquals(ScriptEventCapability.NONE, new EnvelopmentDefinition(null, List.of()).getEventCapability());

        TrailDefinition trail = new TrailDefinition(List.of(), List.of(), List.of(), List.of());
        Assertions.assertEquals(ScriptEventCapability.VISUAL_ONLY, trail.getEventCapability());

        Assertions.assertEquals(ScriptEventCapability.COMBAT_AND_VISUAL, new CombatItem().getEventCapability());
        Assertions.assertEquals(ScriptEventCapability.COMBAT_AND_VISUAL, new FightStyle().getEventCapability());
        Assertions.assertEquals(ScriptEventCapability.COMBAT_AND_VISUAL, new UltimateAbility().getEventCapability());
        Assertions.assertEquals(ScriptEventCapability.COMBAT_AND_VISUAL, new PassiveAbility().getEventCapability());
        Assertions.assertEquals(ScriptEventCapability.COMBAT_AND_VISUAL, new RuneDefinition().getEventCapability());
    }

    @Test
    @DisplayName("Parser rejects events inside NONE-capability objects (library, envelopment, mob_modifiers, vfx_channel)")
    public void testRejectsEventsInNoneCapabilityRoots() {
        String libWithEvents = """
                library {
                    setup { id = "badLib" }
                    events {
                        onImpact {
                            playSound { sound = "minecraft:entity.experience_orb.pickup" }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(libWithEvents, "bad_lib.hns"));

        String envelopmentWithEvents = """
                envelopment {
                    setup { layers = [] }
                    events {
                        onImpact {
                            playSound { sound = "minecraft:entity.experience_orb.pickup" }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(envelopmentWithEvents, "bad_envelopment.hns"));

        String mobModWithEvents = """
                mob_modifiers {
                    priority = 1
                    events {
                        onHit {
                            playSound { sound = "minecraft:entity.experience_orb.pickup" }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(mobModWithEvents, "bad_mob_mod.hns"));

        String channelWithEvents = """
                animatableChannel {
                    setup { id = "hackersandslashers:bad_channel" }
                    events {
                        onImpact {
                            playSound { sound = "minecraft:entity.experience_orb.pickup" }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(channelWithEvents, "bad_channel.hns"));
    }

    @Test
    @DisplayName("Trail VISUAL_ONLY capability permits onImpact visual actions and rejects gameplay events/actions")
    public void testTrailVisualOnlyRestrictionsAndCompilation() throws Exception {
        String validTrail = """
                weapon_vfx {
                    setup {
                        layers = [
                            {
                                width = 0.5
                                color = "#FFFFFF"
                            }
                        ]
                    }
                    events {
                        onImpact {
                            if event.impactType == "terrain" {
                                spawnVfxEntity {
                                    model = "hackersandslashers:vfx/ground_burn"
                                    position = event.hitPos
                                    duration = 40
                                    audience = "all"
                                }
                                cameraShake for self {
                                    duration = 8
                                    intensity = 1.5
                                }
                            }
                            if event.impactType == "entity" {
                                spawnSingleParticle {
                                    particle = "minecraft:crit"
                                    position = event.tipPos
                                    count = 3
                                    audience = "all"
                                }
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(validTrail, "test_weapon_vfx.hns");
        Assertions.assertEquals("weapon_vfx", parsed.rootType());
        Assertions.assertTrue(parsed.eventBlocks().containsKey("onImpact"));

        TrailDefinition trail = TrailDefinition.fromJson(parsed.rootObject());
        trail.populateFromParsedScript(parsed);
        Assertions.assertTrue(trail.hasEventBlocks());
        Assertions.assertNotNull(trail.getEventBlocks().get("onImpact"));

        String trailWithCombatEvent = """
                weapon_vfx {
                    setup { layers = [] }
                    events {
                        onAttackHit {
                            spawnParticle { particle = "minecraft:crit" }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(trailWithCombatEvent, "combat_event_in_weapon_vfx.hns"));

        String trailWithGameplayAction = """
                weapon_vfx {
                    setup { layers = [] }
                    events {
                        onImpact {
                            heal { amount = 4.0 }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(trailWithGameplayAction, "gameplay_action_in_trail.hns"));
    }

    @Test
    @DisplayName("CombatEventRegistry.IMPACT validates schemas, aliases, and action registry includes cameraShake")
    public void testImpactRegistrySchemaAndCameraShakeAction() throws Exception {
        CombatEventTrigger impactTrigger = CombatEventParser.parse("onImpact");
        Assertions.assertNotNull(impactTrigger);
        Assertions.assertEquals(CombatEventRegistry.IMPACT, impactTrigger.domain());
        Assertions.assertEquals(EventPhase.INSTANT, impactTrigger.phase());
        Assertions.assertTrue(impactTrigger.domain().isVisualEvent());

        CombatEventTrigger aliasTrigger = CombatEventParser.parse("onTrailImpact");
        Assertions.assertNotNull(aliasTrigger);
        Assertions.assertEquals(CombatEventRegistry.IMPACT, aliasTrigger.domain());

        Assertions.assertTrue(ActionExecutor.isRegistered("cameraShake"));
        Assertions.assertTrue(ActionExecutor.supportsAudience("cameraShake"));
        Assertions.assertTrue(ActionExecutor.isVisualSafeAction("cameraShake"));
        Assertions.assertFalse(ActionExecutor.isVisualSafeAction("heal"));

        String unknownEventParam = """
                ultimate {
                    setup { id = "hackersandslashers:bad_ult" }
                    events {
                        onImpact {
                            if event.doesNotExist == true {
                                cameraShake { duration = 5, intensity = 1.0 }
                            }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(unknownEventParam, "unknown_impact_param.hns"));

        String ultimateWithOnImpact = """
                ultimate {
                    setup {
                        id = "hackersandslashers:slam_ult"
                        durationTicks = 40
                    }
                    events {
                        onImpact {
                            if event.impactType == "terrain" {
                                spawnVfxEntity {
                                    model = "hackersandslashers:vfx/ground_burn"
                                    position = event.hitPos
                                    audience = "all"
                                }
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsedUlt = HnsExtensionParser.parseScript(ultimateWithOnImpact, "slam_ult.hns");
        ScriptEventBlock impactBlock = parsedUlt.eventBlocks().get("onImpact");
        Assertions.assertNotNull(impactBlock);

        ScriptStatement.IfStatement ifStmt = (ScriptStatement.IfStatement) impactBlock.getStatements().get(0);
        ScriptStatement.ActionStatement spawnStmt = (ScriptStatement.ActionStatement) ifStmt.thenBranch().get(0);
        ScriptExecutionContext execCtx = new ScriptExecutionContext(
                null, null, null, null, null, "test",
                Map.of("impactType", "terrain", "hitPos", List.of(1.5, 64.0, -3.25)),
                Map.of(), java.util.Set.of()
        );
        JsonObject evaluatedParams = new JsonObject();
        spawnStmt.parameters().forEach((k, expr) -> {
            JsonElement el = ScriptStatement.ActionStatement.toJsonElement(expr.evaluate(execCtx));
            if (el != null && !el.isJsonNull()) {
                evaluatedParams.add(k, el);
            }
        });
        Assertions.assertTrue(evaluatedParams.has("position"));
        JsonArray posArr = evaluatedParams.getAsJsonArray("position");
        Assertions.assertEquals(1.5, posArr.get(0).getAsDouble(), 1e-6);
        Assertions.assertEquals(64.0, posArr.get(1).getAsDouble(), 1e-6);
        Assertions.assertEquals(-3.25, posArr.get(2).getAsDouble(), 1e-6);
    }

    @Test
    @DisplayName("BedrockVfxRenderHelper identifies .geo.json assets and spawnVfxEntity parses 3D model params")
    public void testWorldGeoVfxPathDetectionAndScriptParams() throws Exception {
        Assertions.assertTrue(BedrockVfxRenderHelper.isGeoModelPath("hackersandslashers:vfx/impact_spike.geo.json"));
        Assertions.assertTrue(BedrockVfxRenderHelper.isGeoModelPath("data/hackersandslashers/ultimates/spike.GEO.JSON"));
        Assertions.assertFalse(BedrockVfxRenderHelper.isGeoModelPath("hackersandslashers:vfx/ground_burn"));
        Assertions.assertFalse(BedrockVfxRenderHelper.isGeoModelPath(null));

        Assertions.assertEquals(
                "hackersandslashers:vfx/impact_spike.png",
                BedrockVfxRenderHelper.deriveSiblingPath("hackersandslashers:vfx/impact_spike.geo.json", ".png")
        );

        String geoWorldVfxScript = """
                ultimate {
                    setup {
                        id = "hackersandslashers:greatsword_spike"
                        durationTicks = 40
                    }
                    events {
                        onImpact {
                            if event.impactType == "terrain" {
                                spawnVfxEntity for all {
                                    model = "hackersandslashers:ultimates/impact_spike.geo.json"
                                    texture = "hackersandslashers:ultimates/impact_spike.png"
                                    animation = "hackersandslashers:ultimates/impact_spike.animation.json"
                                    animationName = "erupt"
                                    animSpeed = 1.25
                                    rootBone = "spike_root"
                                    position = event.hitPos
                                    duration = 30
                                }
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionParser.parseScript(geoWorldVfxScript, "greatsword_spike.hns");
        ScriptEventBlock impactBlock = parsed.eventBlocks().get("onImpact");
        Assertions.assertNotNull(impactBlock);

        ScriptStatement.IfStatement ifStmt = (ScriptStatement.IfStatement) impactBlock.getStatements().get(0);
        ScriptStatement.ActionStatement spawnStmt = (ScriptStatement.ActionStatement) ifStmt.thenBranch().get(0);
        ScriptExecutionContext execCtx = new ScriptExecutionContext(
                null, null, null, null, null, "test",
                Map.of("impactType", "terrain", "hitPos", List.of(0.0, 70.0, 0.0)),
                Map.of(), java.util.Set.of()
        );
        JsonObject params = new JsonObject();
        spawnStmt.parameters().forEach((k, expr) -> {
            JsonElement el = ScriptStatement.ActionStatement.toJsonElement(expr.evaluate(execCtx));
            if (el != null && !el.isJsonNull()) {
                params.add(k, el);
            }
        });
        Assertions.assertEquals("hackersandslashers:ultimates/impact_spike.geo.json", params.get("model").getAsString());
        Assertions.assertEquals("erupt", params.get("animationName").getAsString());
        Assertions.assertEquals(1.25f, params.get("animSpeed").getAsFloat(), 1e-6f);
        Assertions.assertEquals("spike_root", params.get("rootBone").getAsString());
    }
}

