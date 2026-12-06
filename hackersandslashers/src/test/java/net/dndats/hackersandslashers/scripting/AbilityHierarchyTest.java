package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.client.gui.HudContextCondition;
import net.dndats.hackersandslashers.handlers.HnsCombatBootstrap;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.components.AbilityHudComponent;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

public class AbilityHierarchyTest {

    @Test
    @DisplayName("Verify unified Ability and AbilityType implement polymorphic contracts cleanly")
    public void testPolymorphicAbilityHierarchy() {
        Ability ult = new Ability(ResourceLocation.parse("hackersandslashers:test_ult"), AbilityType.ULTIMATE);
        Assertions.assertEquals("ultimate", ult.getAbilityType());
        Assertions.assertEquals(AbilityType.ULTIMATE, ult.getType());
        Assertions.assertEquals("ultimate", ult.getKeybind());
        Assertions.assertEquals(Ability.AbilityHudFrame.ULTIMATE, ult.getHudFrame());
        Assertions.assertTrue(ult.hasHudSlot());
        Assertions.assertTrue(ult.isActiveTriggerable());
        Assertions.assertEquals(100, ult.getRequiredStylePoints());

        Ability active = new Ability(ResourceLocation.parse("hackersandslashers:test_basic"), AbilityType.ACTIVE);
        Assertions.assertEquals("active", active.getAbilityType());
        Assertions.assertEquals(AbilityType.ACTIVE, active.getType());
        Assertions.assertNull(active.getKeybind());
        Assertions.assertEquals(Ability.AbilityHudFrame.ABILITY, active.getHudFrame());
        Assertions.assertFalse(active.hasHudSlot(), "Active Ability without icon should not expose a HUD slot yet");
        Assertions.assertTrue(active.isActiveTriggerable());

        Ability passive = new Ability(ResourceLocation.parse("hackersandslashers:test_passive"), AbilityType.PASSIVE);
        Assertions.assertEquals("passive", passive.getAbilityType());
        Assertions.assertEquals(AbilityType.PASSIVE, passive.getType());
        passive.setKeybind("ability_1");
        Assertions.assertNull(passive.getKeybind(), "Passive Ability must always keep keybind null");
        Assertions.assertEquals(Ability.AbilityHudFrame.NONE, passive.getHudFrame());
        Assertions.assertFalse(passive.hasHudSlot());
        Assertions.assertFalse(passive.isActiveTriggerable());
    }

    @Test
    @DisplayName("Verify unified active and passive ability scripts parse without required icon or duration")
    public void testParseBasicAndPassiveScripts() throws Exception {
        String passiveScript = """
                ability {
                    setup {
                        id = "hackersandslashers:ember_aura"
                        type = "PASSIVE"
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
        Assertions.assertEquals("ability", parsedPassive.rootType());

        Ability passive = HnsObjectSchema.of(Ability.class).fromParsedScript(parsedPassive);
        Assertions.assertNotNull(passive);
        Assertions.assertTrue(passive.isPassive());
        Assertions.assertEquals(ResourceLocation.parse("hackersandslashers:ember_aura"), passive.getId());
        Assertions.assertNull(passive.getIcon());
        Assertions.assertNull(passive.getKeybind());
        Assertions.assertEquals(0, passive.getDurationTicks());
        Assertions.assertTrue(passive.hasEventBlocks());

        String activeScript = """
                ability {
                    setup {
                        id = "hackersandslashers:guard_parry"
                        type = "ACTIVE"
                        icon = "hackersandslashers:textures/gui/icons/parry.png"
                        keybind = "ability_1"
                        cooldownTicks = 40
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
        ParsedHnsScript parsedBasic = HnsExtensionParser.parseScript(activeScript, "guard_parry.hns");
        Assertions.assertEquals("ability", parsedBasic.rootType());

        Ability basic = HnsObjectSchema.of(Ability.class).fromParsedScript(parsedBasic);
        Assertions.assertNotNull(basic);
        Assertions.assertTrue(basic.isActive());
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
                        weaponCategory = "MELEE"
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
        CombatItem item = HnsObjectSchema.of(CombatItem.class).fromJson(parsed.rootObject());
        Assertions.assertTrue(item.hasComponent(AbilitiesComponent.class));

        Collection<ResourceLocation> attached = item.getAttachedAbilityIds();
        Assertions.assertEquals(2, attached.size(), "Duplicate ability IDs should be deduplicated cleanly");
        Assertions.assertTrue(attached.contains(ResourceLocation.parse("hackersandslashers:ignition_strike")));
        Assertions.assertTrue(attached.contains(ResourceLocation.parse("hackersandslashers:double_strike")));
    }

    @Test
    @DisplayName("Verify AbilityLoader preloads built-in ignition_strike, double_strike, parry, and jump_attack passive abilities")
    public void testAbilityLoaderPreloadsBuiltinPassives() throws Exception {
        Ability ignition = AbilityLoader.INSTANCE.getAbility("hackersandslashers:ignition_strike");
        Ability echo = AbilityLoader.INSTANCE.getAbility("double_strike");
        Ability parry = AbilityLoader.INSTANCE.getAbility("hackersandslashers:parry");
        Ability jumpAttack = AbilityLoader.INSTANCE.getAbility("hackersandslashers:jump_attack");

        Assertions.assertNotNull(ignition);
        Assertions.assertNotNull(echo);
        Assertions.assertNotNull(parry);
        Assertions.assertNotNull(jumpAttack);
        Assertions.assertTrue(ignition.isPassive());
        Assertions.assertTrue(echo.isPassive());
        Assertions.assertTrue(parry.isPassive());
        Assertions.assertTrue(jumpAttack.isPassive());
        Assertions.assertTrue(ignition.hasEventBlocks());
        Assertions.assertTrue(echo.hasEventBlocks());
        Assertions.assertTrue(parry.hasEventBlocks());
        Assertions.assertTrue(jumpAttack.hasEventBlocks());
        Assertions.assertNotNull(parry.getEventBlocks().get("onDefenseHit"));
        Assertions.assertNotNull(jumpAttack.getEventBlocks().get("onAttackInput"));
        Assertions.assertEquals(10.0, ((Number) parry.getStaticVariables().get("parry_window_ticks")).doubleValue());
        Assertions.assertEquals(40.0, ((Number) parry.getStaticVariables().get("stagger_duration_ticks")).doubleValue());
        Assertions.assertEquals("hackersandslashers:hnsattack_one_handed_mace_slam", jumpAttack.getDeclaredParameters().get("attack"));

        Path combatItemsDir = Paths.get("src/main/resources/data/hackersandslashers/scripts/combat_items");
        List<Path> combatItemFiles;
        try (Stream<Path> stream = Files.list(combatItemsDir)) {
            combatItemFiles = stream.filter(p -> p.toString().endsWith(".hns")).toList();
        }
        Assertions.assertFalse(combatItemFiles.isEmpty());
        for (Path itemFile : combatItemFiles) {
            String raw = Files.readString(itemFile, StandardCharsets.UTF_8);
            Assertions.assertNotNull(HnsExtensionParser.parseScript(raw, itemFile.getFileName().toString()));
        }
    }

    @Test
    @DisplayName("Verify contextual AbilityHudComponent binds bash and power_attack replacement contracts cleanly")
    public void testContextualAbilityHudComponent() {
        new HnsCombatBootstrap().bootstrap();
        AbilityLoader.INSTANCE.loadBuiltinFallbackAbilities();

        Ability bash = AbilityLoader.INSTANCE.getAbility("hackersandslashers:bash");
        Assertions.assertNotNull(bash, "bash must be preloaded");
        AbilityHudComponent bashHud = bash.getComponent(AbilityHudComponent.class);
        Assertions.assertNotNull(bashHud, "bash must attach AbilityHudComponent");
        Assertions.assertTrue(bashHud.isShowInHud());
        Assertions.assertEquals(HudContextCondition.IS_GUARDING, HudContextCondition.fromString(bashHud.getCondition()));
        Assertions.assertEquals("defense", bashHud.getReplacesSlot());
        Assertions.assertFalse(bashHud.shouldShowKeybind(bash));
        Assertions.assertEquals("last_bash_tick", bashHud.getCooldownVar());
        Assertions.assertEquals("cooldownTicks", bashHud.getCooldownParam());

        Ability powerAttack = AbilityLoader.INSTANCE.getAbility("hackersandslashers:power_attack");
        Assertions.assertNotNull(powerAttack, "power_attack must be preloaded");
        AbilityHudComponent paHud = powerAttack.getComponent(AbilityHudComponent.class);
        Assertions.assertNotNull(paHud, "power_attack must attach AbilityHudComponent");
        Assertions.assertTrue(paHud.isShowInHud());
        Assertions.assertEquals(HudContextCondition.IS_HOLDING_ATTACK, HudContextCondition.fromString(paHud.getCondition()));
        Assertions.assertEquals("power_attack", paHud.getActiveAttackTag());
        Assertions.assertEquals("basic_attack", paHud.getReplacesSlot());
        Assertions.assertTrue(paHud.shouldShowKeybind(powerAttack));
        Assertions.assertFalse(powerAttack.shouldDisplayInTooltip());
        Assertions.assertEquals(HudContextCondition.NEVER, HudContextCondition.fromString("never"));
    }
}
