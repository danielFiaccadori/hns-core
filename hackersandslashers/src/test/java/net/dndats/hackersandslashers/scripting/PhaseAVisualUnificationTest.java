package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hnscript.exception.HnsParseException;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hackersandslashers.scripting.loaders.PlayerVfxLoader;
import net.dndats.hackersandslashers.scripting.loaders.TrailDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.WorldVfxLoader;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.PlayerVfxDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.VisualEffectDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WorldVfxDefinition;
import net.dndats.hackersandslashers.utils.helper.VfxDefinitionHelper;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

/**
 * Tests covering Phase A tripartite VFX architecture:
 * unified {@code weapon_vfx} (trails + envelopments), {@code player_vfx}, {@code world_vfx},
 * {@code param var} overrides, and strict {@code CLIENT_SIDE} safety enforcement.
 */
public class PhaseAVisualUnificationTest {

    private Map<ResourceLocation, TrailDefinition> savedWeaponVfx;
    private Map<ResourceLocation, PlayerVfxDefinition> savedPlayerVfx;
    private Map<ResourceLocation, WorldVfxDefinition> savedWorldVfx;

    @BeforeEach
    public void snapshotLoaders() {
        savedWeaponVfx = new HashMap<>(TrailDefinitionLoader.INSTANCE.trails);
        savedPlayerVfx = new HashMap<>(PlayerVfxLoader.INSTANCE.playerVfx);
        savedWorldVfx = new HashMap<>(WorldVfxLoader.INSTANCE.worldVfx);
    }

    @AfterEach
    public void restoreLoaders() {
        TrailDefinitionLoader.INSTANCE.trails.clear();
        TrailDefinitionLoader.INSTANCE.trails.putAll(savedWeaponVfx);
        PlayerVfxLoader.INSTANCE.playerVfx.clear();
        PlayerVfxLoader.INSTANCE.playerVfx.putAll(savedPlayerVfx);
        WorldVfxLoader.INSTANCE.worldVfx.clear();
        WorldVfxLoader.INSTANCE.worldVfx.putAll(savedWorldVfx);
    }

    @Test
    @DisplayName("Legacy envelopment root keyword is rejected after migration to unified weapon_vfx")
    public void testLegacyEnvelopmentRootTypeRemoved() {
        String legacyEnv = """
                envelopment {
                    setup { layers = [] }
                }
                """;
        Assertions.assertThrows(HnsParseException.class,
                () -> HnsExtensionParser.parseScript(legacyEnv, "legacy_env.hns"));
    }

    @Test
    @DisplayName("Unified weapon_vfx parses simultaneous ribbon layers and envelopmentLayers")
    public void testUnifiedWeaponVfxCombinedLayersAndFallback() throws Exception {
        String combinedHns = """
                weapon_vfx {
                    setup {
                        param var intensity = 0.75
                        layers = [
                            {
                                id = "flame_ribbon"
                                texture = "testpack:textures/vfx/flame_trail.png"
                            }
                        ]
                        envelopmentLayers = [
                            {
                                id = "flame_coat"
                                texture = "testpack:textures/vfx/flame_coat.png"
                            }
                        ]
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionParser.parseScript(combinedHns, "flame_vfx.hns");
        Assertions.assertTrue(parsed.isType("weapon_vfx"));

        TrailDefinition def = HnsObjectSchema.of(TrailDefinition.class).fromJson(parsed.rootObject());
        ResourceLocation id = ResourceLocation.parse("testpack:flame_vfx");
        def.setId(id);
        def.populateFromParsedScript(parsed);

        Assertions.assertEquals(1, def.getLayers().size());
        Assertions.assertEquals(1, def.getEnvelopmentLayers().size());
        Assertions.assertEquals("flame_coat", def.getEffectiveEnvelopmentLayers().get(0).getId());
        Assertions.assertEquals(0.75, ((Number) def.getDeclaredParameters().get("intensity")).doubleValue(), 0.001);

        // Zero hardcoded VFX fallback when trails map is empty
        TrailDefinitionLoader.INSTANCE.trails.clear();
        Assertions.assertNull(TrailDefinitionLoader.INSTANCE.getTrail(ResourceLocation.parse("hackersandslashers:charge_glint")));
    }

    @Test
    @DisplayName("player_vfx parses single/multi-layer definitions and VfxDefinitionHelper merges param var overrides")
    public void testPlayerVfxDefinitionAndParamOverrides() throws Exception {
        String playerVfxHns = """
                player_vfx {
                    setup {
                        param var scale = 1.25
                        param var duration = 35
                        model = "testpack:vfx/aura_ring"
                        texture = "testpack:textures/vfx/aura_ring.png"
                        rootBone = "torso"
                        firstPerson = false
                        layers = [
                            {
                                model = "testpack:vfx/aura_ring"
                                offset = [0.0, 0.5, 0.0]
                            },
                            {
                                model = "testpack:vfx/aura_sparkles"
                                animSpeed = 1.5
                            }
                        ]
                    }
                    events {
                        onImpact {
                            playSound { sound = "minecraft:entity.blaze.shoot" }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(playerVfxHns, "aura_vfx.hns");
        Assertions.assertTrue(parsed.isType("player_vfx"));
        Assertions.assertEquals(ScriptEventCapability.CLIENT_SIDE, ScriptEventCapability.forRootType(parsed.rootType()));

        ResourceLocation id = ResourceLocation.parse("testpack:aura_vfx");
        PlayerVfxDefinition def = HnsObjectSchema.of(PlayerVfxDefinition.class).fromJson(parsed.rootObject(), id);
        def.setId(id);
        def.populateFromParsedScript(parsed);
        PlayerVfxLoader.INSTANCE.playerVfx.put(id, def);

        Assertions.assertInstanceOf(VisualEffectDefinition.class, def);
        Assertions.assertEquals(ScriptEventCapability.CLIENT_SIDE, def.getEventCapability());
        Assertions.assertTrue(def.hasEventBlocks());

        JsonObject callerParams = new JsonObject();
        callerParams.addProperty("vfx", "testpack:aura_vfx");
        callerParams.addProperty("duration", 60);
        callerParams.addProperty("firstPerson", true);

        JsonObject resolved = VfxDefinitionHelper.resolvePlayerVfxParams(callerParams);
        Assertions.assertNotNull(resolved);
        Assertions.assertEquals("testpack:vfx/aura_ring", resolved.get("model").getAsString());
        Assertions.assertEquals("torso", resolved.get("rootBone").getAsString());
        Assertions.assertEquals(1.25, resolved.get("scale").getAsDouble(), 0.001);
        Assertions.assertEquals(60, resolved.get("duration").getAsInt());
        Assertions.assertTrue(resolved.get("firstPerson").getAsBoolean());
        JsonArray layers = resolved.getAsJsonArray("layers");
        Assertions.assertEquals(2, layers.size());
    }

    @Test
    @DisplayName("world_vfx parses reusable definitions, supports param overrides, and registers canonical visual actions")
    public void testWorldVfxDefinitionAndActionAliases() throws Exception {
        String worldVfxHns = """
                world_vfx {
                    setup {
                        param var scale = 2.0
                        model = "testpack:vfx/ground_crater"
                        animation = "testpack:animations/vfx/ground_crater.animation.json"
                        orientation = "ground"
                        duration = 50
                        snapToGround = true
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(worldVfxHns, "ground_crater.hns");
        Assertions.assertTrue(parsed.isType("world_vfx"));

        ResourceLocation id = ResourceLocation.parse("testpack:ground_crater");
        WorldVfxDefinition def = HnsObjectSchema.of(WorldVfxDefinition.class).fromJson(parsed.rootObject(), id);
        def.setId(id);
        def.populateFromParsedScript(parsed);
        WorldVfxLoader.INSTANCE.worldVfx.put(id, def);

        JsonObject caller = new JsonObject();
        caller.addProperty("vfx", "testpack:ground_crater");
        caller.addProperty("scale", 3.5);
        caller.addProperty("pitch", 15.0);

        JsonObject merged = VfxDefinitionHelper.resolveWorldVfxParams(caller);
        Assertions.assertNotNull(merged);
        Assertions.assertEquals("testpack:vfx/ground_crater", merged.get("model").getAsString());
        Assertions.assertEquals("ground", merged.get("orientation").getAsString());
        Assertions.assertEquals(50, merged.get("duration").getAsInt());
        Assertions.assertEquals(3.5, merged.get("scale").getAsDouble(), 0.001);
        Assertions.assertEquals(15.0, merged.get("pitch").getAsDouble(), 0.001);

        Assertions.assertTrue(ActionExecutor.isRegistered("spawnVfxEntity"));
        Assertions.assertTrue(ActionExecutor.isVisualSafeAction("spawnVfxEntity"));
        Assertions.assertTrue(ActionExecutor.supportsAudience("spawnVfxEntity"));
        Assertions.assertTrue(ActionExecutor.isRegistered("applyEnvelopment"));
        Assertions.assertTrue(ActionExecutor.isVisualSafeAction("applyEnvelopment"));
        Assertions.assertFalse(ActionExecutor.isRegistered("spawnWorldVfx"));
        Assertions.assertFalse(ActionExecutor.isRegistered("applyWeaponVfx"));
    }

    @Test
    @DisplayName("player_vfx and world_vfx reject combat-mutating actions under CLIENT_SIDE enforcement")
    public void testVisualOnlyRejectsCombatActionsInPlayerAndWorldVfx() {
        String unsafePlayerVfx = """
                player_vfx {
                    setup { model = "testpack:vfx/bad" }
                    events {
                        onImpact {
                            dealDamage { amount = 5.0 }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsParseException.class,
                () -> HnsExtensionParser.parseScript(unsafePlayerVfx, "unsafe_player_vfx.hns"));

        String unsafeWorldVfx = """
                world_vfx {
                    setup { model = "testpack:vfx/bad" }
                    events {
                        onImpact {
                            heal { amount = 4.0 }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsParseException.class,
                () -> HnsExtensionParser.parseScript(unsafeWorldVfx, "unsafe_world_vfx.hns"));
    }
}

