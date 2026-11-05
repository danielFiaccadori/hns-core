package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser.HnsParseException;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.CombatScript;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.utils.helper.HnsParserHelper;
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

public class HnsExtensionInterpreterTest {

    @Test
    @DisplayName("Verify that .hns script with unquoted keys, comments, events, and dot notation parses into valid JsonObject")
    public void testInterpretHnsScript() {
        String hnsScript = """
                # Top level comment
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
    @Disabled("Awaiting implementation of variables and conditionals micro-AST engine")
    @DisplayName("Verify that RuneDefinitionLoader preloads fire_rune from .hns file correctly")
    public void testRuneDefinitionLoaderPreloadsFireRune() {
        RuneDefinitionLoader loader = RuneDefinitionLoader.INSTANCE;
        RuneDefinition fireRune = loader.getRune("fire_rune");

        Assertions.assertNotNull(fireRune, "fire_rune should be preloaded from .hns");
        Assertions.assertEquals("Fire Rune", fireRune.name());
        Assertions.assertEquals(0xFFFF0000, fireRune.colorModifier());
        Assertions.assertEquals(1, fireRune.tooltipAbilities().size());
        Assertions.assertEquals("&cIgnition Strike", fireRune.tooltipAbilities().get(0).abilityTitle);
        Assertions.assertNotNull(fireRune.events(), "events should be parsed");
        Assertions.assertFalse(fireRune.events().isEmpty(), "events should not be empty");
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
                stances.onDash = "one_handed_dash"
                stances.onVault = "roll_front"
                used_hand = RIGHT
                followCursorDirection = true
                xyz = [0.0, -0.25, 0.5]
                "hackersandslashers:hns_weapon_attack_event" {
                    damage_multiplier = 2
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
            // fire_rune.hns contains experimental variable and conditional syntax awaiting AST engine
            if (file.toString().contains("fire_rune.hns")) {
                continue;
            }
            String content = Files.readString(file, StandardCharsets.UTF_8);
            JsonObject json = HnsExtensionInterpreter.interpret(content, file.getFileName().toString());
            Assertions.assertNotNull(json, "Failed to parse " + file);

            if (file.toString().contains("combat_scripts")) {
                CombatScript script = CombatScript.fromJson(json);
                Assertions.assertNotNull(script, "CombatScript should build for " + file);
            } else if (file.toString().contains("fightstyles")) {
                FightStyle style = FightStyle.fromJson(json);
                Assertions.assertNotNull(style, "FightStyle should build for " + file);
            }
        }
    }
}
