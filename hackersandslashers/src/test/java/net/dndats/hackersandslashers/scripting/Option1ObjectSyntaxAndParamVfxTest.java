package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.exception.HnsParseException;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponTrailOverride;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.dndats.hackersandslashers.utils.helper.VfxDefinitionHelper;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Verifies Option 1 unquoted parameterized object instantiation ({@code ident { params }}),
 * {@link ScriptIdHelper} normalization, {@code onImpact} {@code param var} overrides,
 * Greatsword Ultimate height-based scaling, and clean parsing across all migrated {@code .hns} files.
 */
public class Option1ObjectSyntaxAndParamVfxTest {

    @Test
    @DisplayName("ScriptIdHelper normalizes short IDs, qualified IDs, and datapack .hns paths")
    public void testScriptIdHelperResolution() {
        Assertions.assertEquals(
                ResourceLocation.parse("hackersandslashers:trail_greatsword_ultimate"),
                ScriptIdHelper.resolveScriptId("trail_greatsword_ultimate")
        );
        Assertions.assertEquals(
                ResourceLocation.parse("hackersandslashers:trail_greatsword_ultimate"),
                ScriptIdHelper.resolveScriptId("data/hackersandslashers/ultimates/greatsword/trail_greatsword_ultimate")
        );
        Assertions.assertEquals(
                ResourceLocation.parse("hackersandslashers:trail_greatsword_ultimate"),
                ScriptIdHelper.resolveScriptId("data/hackersandslashers/ultimates/greatsword/trail_greatsword_ultimate.hns")
        );
        Assertions.assertEquals(
                ResourceLocation.parse("custom_mod:cool_vfx"),
                ScriptIdHelper.resolveScriptId("data/custom_mod/vfx/cool_vfx.hns")
        );
        Assertions.assertNull(ScriptIdHelper.resolveScriptId("null"));
        Assertions.assertNull(ScriptIdHelper.resolveScriptId("  "));
    }

    @Test
    @DisplayName("Option 1 unquoted object blocks parse in declarative sections and arrays while rejecting typos")
    public void testDeclarativeUnquotedObjectBlocksAndTypoGuard() throws Exception {
        String itemScript = """
                combat_item {
                    setup {
                        fightstyle = greatsword
                        weaponCategory = "MELEE"
                        weaponStyle = "GREATSWORD"
                        applyTo {
                            byKeywords = ["sword"]
                        }
                        handedness = "TWO_HANDED"
                        itemCategory = "WEAPON"
                    }
                    abilities = [
                        greatsword_ultimate,
                        parry,
                        jump_attack {
                            usedHand = "BOTH"
                            weaponVfx = trail_smash {
                                scale = 2.25
                            }
                        }
                    ]
                    handling {
                        weaponVfx = trail_slash {
                            scale = 1.5
                            customIntensity = 0.75
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionParser.parseScript(itemScript, "option1_item.hns");
        Assertions.assertNotNull(parsed);
        CombatItem item = HnsObjectSchema.of(CombatItem.class).fromJson(parsed.rootObject());
        Assertions.assertEquals("hackersandslashers:greatsword", item.fightstyle);
        Assertions.assertTrue(item.getAttachedAbilityIds().contains(ResourceLocation.parse("hackersandslashers:greatsword_ultimate")));
        Assertions.assertNotNull(item.handling);
        Assertions.assertNotNull(item.handling.weaponVfx);
        Assertions.assertEquals(ResourceLocation.parse("hackersandslashers:trail_slash"), item.handling.weaponVfx.base_vfx);
        Assertions.assertEquals(1.5f, item.handling.weaponVfx.scale, 0.001f);
        Assertions.assertEquals(1.5, ((Number) item.handling.weaponVfx.paramOverrides.get("scale")).doubleValue(), 0.001);
        Assertions.assertEquals(0.75, ((Number) item.handling.weaponVfx.paramOverrides.get("customIntensity")).doubleValue(), 0.001);

        String typoScript = """
                ability {
                    setup {
                        id = "hackersandslashers:typo_test"
                        type = "PASSIVE"
                    }
                    local var flag = false
                    events {
                        onAttackHit {
                            flag = trueyyy
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsParseException.class,
                () -> HnsExtensionParser.parseScript(typoScript, "typo_test.hns"));
    }

    @Test
    @DisplayName("Procedural actions accept unquoted ident { params } and VfxDefinitionHelper extracts normalized ID")
    public void testProceduralObjectLiteralsAndVfxExtraction() throws Exception {
        String script = """
                ability {
                    setup {
                        id = "hackersandslashers:procedural_obj_test"
                        type = "PASSIVE"
                    }
                    local var flag = true
                    events {
                        onAttackHit {
                            if flag {
                                attachPlayerVfx {
                                    vfx = katana_slash_overlay {
                                        scale = 2.5
                                    }
                                    duration = 10
                                }
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionParser.parseScript(script, "procedural_obj_test.hns");
        ScriptEventBlock block = parsed.eventBlocks().get("onAttackHit");
        Assertions.assertNotNull(block);
        ScriptStatement.IfStatement ifStmt = (ScriptStatement.IfStatement) block.getStatements().get(0);
        ScriptStatement.ActionStatement actionStmt = (ScriptStatement.ActionStatement) ifStmt.thenBranch().get(0);

        ScriptExecutionContext ctx = new ScriptExecutionContext(
                null, null, null, null, null, "test",
                Map.of(), Map.of("flag", true), Set.of()
        );
        JsonObject evaluated = new JsonObject();
        actionStmt.parameters().forEach((k, expr) -> {
            JsonElement el = ScriptStatement.ActionStatement.toJsonElement(expr.evaluate(ctx));
            if (el != null && !el.isJsonNull()) {
                evaluated.add(k, el);
            }
        });

        Assertions.assertTrue(evaluated.has("vfx"));
        Assertions.assertTrue(evaluated.get("vfx").isJsonObject());
        JsonObject vfxObj = evaluated.getAsJsonObject("vfx");
        Assertions.assertEquals("katana_slash_overlay", vfxObj.get("id").getAsString());
        Assertions.assertEquals(2.5, vfxObj.get("scale").getAsDouble(), 0.001);

        JsonObject resolved = VfxDefinitionHelper.resolvePlayerVfxParams(evaluated);
        Assertions.assertNotNull(resolved);
    }

    @Test
    @DisplayName("Greatsword Ultimate triggers SLAM auto-attack with shouldSpawnShockwave = true and trail_greatsword_ultimate scales dynamically with dropHeight")
    public void testGreatswordUltimateHeightScalingAndParamOverrides() throws Exception {
        Path ultPath = Paths.get("src/main/resources/data/hackersandslashers/scripts/ultimates/greatsword/greatsword_ultimate.hns");
        Path trailPath = Paths.get("src/main/resources/data/hackersandslashers/scripts/ultimates/greatsword/trail_greatsword_ultimate.hns");

        ParsedHnsScript ultParsed = HnsExtensionParser.parseScript(Files.readString(ultPath), "greatsword_ultimate.hns");
        Ability ultAbility = HnsObjectSchema.of(Ability.class).fromJson(ultParsed.rootObject());
        Assertions.assertNotNull(ultAbility);
        ultAbility.populateFromParsedScript(ultParsed);

        ScriptEventBlock ultCastBlock = ultAbility.getEventBlocks().get("onAbilityCast");
        Assertions.assertNotNull(ultCastBlock);
        ScriptStatement.ActionStatement ultAttackAction = null;
        for (ScriptStatement stmt : ultCastBlock.getStatements()) {
            if (stmt instanceof ScriptStatement.ActionStatement a && "triggerAutoAttack".equals(a.actionName())) {
                ultAttackAction = a;
                break;
            }
        }
        Assertions.assertNotNull(ultAttackAction, "greatsword_ultimate onAbilityCast must invoke triggerAutoAttack");

        JsonObject ultAttackParams = ultAttackAction.evaluateParams(
                new ScriptExecutionContext(null, null, null, null, null, "gs_ult_def", Map.of(), Map.of(), Set.of())
        ).toJsonObject();
        WeaponTrailOverride ultTrailOverride = HnsComponentSchema.of(WeaponTrailOverride.class)
                .instantiateFromElement(ultAttackParams.get("weaponVfx"), null, null);
        Assertions.assertNotNull(ultTrailOverride);
        Assertions.assertEquals(ResourceLocation.parse("hackersandslashers:trail_greatsword_ultimate"), ultTrailOverride.base_vfx);
        Assertions.assertEquals(Boolean.TRUE, ultTrailOverride.paramOverrides.get("shouldSpawnShockwave"));

        ParsedHnsScript paramTriggerParsed = HnsExtensionParser.parseScript("""
                ability {
                    setup {
                        id = "testpack:param_trigger_check"
                        type = "ACTIVE"
                    }
                    events {
                        onAbilityCast {
                            triggerAutoAttack {
                                attack = "hackersandslashers:hnsattack_greatsword_rightswing_ult"
                                weaponVfx = trail_greatsword_ultimate {
                                    scale = event.distanceToGround
                                    heightScaleFactor = 0.35
                                    shouldSpawnShockwave = true
                                }
                            }
                        }
                    }
                }
                """, "param_trigger_check.hns");
        Ability paramAbility = HnsObjectSchema.of(Ability.class).fromJson(paramTriggerParsed.rootObject());
        paramAbility.populateFromParsedScript(paramTriggerParsed);
        ScriptEventBlock castBlock = paramAbility.getEventBlocks().get("onAbilityCast");
        Assertions.assertNotNull(castBlock);
        ScriptStatement.ActionStatement triggerAttack = null;
        for (ScriptStatement stmt : castBlock.getStatements()) {
            if (stmt instanceof ScriptStatement.ActionStatement a && "triggerAutoAttack".equals(a.actionName())) {
                triggerAttack = a;
                break;
            }
        }
        Assertions.assertNotNull(triggerAttack, "param_trigger_check onAbilityCast must invoke triggerAutoAttack");

        ScriptExecutionContext castCtx = new ScriptExecutionContext(
                null, null, null, null, null, "gs_ult_cast",
                Map.of("distanceToGround", 4.0), Map.of("castHeight", 4.0), Set.of()
        );
        JsonObject attackParams = new JsonObject();
        triggerAttack.parameters().forEach((k, expr) -> {
            JsonElement el = ScriptStatement.ActionStatement.toJsonElement(expr.evaluate(castCtx));
            if (el != null && !el.isJsonNull()) {
                attackParams.add(k, el);
            }
        });

        WeaponTrailOverride stepOverride = HnsComponentSchema.of(WeaponTrailOverride.class).instantiateFromElement(attackParams.get("weaponVfx"), null, null);
        Assertions.assertNotNull(stepOverride);
        Assertions.assertEquals(ResourceLocation.parse("hackersandslashers:trail_greatsword_ultimate"), stepOverride.base_vfx);
        Assertions.assertEquals(4.0, ((Number) stepOverride.paramOverrides.get("scale")).doubleValue(), 0.001);
        Assertions.assertEquals(0.35, ((Number) stepOverride.paramOverrides.get("heightScaleFactor")).doubleValue(), 0.001);
        Assertions.assertEquals(Boolean.TRUE, stepOverride.paramOverrides.get("shouldSpawnShockwave"));

        ParsedHnsScript trailParsed = HnsExtensionParser.parseScript(Files.readString(trailPath), "trail_greatsword_ultimate.hns");
        TrailDefinition trailDef = HnsObjectSchema.of(TrailDefinition.class).fromJson(trailParsed.rootObject());
        trailDef.setId(ResourceLocation.parse("hackersandslashers:trail_greatsword_ultimate"));
        trailDef.populateFromParsedScript(trailParsed);
        Assertions.assertEquals(Boolean.FALSE, trailDef.getDeclaredParameters().get("shouldSpawnShockwave"));

        ScriptEventBlock onImpact = trailDef.getEventBlocks().get("onImpact");
        Assertions.assertNotNull(onImpact);
        ScriptStatement.IfStatement ifCombined = (ScriptStatement.IfStatement) onImpact.getStatements().get(0);

        ScriptStatement.ActionStatement spawnVfx = null;
        for (ScriptStatement stmt : ifCombined.thenBranch()) {
            if (stmt instanceof ScriptStatement.ActionStatement a && "spawnVfxEntity".equals(a.actionName())) {
                spawnVfx = a;
                break;
            }
        }
        Assertions.assertNotNull(spawnVfx, "trail_greatsword_ultimate onImpact must invoke spawnVfxEntity inside terrain && shouldSpawnShockwave guard");

        // Verify default shouldSpawnShockwave = false keeps shockwave gated off
        ScriptExecutionContext defaultCtx = new ScriptExecutionContext(
                null, null, null, null, null, "gs_impact_default",
                Map.of("impactType", "terrain", "hitPos", List.of(0.0, 64.0, 0.0), "dropHeight", 5.0),
                new LinkedHashMap<>(trailDef.getDeclaredParameters()), Set.of()
        );
        Assertions.assertFalse(ScriptExecutionContext.toBoolean(ifCombined.condition().evaluate(defaultCtx)));

        // Ground-level impact with override params
        Map<String, Object> impactStaticsLow = new HashMap<>(trailDef.getDeclaredParameters());
        impactStaticsLow.putAll(stepOverride.paramOverrides);
        Map<String, Object> lowVars = new LinkedHashMap<>(impactStaticsLow);
        ScriptExecutionContext lowCtx = new ScriptExecutionContext(
                null, null, null, null, null, "gs_impact_low",
                Map.of("impactType", "terrain", "hitPos", List.of(0.0, 64.0, 0.0), "dropHeight", 0.0),
                lowVars, Set.of()
        );
        Assertions.assertTrue(ScriptExecutionContext.toBoolean(ifCombined.condition().evaluate(lowCtx)));
        for (ScriptStatement stmt : ifCombined.thenBranch()) {
            if (!(stmt instanceof ScriptStatement.ActionStatement)) {
                stmt.execute(lowCtx);
            }
        }
        double lowScale = ((Number) spawnVfx.parameters().get("scale").evaluate(lowCtx)).doubleValue();
        Assertions.assertEquals(4.0, lowScale, 0.001);

        // Elevated drop impact (dropHeight = 6.0 -> clamp(4.0 + 6.0 * 0.35, 4.0, 8.5) = 6.1)
        Map<String, Object> highVars = new HashMap<>(impactStaticsLow);
        ScriptExecutionContext highCtx = new ScriptExecutionContext(
                null, null, null, null, null, "gs_impact_high",
                Map.of("impactType", "terrain", "hitPos", List.of(0.0, 64.0, 0.0), "dropHeight", 6.0),
                highVars, Set.of()
        );
        for (ScriptStatement stmt : ifCombined.thenBranch()) {
            if (!(stmt instanceof ScriptStatement.ActionStatement)) {
                stmt.execute(highCtx);
            }
        }
        double highScale = ((Number) spawnVfx.parameters().get("scale").evaluate(highCtx)).doubleValue();
        Assertions.assertEquals(6.1, highScale, 0.001);
        Assertions.assertTrue(highScale > lowScale);

        // Extreme drop height clamps safely at scale + maxBonusScale (4.0 + 4.5 = 8.5)
        Map<String, Object> maxVars = new HashMap<>(impactStaticsLow);
        ScriptExecutionContext maxCtx = new ScriptExecutionContext(
                null, null, null, null, null, "gs_impact_max",
                Map.of("impactType", "terrain", "hitPos", List.of(0.0, 64.0, 0.0), "dropHeight", 100.0),
                maxVars, Set.of()
        );
        for (ScriptStatement stmt : ifCombined.thenBranch()) {
            if (!(stmt instanceof ScriptStatement.ActionStatement)) {
                stmt.execute(maxCtx);
            }
        }
        double maxScale = ((Number) spawnVfx.parameters().get("scale").evaluate(maxCtx)).doubleValue();
        Assertions.assertEquals(8.5, maxScale, 0.001);
    }

    @Test
    @DisplayName("All migrated datapack .hns files across src/main/resources/data parse cleanly without errors")
    public void testAllDatapackHnsFilesParseCleanly() throws Exception {
        Path dataRoot = Paths.get("src/main/resources/data");
        List<Path> hnsFiles;
        try (Stream<Path> walk = Files.walk(dataRoot)) {
            hnsFiles = walk.filter(p -> p.toString().endsWith(".hns")).toList();
        }
        Assertions.assertFalse(hnsFiles.isEmpty(), "Datapacks must contain .hns files");

        for (Path path : hnsFiles) {
            String content = Files.readString(path);
            ParsedHnsScript script = HnsExtensionParser.parseScript(content, path.toString());
            Assertions.assertNotNull(script, "Parsed script must not be null for " + path);
        }
    }
}

