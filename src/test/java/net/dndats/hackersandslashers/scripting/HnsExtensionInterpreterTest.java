package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.common.data.PlayerScriptData;
import net.dndats.hackersandslashers.scripting.enums.AugmentType;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser.HnsParseException;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.parser.ScriptStatementParser;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.utils.helper.HnsParserHelper;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;

public class HnsExtensionInterpreterTest {



    @Test
    public void printRenderTarget() throws Exception {
        // Disassemble _blitToScreen or inspect
        for (var c : com.mojang.blaze3d.pipeline.RenderTarget.class.getDeclaredClasses()) {
            System.out.println("inner: " + c.getName());
        }
    }

    @Test
    @DisplayName("Verify that .hns script with unquoted keys, comments, events, and dot notation parses into valid JsonObject")
    public void testInterpretHnsScript() {
        String hnsScript = """
                # Top level comment
                augment {
                    name = "Fire Rune"
                    color_modifier = "#FF0000"
                    
                    // Array without commas between objects
                    tooltipItemAbilities = [
                        {
                            abilityTitle = "&cIgnition Strike"
                            abilityDescription = "&7Every 3rd attack ignites target entities."
                        }
                    ]
                    
                    // Nested events without quotes on keys
                    events {
                        on3AttackHit {
                            igniteTarget {
                                duration = 4 // inline comment
                            }
                            playSound {
                                sound = "minecraft:item.firecharge.use"
                                volume = 0.8
                                pitch = 1.2
                            }
                        }
                    }
                    
                    // Dot notation test
                    stances.onDash = "one_handed_dash"
                }
                """;

        JsonObject json = HnsExtensionInterpreter.interpret(hnsScript, "fire_rune.hns");

        Assertions.assertNotNull(json, "Parsed JsonObject should not be null");
        Assertions.assertEquals("Fire Rune", json.get("name").getAsString());
        Assertions.assertEquals("#FF0000", json.get("color_modifier").getAsString());

        // Validate tooltip array
        Assertions.assertTrue(json.has("tooltipItemAbilities"));
        Assertions.assertEquals(1, json.getAsJsonArray("tooltipItemAbilities").size());
        JsonObject firstAbility = json.getAsJsonArray("tooltipItemAbilities").get(0).getAsJsonObject();
        Assertions.assertEquals("&cIgnition Strike", firstAbility.get("abilityTitle").getAsString());

        // Validate nested events
        JsonObject events = json.getAsJsonObject("events");
        Assertions.assertNotNull(events);
        JsonObject on3AttackHit = events.getAsJsonObject("on3AttackHit");
        Assertions.assertNotNull(on3AttackHit);

        JsonObject igniteTarget = on3AttackHit.getAsJsonObject("igniteTarget");
        Assertions.assertEquals(4, igniteTarget.get("duration").getAsInt());

        JsonObject playSound = on3AttackHit.getAsJsonObject("playSound");
        Assertions.assertEquals("minecraft:item.firecharge.use", playSound.get("sound").getAsString());
        Assertions.assertEquals(0.8, playSound.get("volume").getAsDouble(), 0.001);
        Assertions.assertEquals(1.2, playSound.get("pitch").getAsDouble(), 0.001);

        // Validate dot notation
        JsonObject stances = json.getAsJsonObject("stances");
        Assertions.assertNotNull(stances);
        Assertions.assertEquals("one_handed_dash", stances.get("onDash").getAsString());
    }

    @Test
    @DisplayName("Verify backwards compatibility with raw standard JSON")
    public void testInterpretStandardJson() {
        String standardJson = """
                {
                    "name": "Water Rune",
                    "events": {
                        "onHit": {
                            "damage": 5.0
                        }
                    }
                }
                """;

        JsonObject json = HnsExtensionInterpreter.interpret(standardJson, "water_rune.json");

        Assertions.assertNotNull(json);
        Assertions.assertEquals("Water Rune", json.get("name").getAsString());
        Assertions.assertEquals(5.0, json.getAsJsonObject("events").getAsJsonObject("onHit").get("damage").getAsDouble(), 0.001);
    }

    @Test
    @DisplayName("Verify that RuneDefinitionLoader preloads fire_rune from .hns file correctly")
    public void testRuneDefinitionLoaderPreloadsFireRune() {
        RuneDefinitionLoader loader = RuneDefinitionLoader.INSTANCE;
        RuneDefinition fireRune = loader.getRune("fire_rune");

        Assertions.assertNotNull(fireRune, "fire_rune should be preloaded from .hns");
        Assertions.assertEquals("&cFire Rune", fireRune.name());
        Assertions.assertEquals(0xFFFF0000, fireRune.colorModifier());
        Assertions.assertEquals(1, fireRune.tooltipAbilities().size());
        Assertions.assertEquals("&cIgnition Strike", fireRune.tooltipAbilities().get(0).abilityTitle);
        Assertions.assertTrue(fireRune.hasEvents(), "events should be parsed");
        Assertions.assertTrue(fireRune.hasEventBlocks(), "eventBlocks should be compiled");
        Assertions.assertNotNull(fireRune.getEventBlock("onAttackHit"), "onAttackHit block should exist");
        Assertions.assertEquals("minecraft:item.firecharge.use", fireRune.staticVariables().get("attack1"));
        Assertions.assertEquals(0, ((Number) fireRune.initialLocalVariables().get("attack_index")).intValue());

        RuneDefinition furyFragment = loader.getRune("fury_fragment");
        Assertions.assertNotNull(furyFragment, "fury_fragment should be preloaded from .hns");
        Assertions.assertEquals(AugmentType.FRAGMENT, furyFragment.augmentType(), "fury_fragment should be inferred as FRAGMENT");
        Assertions.assertEquals("&cFury Fragment", furyFragment.name());
        Assertions.assertEquals(1, furyFragment.attributes().size());

        RuneDefinition precisionFragment = loader.getRune("precision_fragment");
        Assertions.assertNotNull(precisionFragment, "precision_fragment should be preloaded from .hns");
        Assertions.assertEquals(AugmentType.FRAGMENT, precisionFragment.augmentType(), "precision_fragment should be inferred as FRAGMENT");
    }

    @Test
    @DisplayName("Verify helper extension checks and path stripping")
    public void testParserHelperExtensionChecks() {
        Assertions.assertTrue(HnsParserHelper.isHnsFile("dagger.hns"));
        Assertions.assertTrue(HnsParserHelper.isHnsFile("data/hackersandslashers/runes/fire.HNS"));
        Assertions.assertFalse(HnsParserHelper.isHnsFile("trail.json"));

        Assertions.assertTrue(HnsParserHelper.isJsonFile("trail.json"));
        Assertions.assertFalse(HnsParserHelper.isJsonFile("dagger.hns"));

        Assertions.assertEquals("dagger", HnsParserHelper.stripScriptExtension("dagger.hns"));
        Assertions.assertEquals("trail", HnsParserHelper.stripScriptExtension("trail.json"));
        Assertions.assertEquals("path/to/fire_rune", HnsParserHelper.stripScriptExtension("path/to/fire_rune.hns"));
    }

    @Test
    @DisplayName("Verify HnsExtensionParser handles unquoted identifiers, dot merging, booleans, arrays, and syntax errors")
    public void testNativeParserAdvancedFeatures() throws HnsParseException {
        String complexScript = """
                /* Multi-line block comment
                   testing complex combat script features */
                combat_script {
                    stances.onDash = "one_handed_dash"
                    stances.onVault = "roll_front"
                    used_hand = RIGHT
                    followCursorDirection = true
                    xyz = [0.0, -0.25, 0.5]
                    "hackersandslashers:hns_weapon_attack_event" {
                        damage_multiplier = 2
                    }
                }
                """;

        JsonObject parsed = HnsExtensionParser.parse(complexScript);
        Assertions.assertEquals("one_handed_dash", parsed.getAsJsonObject("stances").get("onDash").getAsString());
        Assertions.assertEquals("roll_front", parsed.getAsJsonObject("stances").get("onVault").getAsString());
        Assertions.assertEquals("RIGHT", parsed.get("used_hand").getAsString());
        Assertions.assertTrue(parsed.get("followCursorDirection").getAsBoolean());
        Assertions.assertEquals(3, parsed.getAsJsonArray("xyz").size());
        Assertions.assertEquals(-0.25, parsed.getAsJsonArray("xyz").get(1).getAsDouble(), 0.001);
        Assertions.assertEquals(2, parsed.getAsJsonObject("hackersandslashers:hns_weapon_attack_event").get("damage_multiplier").getAsInt());

        Assertions.assertThrows(HnsParseException.class, () -> HnsExtensionParser.parse("events { onHit { duration = 4 }"));
    }

    @Test
    @DisplayName("Verify that all converted combat_scripts and fightstyles .hns files parse successfully into domain models")
    public void testAllHnsFilesParseCleanly() throws Exception {
        Path rootDir = Paths.get("src/main/resources/data");
        List<Path> hnsFiles;
        try (Stream<Path> stream = Files.walk(rootDir)) {
            hnsFiles = stream.filter(p -> p.toString().endsWith(".hns")).toList();
        }

        Assertions.assertFalse(hnsFiles.isEmpty(), "There should be .hns files to validate");

        for (Path file : hnsFiles) {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            JsonObject json = HnsExtensionInterpreter.interpret(content, file.getFileName().toString());
            Assertions.assertNotNull(json, "Failed to parse " + file);

            if (file.toString().contains("combat_scripts") || file.toString().contains("combat_items")) {
                CombatItem script = CombatItem.fromJson(json);
                Assertions.assertNotNull(script, "CombatItem should build for " + file);
            } else if (file.toString().contains("fightstyles")) {
                FightStyle style = FightStyle.fromJson(json);
                Assertions.assertNotNull(style, "FightStyle should build for " + file);
            } else if (file.toString().contains("augments") || file.toString().contains("runes")) {
                RuneDefinition rune = RuneDefinition.fromJson(ResourceLocation.parse("hackersandslashers:fire_rune"), json);
                Assertions.assertNotNull(rune, "RuneDefinition should build for " + file);
            }
        }
    }

    @Test
    @DisplayName("Verify that missing root object declaration in .hns script safely fails and returns null without crash")
    public void testMissingRootObjectSafelyFails() {
        String invalidScript = """
                name = "Orphan Item"
                weaponStyle = "SWORD"
                """;
        ParsedHnsScript result = HnsExtensionInterpreter.interpretScript(invalidScript, "invalid_missing.hns");
        Assertions.assertNull(result, "Missing root object should safely reject the script");
    }

    @Test
    @DisplayName("Verify that multiple root object declarations in one .hns file safely fails and returns null without crash")
    public void testMultipleRootObjectsSafelyFails() {
        String invalidScript = """
                combat_script {
                    weaponStyle = "SWORD"
                }
                augment {
                    name = "Conflicting Augment"
                }
                """;
        ParsedHnsScript result = HnsExtensionInterpreter.interpretScript(invalidScript, "invalid_multiple.hns");
        Assertions.assertNull(result, "Multiple root objects should safely reject the script");
    }

    @Test
    @DisplayName("Verify that unknown root object type safely fails and returns null without crash")
    public void testUnknownRootObjectTypeSafelyFails() {
        String invalidScript = """
                magical_wand {
                    weaponStyle = "STAFF"
                }
                """;
        ParsedHnsScript result = HnsExtensionInterpreter.interpretScript(invalidScript, "invalid_unknown.hns");
        Assertions.assertNull(result, "Unknown root object type should safely reject the script");
    }

    @Test
    @DisplayName("Verify that static variables declared with var are registered and substituted in script content")
    public void testStaticVariablesDeclarationAndSubstitution() {
        String script = """
                var hit_sound = "minecraft:item.firecharge.use"
                var hit_duration = 5
                
                combat_script {
                    weaponStyle = "KATANA"
                    events {
                        onAttackHit {
                            playSound {
                                sound = hit_sound
                            }
                            igniteTarget {
                                duration = hit_duration
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(script, "katana_var.hns");
        Assertions.assertNotNull(parsed);
        Assertions.assertEquals("combat_item", parsed.rootType());
        Assertions.assertEquals("minecraft:item.firecharge.use", parsed.staticVariables().get("hit_sound"));
        Assertions.assertEquals(5, parsed.staticVariables().get("hit_duration"));

        JsonObject root = parsed.rootObject();
        JsonObject soundAction = root.getAsJsonObject("events")
                .getAsJsonObject("onAttackHit")
                .getAsJsonObject("playSound");
        Assertions.assertEquals("minecraft:item.firecharge.use", soundAction.get("sound").getAsString());

        JsonObject igniteAction = root.getAsJsonObject("events")
                .getAsJsonObject("onAttackHit")
                .getAsJsonObject("igniteTarget");
        Assertions.assertEquals(5, igniteAction.get("duration").getAsInt());
    }

    @Test
    @DisplayName("Verify string interpolation with mathematical expression evaluation in .hns scripts")
    public void testStringInterpolationWithMathExpressions() {
        String script = """
                static var crit_bonus = 0.25
                static var base_damage = 10
                
                augment {
                    name = "&6Precision Fragment"
                    tooltipItemAbilities = [
                        {
                            abilityTitle = "&7Precise Strike"
                            abilityDescription = "&8Increases Critical Multiplier by &e+${crit_bonus * 100}%&8 while socketed."
                            damageText = "Base: ${base_damage}, Doubled: ${base_damage * 2}"
                        }
                    ]
                }
                """;

        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(script, "precision_test.hns");
        Assertions.assertNotNull(parsed);
        JsonObject root = parsed.rootObject();
        JsonArray abilities = root.getAsJsonArray("tooltipItemAbilities");
        Assertions.assertEquals(1, abilities.size());
        JsonObject firstAbility = abilities.get(0).getAsJsonObject();
        Assertions.assertEquals("&8Increases Critical Multiplier by &e+25%&8 while socketed.", firstAbility.get("abilityDescription").getAsString());
        Assertions.assertEquals("Base: 10, Doubled: 20", firstAbility.get("damageText").getAsString());
    }

    @Test
    @DisplayName("Verify fire_rune.hns procedural execution cycle (1st, 2nd, 3rd, and 4th hit reset)")
    public void testFireRuneProceduralExecutionCycle() {
        RuneDefinitionLoader loader = RuneDefinitionLoader.INSTANCE;
        RuneDefinition fireRune = loader.getRune("fire_rune");

        Assertions.assertNotNull(fireRune, "fire_rune must be preloaded");
        Assertions.assertTrue(fireRune.hasEventBlocks(), "fire_rune must have compiled event blocks");
        ScriptEventBlock hitBlock = fireRune.getEventBlock("onAttackHit");
        Assertions.assertNotNull(hitBlock, "onAttackHit block must be compiled");

        ScriptExecutionContext context = new ScriptExecutionContext(null, null, null, null, null, fireRune.staticVariables(), fireRune.persistentVariables().keySet());
        context.setVariable("attack_index", 0.0);

        // Hit 1: attack_index becomes 1.0
        hitBlock.execute(context);
        Assertions.assertEquals(1.0, ((Number) context.getVariable("attack_index")).doubleValue(), 0.001);

        // Hit 2: attack_index becomes 2.0
        hitBlock.execute(context);
        Assertions.assertEquals(2.0, ((Number) context.getVariable("attack_index")).doubleValue(), 0.001);

        // Hit 3: attack_index reaches 3 and resets to 0.0
        hitBlock.execute(context);
        Assertions.assertEquals(0.0, ((Number) context.getVariable("attack_index")).doubleValue(), 0.001);

        // Hit 4: attack_index cycles to 1.0
        hitBlock.execute(context);
        Assertions.assertEquals(1.0, ((Number) context.getVariable("attack_index")).doubleValue(), 0.001);
    }

    @Test
    @DisplayName("Verify that RuneDefinition preserves compiled eventBlocks when merged from sync JSON")
    public void testRuneDefinitionPreservesEventBlocksOnSync() {
        RuneDefinitionLoader loader = RuneDefinitionLoader.INSTANCE;
        RuneDefinition original = loader.getRune("fire_rune");
        Assertions.assertNotNull(original, "Original fire_rune must exist");
        Assertions.assertTrue(original.hasEventBlocks(), "Must have compiled event blocks");

        // Simulate receiving network JSON without eventBlocks
        JsonObject json = original.toJson();
        ResourceLocation id = original.getId();
        RuneDefinition synced = RuneDefinition.fromJson(id, json);
        Assertions.assertFalse(synced.hasEventBlocks(), "JSON deserialized rune has no eventBlocks");

        // Merge visual and attributes onto original
        original.setName(synced.name());
        original.setColorModifier(synced.colorModifier());
        original.setItemTexture(synced.itemTexture());
        original.setRuneTooltipNameDecorator(synced.runeTooltipNameDecorator());
        original.setAugmentType(synced.augmentType());
        original.tooltipData = synced.tooltipData;
        original.attributes = synced.attributes;

        Assertions.assertTrue(original.hasEventBlocks(), "Original must retain its compiled eventBlocks after sync update");
        Assertions.assertNotNull(original.getEventBlock("onAttackHit"), "onAttackHit block must still be present");
        Assertions.assertEquals("minecraft:item.firecharge.use", original.staticVariables().get("attack1"));
    }

    @Test
    @DisplayName("Verify static, local, persistent, and var qualifiers")
    public void testVariableScopingQualifiers() {
        String script = """
                static var global_multiplier = 2.5
                var file_default = 10
                
                combat_script {
                    weaponStyle = "KATANA"
                    static var local_static = "static_val"
                    local var combo_counter = 0
                    persistent var total_kills = 42
                    var inferred_local = 100
                    
                    events {
                        onAttackHit {
                            combo_counter = combo_counter + 1
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(script, "qualifiers.hns");
        Assertions.assertNotNull(parsed);
        Assertions.assertEquals(2.5, ((Number) parsed.staticVariables().get("global_multiplier")).doubleValue(), 0.001);
        Assertions.assertEquals(10, ((Number) parsed.staticVariables().get("file_default")).intValue());
        Assertions.assertEquals("static_val", parsed.staticVariables().get("local_static"));

        Assertions.assertEquals(0, ((Number) parsed.initialLocalVariables().get("combo_counter")).intValue());
        Assertions.assertEquals(100, ((Number) parsed.initialLocalVariables().get("inferred_local")).intValue());
        Assertions.assertEquals(42, ((Number) parsed.persistentVariables().get("total_kills")).intValue());
    }

    @Test
    @DisplayName("Verify Safe Repetition Structure (repeatWhile / stopWhen) loop execution and safety brake")
    public void testSafeRepetitionStructureExecution() throws Exception {
        String script = """
                var energy = 30.0
                var steps = 0
                repeatWhile energy > 0.0 {
                    energy = energy - 10.0
                    steps = steps + 1
                } onEveryInteraction {
                    steps = steps + 0
                } stopWhen steps >= 10
                """;
        ScriptEventBlock block = ScriptStatementParser.parseEventBlock(script);
        Assertions.assertNotNull(block);

        ScriptExecutionContext context = new ScriptExecutionContext(null, null, null, null);
        block.execute(context);

        Assertions.assertEquals(0.0, ((Number) context.getVariable("energy")).doubleValue(), 0.001);
        Assertions.assertEquals(3.0, ((Number) context.getVariable("steps")).doubleValue(), 0.001);
    }

    @Test
    @DisplayName("Verify arithmetic operators (+, -, *, /, %, **) and logical comparators")
    public void testArithmeticAndLogicalOperators() throws Exception {
        String script = """
                var power_res = 2 ** 3
                var mod_res = 10 % 3
                var math_res = (10 + 5) * 2 / 5 - 1
                var bool_res = (power_res == 8.0) && (mod_res == 1.0) && !(math_res < 0)
                """;
        ScriptEventBlock block = ScriptStatementParser.parseEventBlock(script);
        Assertions.assertNotNull(block);

        ScriptExecutionContext context = new ScriptExecutionContext(null, null, null, null);
        block.execute(context);

        Assertions.assertEquals(8.0, ((Number) context.getVariable("power_res")).doubleValue(), 0.001);
        Assertions.assertEquals(1.0, ((Number) context.getVariable("mod_res")).doubleValue(), 0.001);
        Assertions.assertEquals(5.0, ((Number) context.getVariable("math_res")).doubleValue(), 0.001);
        Assertions.assertEquals(true, context.getVariable("bool_res"));
    }

    @Test
    @DisplayName("Verify PlayerScriptData scoped variable storage and cross-context persistence")
    public void testPlayerScriptDataScopedVariables() {
        PlayerScriptData data = new PlayerScriptData();

        data.setTransientVariable("rune_slot_0", "attack_index", 1.0);
        data.setTransientVariable("rune_slot_1", "attack_index", 5.0);

        Assertions.assertTrue(data.hasVariable("rune_slot_0", "attack_index"));
        Assertions.assertTrue(data.hasVariable("rune_slot_1", "attack_index"));

        Assertions.assertEquals(1.0, ((Number) data.getVariable("rune_slot_0", "attack_index")).doubleValue(), 0.001);
        Assertions.assertEquals(5.0, ((Number) data.getVariable("rune_slot_1", "attack_index")).doubleValue(), 0.001);

        // Fallback to unscoped if scope is null
        data.setTransientVariable(null, "global_var", "test_val");
        Assertions.assertEquals("test_val", data.getVariable(null, "global_var"));
    }

    @Test
    @DisplayName("Verify that CombatItem links and inherits stances and moveset from FightStyle")
    public void testCombatItemInheritsFromFightStyle() {
        String styleScript = """
                fightstyle {
                    stances {
                        onIdle = "hackersandslashers:sword_idle"
                        onParry = "hackersandslashers:sword_parry"
                    }
                    moveset {
                        "hackersandslashers:hns_weapon_attack_event" {
                            oneHanded = [
                                {
                                    attack = "hackersandslashers:sword_slash_1"
                                    hitType = "SLASH"
                                    damage_multiplier = 1.2
                                }
                            ]
                        }
                    }
                }
                """;
        JsonObject styleJson = HnsExtensionInterpreter.interpret(styleScript, "sword.hns");
        FightStyle style = FightStyle.fromJson(styleJson);
        Assertions.assertNotNull(style);
        Assertions.assertNotNull(style.stances);
        Assertions.assertNotNull(style.moveset);

        String itemScript = """
                combat_item {
                    weaponStyle = "SWORD"
                    fightstyle = "hackersandslashers:sword"
                    attributes {
                        "hackersandslashers:critical_multiplier" = 1.5
                    }
                }
                """;
        JsonObject itemJson = HnsExtensionInterpreter.interpret(itemScript, "sword_item.hns");
        CombatItem item = CombatItem.fromJson(itemJson);
        Assertions.assertNotNull(item);
        Assertions.assertEquals("hackersandslashers:sword", item.fightstyle);

        // Simulate composition
        item.stances = style.stances;
        item.moveset = style.moveset;
        Assertions.assertEquals("hackersandslashers:sword_idle", item.stances.onIdle.thirdPerson);
        Assertions.assertEquals("hackersandslashers:sword_slash_1", item.moveset.actions.get("hackersandslashers:hns_weapon_attack_event").oneHanded.get(0).moveId);
        Assertions.assertEquals(1.2f, item.moveset.actions.get("hackersandslashers:hns_weapon_attack_event").oneHanded.get(0).damageMultiplier);
    }

    @Test
    @DisplayName("Verify that echo_rune.hns parses correctly and contains triggerAutoAttack and applyAttributeModifier actions")
    public void testEchoRuneScriptParsing() {
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(
                getClass().getResourceAsStream("/data/hackersandslashers/augments/runes/echo_rune.hns"),
                "echo_rune"
        );
        Assertions.assertNotNull(parsed);
        boolean hasEvent = parsed.eventBlocks().containsKey("onAttackRelease") || parsed.eventBlocks().containsKey("onAttackHit");
        Assertions.assertTrue(hasEvent);
        String eventKey = parsed.eventBlocks().containsKey("onAttackRelease") ? "onAttackRelease" : "onAttackHit";
        ScriptEventBlock block = parsed.eventBlocks().get(eventKey);
        Assertions.assertNotNull(block);
        Assertions.assertFalse(block.isEmpty());

        RuneDefinition def = RuneDefinition.fromJson(
                ResourceLocation.fromNamespaceAndPath("hackersandslashers", "echo_rune"),
                parsed.rootObject()
        );
        def.populateFromParsedScript(parsed);
        Assertions.assertTrue(def.hasEventBlocks());
        Assertions.assertEquals("&bEcho Rune", def.name());
    }

    @Test
    @DisplayName("Verify that combat_item attributes with operation='set' parse correctly with isSet=true")
    public void testCombatItemAttributeOperationSet() {
        String script = """
                combat_item {
                    weaponStyle = "DAGGER"
                    fightstyle = "hackersandslashers:dagger"
                    attributes {
                        "generic.attack_damage" {
                            amount = 4.0
                            operation = "set"
                        }
                        "generic.attack_speed" {
                            amount = 2.5
                            operation = "set"
                        }
                    }
                }
                """;
        JsonObject json = HnsExtensionInterpreter.interpret(script, "test_dagger.hns");
        CombatItem item = CombatItem.fromJson(json);
        Assertions.assertNotNull(item);
        Assertions.assertEquals(2, item.attributes.size());

        var dmgMod = item.attributes.stream().filter(m -> m.attribute.getPath().equals("generic.attack_damage") || m.attribute.getPath().equals("attack_damage")).findFirst().orElse(null);
        Assertions.assertNotNull(dmgMod);
        Assertions.assertEquals(4.0, dmgMod.amount);
        Assertions.assertTrue(dmgMod.isSet);

        var spdMod = item.attributes.stream().filter(m -> m.attribute.getPath().equals("generic.attack_speed") || m.attribute.getPath().equals("attack_speed")).findFirst().orElse(null);
        Assertions.assertNotNull(spdMod);
        Assertions.assertEquals(2.5, spdMod.amount);
        Assertions.assertTrue(spdMod.isSet);
    }

    @Test
    @DisplayName("Verify that combat_item applyTo block with byIdentifier and byKeywords parses and merges correctly")
    public void testCombatItemApplyToParsingAndMerging() {
        String script = """
                combat_item {
                    weaponStyle = "DAGGER"
                    fightstyle = "hackersandslashers:dagger"
                    applyTo {
                        byIdentifier = ["minecraft:iron_sword", "#c:daggers"]
                        byKeywords = ["dagger", "knife", "sai"]
                    }
                }
                """;
        JsonObject json = HnsExtensionInterpreter.interpret(script, "apply_to_test.hns");
        CombatItem item = CombatItem.fromJson(json);
        Assertions.assertNotNull(item);
        Assertions.assertNotNull(item.byIdentifier);
        Assertions.assertEquals(2, item.byIdentifier.size());
        Assertions.assertTrue(item.byIdentifier.contains("minecraft:iron_sword"));
        Assertions.assertTrue(item.byIdentifier.contains("#c:daggers"));
        Assertions.assertNotNull(item.byKeywords);
        Assertions.assertEquals(3, item.byKeywords.size());
        Assertions.assertTrue(item.byKeywords.contains("dagger"));
        Assertions.assertTrue(item.byKeywords.contains("knife"));
        Assertions.assertTrue(item.byKeywords.contains("sai"));
        // Legacy target property synchronization
        Assertions.assertEquals(item.byIdentifier, item.target);

        // Test fallback merging
        CombatItem specificItem = new CombatItem();
        specificItem.weaponStyle = "DAGGER";
        CombatItem merged = specificItem.mergeWith(item);
        Assertions.assertEquals(item.byIdentifier, merged.byIdentifier);
        Assertions.assertEquals(item.byKeywords, merged.byKeywords);
        Assertions.assertEquals(item.target, merged.target);

        // Test custom dynamic weapon style
        String customScript = """
                combat_item {
                    weaponStyle = "KNIFE"
                    applyTo {
                        byKeywords = ["knife"]
                    }
                }
                """;
        JsonObject customJson = HnsExtensionInterpreter.interpret(customScript, "custom_knife.hns");
        CombatItem customItem = CombatItem.fromJson(customJson);
        Assertions.assertNotNull(customItem);
        Assertions.assertEquals("KNIFE", customItem.weaponStyle);
    }

    @Test
    @DisplayName("Verify that knockback action parses correctly with vector strength and ignoreResistance")
    public void testKnockbackActionParsing() {
        String script = """
                combat_item {
                    events {
                        onAttackHit {
                            knockback {
                                strength = [0.0, 1.4, 0.2]
                                ignoreResistance = false
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(script, "knockback_test.hns");
        Assertions.assertNotNull(parsed);
        Assertions.assertTrue(parsed.eventBlocks().containsKey("onAttackHit"));
        ScriptEventBlock hitBlock = parsed.eventBlocks().get("onAttackHit");
        Assertions.assertEquals(1, hitBlock.getStatements().size());
        Assertions.assertTrue(hitBlock.getStatements().get(0) instanceof ScriptStatement.ActionStatement);
        var stmt = (ScriptStatement.ActionStatement) hitBlock.getStatements().get(0);
        Assertions.assertEquals("knockback", stmt.actionName());
        Assertions.assertTrue(stmt.parameters().containsKey("strength"));
        Assertions.assertTrue(stmt.parameters().containsKey("ignoreResistance"));
        ScriptExecutionContext ctx = new ScriptExecutionContext(null, null, null, null);
        Object evaluatedStrength = stmt.parameters().get("strength").evaluate(ctx);
        Assertions.assertTrue(evaluatedStrength instanceof List<?>);
        List<?> strengthList = (List<?>) evaluatedStrength;
        Assertions.assertEquals(1.4, ((Number) strengthList.get(1)).doubleValue(), 0.001);
        Assertions.assertEquals(Boolean.FALSE, stmt.parameters().get("ignoreResistance").evaluate(ctx));
    }

    @Test
    @DisplayName("Verify that all fightstyle .hns files parse successfully")
    public void testAllFightstyleScriptsParse() throws Exception {
        Path fightstylesDir = Paths.get("src/main/resources/data/hackersandslashers/fightstyles");
        try (Stream<Path> paths = Files.list(fightstylesDir)) {
            paths.filter(p -> p.toString().endsWith(".hns")).forEach(p -> {
                try {
                    String content = Files.readString(p, StandardCharsets.UTF_8);
                    JsonObject json = HnsExtensionInterpreter.interpret(content, p.getFileName().toString());
                    Assertions.assertNotNull(json, "Parsed JSON for " + p.getFileName() + " should not be null");
                } catch (Exception e) {
                    Assertions.fail("Failed to parse " + p.getFileName() + ": " + e.getMessage(), e);
                }
            });
        }
    }
}