package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.data.PlayerScriptData;
import net.dndats.hackersandslashers.scripting.enums.AugmentType;
import net.dndats.hnscript.exception.HnsParseException;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.loaders.AnnotatedScriptObjectLoader;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.scripting.registry.HnsObjectRegistry;
import net.dndats.hnscript.scripting.script_classes.EventEmitterDefinition;
import net.dndats.hnscript.scripting.parser.ScriptStatementParser;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hnscript.utils.helper.HnsParserHelper;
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
                    tooltip {
                        abilities = [
                            {
                                title = "&cIgnition Strike"
                                description = "&7Every 3rd attack ignites target entities."
                            }
                        ]
                    }
                    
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
        Assertions.assertTrue(json.has("tooltip"));
        JsonObject tooltipObj = json.getAsJsonObject("tooltip");
        Assertions.assertEquals(1, tooltipObj.getAsJsonArray("abilities").size());
        JsonObject firstAbility = tooltipObj.getAsJsonArray("abilities").get(0).getAsJsonObject();
        Assertions.assertEquals("&cIgnition Strike", firstAbility.get("title").getAsString());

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
    @DisplayName("Verify raw standard JSON without root HnScript block is rejected")
    public void testRejectsRawStandardJson() {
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

        Assertions.assertThrows(HnsParseException.class,
                () -> HnsExtensionParser.parseScript(standardJson, "water_rune.json"));
        Assertions.assertNull(HnsExtensionInterpreter.interpret(standardJson, "water_rune.json"));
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
        Assertions.assertEquals("&cIgnition Strike", fireRune.tooltipAbilities().get(0).title);
        Assertions.assertTrue(fireRune.hasComponent(AbilitiesComponent.class), "fire_rune should attach abilities via AbilitiesComponent");

        Ability ignitionStrike = AbilityLoader.INSTANCE.getAbility("hackersandslashers:ignition_strike");
        Assertions.assertNotNull(ignitionStrike, "ignition_strike should be preloaded");
        Assertions.assertTrue(ignitionStrike.isPassive(), "ignition_strike should be preloaded as PASSIVE Ability");
        Assertions.assertTrue(ignitionStrike.hasEvents(), "events should be parsed on ignition_strike");
        Assertions.assertTrue(ignitionStrike.hasEventBlocks(), "eventBlocks should be compiled on ignition_strike");
        Assertions.assertNotNull(ignitionStrike.getEventBlock("onAttackHit"), "onAttackHit block should exist on ignition_strike");
        Assertions.assertEquals("minecraft:item.firecharge.use", ignitionStrike.staticVariables().get("attack1"));
        Assertions.assertEquals(0, ((Number) ignitionStrike.initialLocalVariables().get("attack_index")).intValue());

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

        Assertions.assertTrue(HnsParserHelper.isSupportedScript("dagger.hns"));
        Assertions.assertFalse(HnsParserHelper.isSupportedScript("trail.json"));

        Assertions.assertEquals("dagger", HnsParserHelper.stripScriptExtension("dagger.hns"));
        Assertions.assertEquals("trail.json", HnsParserHelper.stripScriptExtension("trail.json"));
        Assertions.assertEquals("path/to/fire_rune", HnsParserHelper.stripScriptExtension("path/to/fire_rune.hns"));
    }

    @Test
    @DisplayName("Verify HnsExtensionParser handles unquoted identifiers, dot merging, booleans, arrays, and syntax errors")
    public void testNativeParserAdvancedFeatures() throws HnsParseException {
        String complexScript = """
                /* Multi-line block comment
                   testing complex combat item features */
                combat_item {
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
        HnsBootstrapManager.ensureBootstrapped();
        Path rootDir = Paths.get("src/main/resources/data");
        List<Path> hnsFiles;
        try (Stream<Path> stream = Files.walk(rootDir)) {
            hnsFiles = stream.filter(p -> p.toString().endsWith(".hns")).toList();
        }

        Assertions.assertFalse(hnsFiles.isEmpty(), "There should be .hns files to validate");

        for (Path file : hnsFiles) {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(content, file.getFileName().toString());
            Assertions.assertNotNull(parsed, "Failed to parse " + file);

            String baseName = file.getFileName().toString().replace(".hns", "");
            ResourceLocation fallbackId = ResourceLocation.fromNamespaceAndPath("hackersandslashers", baseName);
            Object built;
            if ("event_emitter".equals(parsed.rootType())) {
                built = EventEmitterDefinition.fromParsedScript(parsed, fallbackId);
            } else {
                AnnotatedScriptObjectLoader<?> objLoader = HnsObjectRegistry.getLoaderByRootType(parsed.rootType());
                Assertions.assertNotNull(objLoader, "No HnsObjectRegistry loader for root type '" + parsed.rootType() + "' in " + file);
                built = objLoader.getSchema().fromParsedScript(parsed, fallbackId);
            }
            Assertions.assertNotNull(built, "Domain model should build cleanly for " + file);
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
                combat_item {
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
                
                combat_item {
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
                    tooltip {
                        abilities = [
                            {
                                title = "&7Precise Strike"
                                description = "&8Increases Critical Multiplier by &e+${crit_bonus * 100}%&8 while socketed."
                                damageText = "Base: ${base_damage}, Doubled: ${base_damage * 2}"
                            }
                        ]
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(script, "precision_test.hns");
        Assertions.assertNotNull(parsed);
        JsonObject root = parsed.rootObject();
        JsonArray abilities = root.getAsJsonObject("tooltip").getAsJsonArray("abilities");
        Assertions.assertEquals(1, abilities.size());
        JsonObject firstAbility = abilities.get(0).getAsJsonObject();
        Assertions.assertEquals("&8Increases Critical Multiplier by &e+25%&8 while socketed.", firstAbility.get("description").getAsString());
        Assertions.assertEquals("Base: 10, Doubled: 20", firstAbility.get("damageText").getAsString());
    }

    @Test
    @DisplayName("Verify fire_rune attaches ignition_strike PassiveAbility and executes 1st, 2nd, 3rd, and 4th hit cycle")
    public void testFireRuneProceduralExecutionCycle() {
        RuneDefinitionLoader runeLoader = RuneDefinitionLoader.INSTANCE;
        RuneDefinition fireRune = runeLoader.getRune("fire_rune");

        Assertions.assertNotNull(fireRune, "fire_rune must be preloaded");
        AbilitiesComponent abilitiesComp = fireRune.getComponent(AbilitiesComponent.class);
        Assertions.assertNotNull(abilitiesComp, "fire_rune must attach abilities via AbilitiesComponent");
        ResourceLocation ignitionId = ResourceLocation.parse("hackersandslashers:ignition_strike");
        Assertions.assertTrue(abilitiesComp.getAbilityIds().contains(ignitionId), "fire_rune must attach ignition_strike");

        Ability loadedAbility = AbilityLoader.INSTANCE.getAbility(ignitionId);
        Assertions.assertNotNull(loadedAbility, "ignition_strike must be loaded");
        Assertions.assertTrue(loadedAbility.isPassive(), "ignition_strike must load as PASSIVE Ability");
        Assertions.assertTrue(loadedAbility.hasEventBlocks(), "ignition_strike must have compiled event blocks");
        ScriptEventBlock hitBlock = loadedAbility.getEventBlock("onAttackHit");
        Assertions.assertNotNull(hitBlock, "onAttackHit block must be compiled");

        ScriptExecutionContext context = new ScriptExecutionContext(
                null, null, null, null, null,
                loadedAbility.staticVariables(),
                loadedAbility.persistentVariables().keySet()
        );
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
    @DisplayName("Verify that RuneDefinition preserves AbilitiesComponent and compiled eventBlocks across sync JSON")
    public void testRuneDefinitionPreservesEventBlocksOnSync() {
        RuneDefinitionLoader loader = RuneDefinitionLoader.INSTANCE;
        RuneDefinition original = loader.getRune("fire_rune");
        Assertions.assertNotNull(original, "Original fire_rune must exist");
        Assertions.assertTrue(original.hasComponent(AbilitiesComponent.class), "fire_rune must carry AbilitiesComponent");

        // Simulate network JSON round-trip for attached abilities
        JsonObject json = original.toJson();
        ResourceLocation id = original.getId();
        RuneDefinition synced = HnsObjectSchema.of(RuneDefinition.class).fromJson(json, id);
        Assertions.assertTrue(synced.hasComponent(AbilitiesComponent.class), "Synced rune must deserialize AbilitiesComponent");
        Assertions.assertTrue(synced.getAttachedAbilityIds().contains(ResourceLocation.parse("hackersandslashers:ignition_strike")));

        // Verify inline eventBlocks preservation during sync merge on a scripted rune
        String inlineScript = """
                static var attack1 = "minecraft:item.firecharge.use"
                augment {
                    setup {
                        type = "RUNE"
                        name = "&cInline Test Rune"
                        colorModifier = "#FF0000"
                    }
                    events {
                        onAttackHit {
                            igniteTarget {
                                duration = 2
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(inlineScript, "inline_test_rune.hns");
        RuneDefinition inlineRune = HnsObjectSchema.of(RuneDefinition.class).fromParsedScript(parsed, ResourceLocation.parse("hackersandslashers:inline_test_rune"));
        inlineRune.populateFromParsedScript(parsed);
        Assertions.assertTrue(inlineRune.hasEventBlocks(), "Inline rune must have compiled event blocks");

        RuneDefinition inlineSynced = HnsObjectSchema.of(RuneDefinition.class).fromJson(inlineRune.toJson(), inlineRune.getId());
        Assertions.assertFalse(inlineSynced.hasEventBlocks(), "JSON deserialized rune has no eventBlocks");
        inlineRune.setName(inlineSynced.name());

        Assertions.assertTrue(inlineRune.hasEventBlocks(), "Original must retain its compiled eventBlocks after sync update");
        Assertions.assertNotNull(inlineRune.getEventBlock("onAttackHit"), "onAttackHit block must still be present");
        Assertions.assertEquals("minecraft:item.firecharge.use", inlineRune.staticVariables().get("attack1"));
    }

    @Test
    @DisplayName("Verify static, local, persistent, and var qualifiers")
    public void testVariableScopingQualifiers() {
        String script = """
                static var global_multiplier = 2.5
                var file_default = 10
                
                combat_item {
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
                    setup {
                        stances {
                            onIdle = "hackersandslashers:sword_idle"
                            onDefense = "hackersandslashers:sword_parry"
                        }
                        moveset {
                            "hackersandslashers:hns_weapon_attack_event" {
                                oneHanded = [
                                    {
                                        attack = "hackersandslashers:sword_slash_1"
                                        hitType = "SLASH"
                                        damageMultiplier = 1.2
                                    }
                                ]
                            }
                        }
                    }
                }
                """;
        JsonObject styleJson = HnsExtensionInterpreter.interpret(styleScript, "sword.hns");
        FightStyle style = HnsObjectSchema.of(FightStyle.class).fromJson(styleJson);
        Assertions.assertNotNull(style);
        Assertions.assertNotNull(style.stances);
        Assertions.assertNotNull(style.moveset);

        String itemScript = """
                combat_item {
                    setup {
                        applyTo {
                            byKeywords = ["sword"]
                        }
                        itemCategory = "WEAPON"
                        weaponCategory = "MELEE"
                        handedness = "ONE_HANDED"
                        weaponStyle = "SWORD"
                        fightstyle = "hackersandslashers:sword"
                    }
                    attributes {
                        "hackersandslashers:critical_multiplier" = 1.5
                    }
                }
                """;
        JsonObject itemJson = HnsExtensionInterpreter.interpret(itemScript, "sword_item.hns");
        CombatItem item = HnsObjectSchema.of(CombatItem.class).fromJson(itemJson);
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
    @DisplayName("Verify that echo_rune attaches double_strike PassiveAbility and double_strike compiles onAttackRelease")
    public void testEchoRuneScriptParsing() {
        ParsedHnsScript parsedRune = HnsExtensionInterpreter.interpretScript(
                getClass().getResourceAsStream("/data/hackersandslashers/scripts/augments/runes/echo_rune.hns"),
                "echo_rune"
        );
        Assertions.assertNotNull(parsedRune);

        RuneDefinition def = HnsObjectSchema.of(RuneDefinition.class).fromParsedScript(
                parsedRune,
                ResourceLocation.fromNamespaceAndPath("hackersandslashers", "echo_rune")
        );
        def.populateFromParsedScript(parsedRune);
        Assertions.assertEquals("&bEcho Rune", def.name());
        ResourceLocation doubleStrikeId = ResourceLocation.parse("hackersandslashers:double_strike");
        Assertions.assertTrue(def.getAttachedAbilityIds().contains(doubleStrikeId), "echo_rune must attach double_strike");

        ParsedHnsScript parsedPassive = HnsExtensionInterpreter.interpretScript(
                getClass().getResourceAsStream("/data/hackersandslashers/scripts/abilities/double_strike.hns"),
                "double_strike"
        );
        Assertions.assertNotNull(parsedPassive);
        Assertions.assertEquals("ability", parsedPassive.rootType());

        Ability passive = HnsObjectSchema.of(Ability.class).fromParsedScript(parsedPassive);
        Assertions.assertNotNull(passive);
        Assertions.assertTrue(passive.isPassive());
        Assertions.assertTrue(passive.hasEventBlocks());
        ScriptEventBlock releaseBlock = passive.getEventBlock("onAttackRelease");
        Assertions.assertNotNull(releaseBlock);
        Assertions.assertFalse(releaseBlock.isEmpty());
    }

    @Test
    @DisplayName("Verify that combat_item attributes with operation='set' parse correctly with isSet=true")
    public void testCombatItemAttributeOperationSet() {
        String script = """
                combat_item {
                    setup {
                        applyTo {
                            byKeywords = ["dagger"]
                        }
                        itemCategory = "WEAPON"
                        weaponCategory = "MELEE"
                        handedness = "ONE_HANDED"
                        weaponStyle = "DAGGER"
                        fightstyle = "hackersandslashers:dagger"
                    }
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
        CombatItem item = HnsObjectSchema.of(CombatItem.class).fromJson(json);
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
                    setup {
                        weaponCategory = "MELEE"
                        weaponStyle = "DAGGER"
                        itemCategory = "WEAPON"
                        handedness = "ONE_HANDED"
                        fightstyle = "hackersandslashers:dagger"
                        applyTo {
                            byIdentifier = ["minecraft:iron_sword", "#c:daggers"]
                            byKeywords = ["dagger", "knife", "sai"]
                        }
                    }
                }
                """;
        JsonObject json = HnsExtensionInterpreter.interpret(script, "apply_to_test.hns");
        CombatItem item = HnsObjectSchema.of(CombatItem.class).fromJson(json);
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

        // Test fallback merging
        CombatItem specificItem = new CombatItem();
        specificItem.weaponStyle = "DAGGER";
        CombatItem merged = specificItem.mergeWith(item);
        Assertions.assertEquals(item.byIdentifier, merged.byIdentifier);
        Assertions.assertEquals(item.byKeywords, merged.byKeywords);

        // Test custom dynamic weapon style for weapon-tool
        String customScript = """
                combat_item {
                    setup {
                        weaponCategory = "MELEE"
                        weaponStyle = "KNIFE"
                        itemCategory = "WEAPON_TOOL"
                        handedness = "ONE_HANDED"
                        applyTo {
                            byKeywords = ["knife"]
                        }
                    }
                }
                """;
        JsonObject customJson = HnsExtensionInterpreter.interpret(customScript, "custom_knife.hns");
        CombatItem customItem = HnsObjectSchema.of(CombatItem.class).fromJson(customJson);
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
        Path fightstylesDir = Paths.get("src/main/resources/data/hackersandslashers/scripts/fightstyles");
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

    @Test
    @DisplayName("Verify that nested step/onPowerAttack events do not leak into root ScriptableObject eventBlocks")
    public void testNestedStepEventsDoNotLeakToRootEventBlocks() throws Exception {
        String swordContent = Files.readString(
                Paths.get("src/main/resources/data/hackersandslashers/scripts/fightstyles/sword.hns"),
                StandardCharsets.UTF_8
        );
        ParsedHnsScript swordParsed = HnsExtensionInterpreter.interpretScript(swordContent, "sword.hns");
        Assertions.assertNotNull(swordParsed);
        Assertions.assertTrue(
                swordParsed.eventBlocks().isEmpty(),
                "sword.hns has no root-level events block, so nested step/power-attack events must not leak to root eventBlocks"
        );

        FightStyle swordStyle = HnsObjectSchema.of(FightStyle.class).fromJson(swordParsed.rootObject());
        Assertions.assertNotNull(swordStyle);
        var attackAction = swordStyle.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
        Assertions.assertNotNull(attackAction);
        Assertions.assertFalse(attackAction.oneHanded.isEmpty());
        var firstStep = attackAction.oneHanded.get(0);
        Assertions.assertTrue(firstStep.events.containsKey("onAttackHit"));
        Assertions.assertNull(firstStep.onPowerAttack);

        String legacyStepScript = """
                fightstyle {
                    setup {
                        stances {}
                        moveset {
                            "hackersandslashers:hns_weapon_attack_event" {
                                oneHanded = [
                                    {
                                        attack = "hackersandslashers:hnsattack_sword_slash1"
                                        onPowerAttack {
                                            attack = "hackersandslashers:hnsattack_sword_thrust"
                                            events {
                                                onCharging {
                                                    applyEnvelopment {
                                                        envelopment = charge_glint
                                                        durationTicks = 19
                                                    }
                                                }
                                                onAttackHit {
                                                    knockback {
                                                        strength = [0.0, 0.05, 0.45]
                                                    }
                                                }
                                            }
                                        }
                                        events {
                                            onAttackHit {
                                                knockback {
                                                    strength = [0.0, 0.02, 0.1]
                                                }
                                            }
                                        }
                                    }
                                ]
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript legacyParsed = HnsExtensionInterpreter.interpretScript(legacyStepScript, "legacy_step.hns");
        Assertions.assertNotNull(legacyParsed);
        Assertions.assertTrue(legacyParsed.eventBlocks().isEmpty());
        FightStyle legacyStyle = HnsObjectSchema.of(FightStyle.class).fromJson(legacyParsed.rootObject());
        var legacyStep = legacyStyle.moveset.actions.get("hackersandslashers:hns_weapon_attack_event").oneHanded.get(0);
        Assertions.assertTrue(legacyStep.events.containsKey("onAttackHit"));
        Assertions.assertFalse(legacyStep.events.containsKey("onCharging"));
        Assertions.assertNotNull(legacyStep.onPowerAttack);
        Assertions.assertTrue(legacyStep.onPowerAttack.events.containsKey("onCharging"));
        Assertions.assertTrue(legacyStep.onPowerAttack.events.containsKey("onAttackHit"));

        String mixedScript = """
                fightstyle {
                    setup {
                        moveset {
                            "hackersandslashers:hns_weapon_attack_event" {
                                oneHanded = [
                                    {
                                        attack = "hackersandslashers:test_slash"
                                        onPowerAttack {
                                            attack = "hackersandslashers:test_thrust"
                                            events {
                                                onAttackRelease {
                                                    applyImpulse {
                                                        xyz = [0.0, 0.0, 1.0]
                                                    }
                                                }
                                            }
                                        }
                                    }
                                ]
                            }
                        }
                    }
                    events {
                        onDefenseStart {
                            playSound {
                                sound = "minecraft:item.shield.block"
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript mixedParsed = HnsExtensionInterpreter.interpretScript(mixedScript, "mixed_scope.hns");
        Assertions.assertNotNull(mixedParsed);
        Assertions.assertTrue(mixedParsed.eventBlocks().containsKey("onDefenseStart"));
        Assertions.assertFalse(mixedParsed.eventBlocks().containsKey("onAttackRelease"));
    }
}