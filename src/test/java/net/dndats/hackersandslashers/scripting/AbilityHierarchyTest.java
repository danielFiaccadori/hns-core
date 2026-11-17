package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.BasicAbility;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.PassiveAbility;
import net.dndats.hackersandslashers.scripting.script_classes.UltimateAbility;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

public class AbilityHierarchyTest {

    @Test
    @DisplayName("Verify Ability is abstract and subclasses implement polymorphic contracts")
    public void testPolymorphicAbilityHierarchy() {
        Assertions.assertTrue(Modifier.isAbstract(Ability.class.getModifiers()), "Ability must be abstract");

        UltimateAbility ult = new UltimateAbility(ResourceLocation.parse("hackersandslashers:test_ult"));
        Assertions.assertEquals("ultimate", ult.getAbilityType());
        Assertions.assertEquals("ultimate", ult.getKeybind());
        Assertions.assertEquals(Ability.AbilityHudFrame.ULTIMATE, ult.getHudFrame());
        Assertions.assertTrue(ult.hasHudSlot());
        Assertions.assertTrue(ult.isActiveTriggerable());

        BasicAbility basic = new BasicAbility(ResourceLocation.parse("hackersandslashers:test_basic"));
        Assertions.assertEquals("basic_ability", basic.getAbilityType());
        Assertions.assertNull(basic.getKeybind());
        Assertions.assertEquals(Ability.AbilityHudFrame.ABILITY, basic.getHudFrame());
        Assertions.assertFalse(basic.hasHudSlot(), "BasicAbility without icon should not expose a HUD slot yet");
        Assertions.assertTrue(basic.isActiveTriggerable());

        PassiveAbility passive = new PassiveAbility(ResourceLocation.parse("hackersandslashers:test_passive"));
        Assertions.assertEquals("passive_ability", passive.getAbilityType());
        passive.setKeybind("ability_1");
        Assertions.assertNull(passive.getKeybind(), "PassiveAbility must always keep keybind null");
        Assertions.assertEquals(Ability.AbilityHudFrame.NONE, passive.getHudFrame());
        Assertions.assertFalse(passive.hasHudSlot());
        Assertions.assertFalse(passive.isActiveTriggerable());
    }

    @Test
    @DisplayName("Verify BasicAbility and PassiveAbility scripts parse without required icon or duration")
    public void testParseBasicAndPassiveScripts() throws Exception {
        String passiveScript = """
                passive_ability {
                    setup {
                        id = "hackersandslashers:ember_aura"
                        keybind = "ability_2"
                    }
                    local var ticks = 0
                    events {
                        onAttackHit {
                            ticks = ticks + 1
                        }
                    }
                }
                """;
        ParsedHnsScript parsedPassive = HnsExtensionParser.parseScript(passiveScript, "ember_aura.hns");
        Assertions.assertEquals("passive_ability", parsedPassive.rootType());

        PassiveAbility passive = PassiveAbility.fromParsedScript(parsedPassive);
        Assertions.assertNotNull(passive);
        Assertions.assertEquals(ResourceLocation.parse("hackersandslashers:ember_aura"), passive.getId());
        Assertions.assertNull(passive.getIcon());
        Assertions.assertNull(passive.getKeybind());
        Assertions.assertEquals(0, passive.getDurationTicks());
        Assertions.assertTrue(passive.hasEventBlocks());

        String basicScript = """
                basic_ability {
                    setup {
                        id = "hackersandslashers:guard_parry"
                        icon = "hackersandslashers:textures/gui/icons/parry.png"
                        keybind = "ability_1"
                        cooldown = 40
                    }
                    events {
                        onAbilityCast {
                            playSound {
                                sound = "minecraft:item.shield.block"
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsedBasic = HnsExtensionParser.parseScript(basicScript, "guard_parry.hns");
        Assertions.assertEquals("basic_ability", parsedBasic.rootType());

        BasicAbility basic = BasicAbility.fromParsedScript(parsedBasic);
        Assertions.assertNotNull(basic);
        Assertions.assertEquals("ability_1", basic.getKeybind());
        Assertions.assertEquals(40, basic.getCooldownTicks());
        Assertions.assertTrue(basic.hasHudSlot());
        Assertions.assertTrue(basic.hasEventBlocks());
    }

    @Test
    @DisplayName("Verify AbilitiesComponent attaches multiple abilities to any ScriptableObject")
    public void testAbilitiesComponentOnMultipleScriptableTypes() throws Exception {
        String weaponScript = """
                combat_item {
                    setup {
                        applyTo {
                            byKeywords = ["katana"]
                        }
                        itemCategory = "WEAPON"
                        handedness = "TWO_HANDED"
                        weaponStyle = "KATANA"
                        fightstyle = "hackersandslashers:katana"
                    }
                    abilities = [
                        "hackersandslashers:ignition_strike",
                        "hackersandslashers:double_strike",
                        "hackersandslashers:ignition_strike"
                    ]
                }
                """;
        ParsedHnsScript parsed = HnsExtensionParser.parseScript(weaponScript, "test_katana.hns");
        CombatItem item = CombatItem.fromJson(parsed.rootObject());
        Assertions.assertTrue(item.hasComponent(AbilitiesComponent.class));

        Collection<ResourceLocation> attached = item.getAttachedAbilityIds();
        Assertions.assertEquals(2, attached.size(), "Duplicate ability IDs should be deduplicated cleanly");
        Assertions.assertTrue(attached.contains(ResourceLocation.parse("hackersandslashers:ignition_strike")));
        Assertions.assertTrue(attached.contains(ResourceLocation.parse("hackersandslashers:double_strike")));
    }

    @Test
    @DisplayName("Verify AbilityLoader preloads built-in ignition_strike, double_strike, and parry PassiveAbilities")
    public void testAbilityLoaderPreloadsBuiltinPassives() throws Exception {
        Ability ignition = AbilityLoader.INSTANCE.getAbility("hackersandslashers:ignition_strike");
        Ability echo = AbilityLoader.INSTANCE.getAbility("double_strike");
        Ability parry = AbilityLoader.INSTANCE.getAbility("hackersandslashers:parry");
        Ability jumpAttack = AbilityLoader.INSTANCE.getAbility("hackersandslashers:jump_attack");

        Assertions.assertInstanceOf(PassiveAbility.class, ignition);
        Assertions.assertInstanceOf(PassiveAbility.class, echo);
        Assertions.assertInstanceOf(PassiveAbility.class, parry);
        Assertions.assertInstanceOf(PassiveAbility.class, jumpAttack);
        Assertions.assertTrue(ignition.hasEventBlocks());
        Assertions.assertTrue(echo.hasEventBlocks());
        Assertions.assertTrue(parry.hasEventBlocks());
        Assertions.assertTrue(jumpAttack.hasEventBlocks());
        Assertions.assertNotNull(parry.getEventBlocks().get("onDefenseHit"));
        Assertions.assertNotNull(jumpAttack.getEventBlocks().get("onAttackInput"));
        Assertions.assertEquals(10.0, ((Number) parry.getStaticVariables().get("parry_window_ticks")).doubleValue());
        Assertions.assertEquals(40.0, ((Number) parry.getStaticVariables().get("stagger_duration_ticks")).doubleValue());
        Assertions.assertEquals("hackersandslashers:hnsattack_one_handed_mace_slam", jumpAttack.getDeclaredParameters().get("attack"));

        Path combatItemsDir = Paths.get("src/main/resources/data/hackersandslashers/combat_items");
        List<Path> combatItemFiles;
        try (Stream<Path> stream = Files.list(combatItemsDir)) {
            combatItemFiles = stream.filter(p -> p.toString().endsWith(".hns")).toList();
        }
        Assertions.assertFalse(combatItemFiles.isEmpty());
        ResourceLocation parryId = ResourceLocation.parse("hackersandslashers:parry");
        for (Path file : combatItemFiles) {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(raw, file.getFileName().toString());
            Assertions.assertNotNull(parsed, "Failed to parse " + file.getFileName());
            CombatItem item = CombatItem.fromJson(parsed.rootObject());
            Assertions.assertTrue(
                    item.getAttachedAbilityIds().contains(parryId),
                    "Base combat_item " + file.getFileName() + " should attach hackersandslashers:parry"
            );
        }
    }
}

