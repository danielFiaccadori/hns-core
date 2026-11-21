package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatEventDispatcher;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.events.CombatEventTrigger;
import net.dndats.hackersandslashers.scripting.events.EventDomain;
import net.dndats.hackersandslashers.scripting.events.EventPhase;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject;
import net.dndats.hackersandslashers.utils.helper.CombatEventParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

public class UltimateAbilityTest {

    @Test
    @DisplayName("Verify that unified 'ability' with type='ULTIMATE' parses into a populated Ability instance")
    public void testParseUltimateScript() throws Exception {
        String script = """
                static var BASE_DAMAGE = 25.0
                
                ability {
                    setup {
                        id = "hackersandslashers:crimson_slash"
                        type = "ULTIMATE"
                        icon = "hackersandslashers:textures/gui/icons/crimson_slash.png"
                        duration = 160
                    }
                    cost {
                        stylePoints = 80
                        consumeAllStyle = true
                        freezeEnergyDecay = true
                    }
                    
                    local var hitCounter = 0
                    
                    events {
                        onAbilityCast {
                            hitCounter = 1
                        }
                        onAbilityTick {
                            hitCounter = hitCounter + 1
                        }
                        onAbilityEnd {
                            hitCounter = 0
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(script, "crimson_slash.hns");
        Assertions.assertNotNull(parsed, "Parsed script should not be null");
        Assertions.assertEquals("ability", parsed.rootType());

        Ability ult = Ability.fromParsedScript(parsed);
        Assertions.assertNotNull(ult, "Ability should not be null");
        Assertions.assertTrue(ult.isUltimate());
        Assertions.assertEquals(ResourceLocation.parse("hackersandslashers:crimson_slash"), ult.getId());
        Assertions.assertEquals(160, ult.getDurationTicks());
        Assertions.assertEquals(80, ult.getRequiredStylePoints());
        Assertions.assertTrue(ult.isConsumeAllStyle());
        Assertions.assertTrue(ult.isFreezeEnergyDecay());

        Assertions.assertTrue(ult.hasEventBlocks());
        Assertions.assertNotNull(ult.getEventBlock("onAbilityCast"));
        Assertions.assertNotNull(ult.getEventBlock("onAbilityTick"));
        Assertions.assertNotNull(ult.getEventBlock("onAbilityEnd"));
        Assertions.assertEquals(25.0, ult.getStaticVariables().get("BASE_DAMAGE"));
    }

    @Test
    @DisplayName("Verify that CombatEventRegistry aliases map correctly for ABILITY lifecycle phases")
    public void testAbilityEventAliases() {
        CombatEventTrigger castTrigger = CombatEventParser.parse("onAbilityCast");
        Assertions.assertNotNull(castTrigger);
        Assertions.assertEquals(CombatEventRegistry.ABILITY, castTrigger.domain());
        Assertions.assertEquals(EventPhase.PRE, castTrigger.phase());

        CombatEventTrigger tickTrigger = CombatEventParser.parse("onAbilityTick");
        Assertions.assertNotNull(tickTrigger);
        Assertions.assertEquals(CombatEventRegistry.ABILITY, tickTrigger.domain());
        Assertions.assertEquals(EventPhase.DURING, tickTrigger.phase());

        CombatEventTrigger endTrigger = CombatEventParser.parse("onAbilityEnd");
        Assertions.assertNotNull(endTrigger);
        Assertions.assertEquals(CombatEventRegistry.ABILITY, endTrigger.domain());
        Assertions.assertEquals(EventPhase.POST, endTrigger.phase());

        CombatEventTrigger ultCastTrigger = CombatEventParser.parse("onUltimateCast");
        Assertions.assertNotNull(ultCastTrigger);
        Assertions.assertEquals(CombatEventRegistry.ABILITY, ultCastTrigger.domain());
        Assertions.assertEquals(EventPhase.PRE, ultCastTrigger.phase());

        CombatEventTrigger ultTickTrigger = CombatEventParser.parse("onUltimateTick");
        Assertions.assertNotNull(ultTickTrigger);
        Assertions.assertEquals(CombatEventRegistry.ABILITY, ultTickTrigger.domain());
        Assertions.assertEquals(EventPhase.DURING, ultTickTrigger.phase());

        CombatEventTrigger ultEndTrigger = CombatEventParser.parse("onUltimateEnd");
        Assertions.assertNotNull(ultEndTrigger);
        Assertions.assertEquals(CombatEventRegistry.ABILITY, ultEndTrigger.domain());
        Assertions.assertEquals(EventPhase.POST, ultEndTrigger.phase());
    }

    @Test
    @DisplayName("Verify that AbilityLoader stores and retrieves registered ULTIMATE abilities")
    public void testUltimateLoaderRegistration() {
        AbilityLoader loader = AbilityLoader.INSTANCE;
        ResourceLocation id = ResourceLocation.parse("test:loader_ult");

        Ability ability = new Ability(id, AbilityType.ULTIMATE);
        ability.setDurationTicks(200);
        ability.setRequiredStylePoints(100);

        loader.registerAbility(ability);
        Assertions.assertEquals(ability, loader.getAbility(id));
        Assertions.assertTrue(loader.hasAbility(id));
        Assertions.assertTrue(loader.getAbilitiesByType(AbilityType.ULTIMATE).contains(ability));
    }

    @Test
    @DisplayName("Verify that FightStyle and CombatItem correctly preserve ultimateId field")
    public void testUltimateBinding() {
        ResourceLocation ultId = ResourceLocation.parse("hackersandslashers:test_ult");

        FightStyle style = new FightStyle();
        style.ultimateId = ultId;

        CombatItem converted = style.toCombatItem();
        Assertions.assertEquals(ultId, converted.ultimateId);

        CombatItem customItem = new CombatItem();
        CombatItem merged = customItem.mergeWith(converted);
        Assertions.assertEquals(ultId, merged.ultimateId);
    }

    @Test
    @DisplayName("Verify that unified Ability supports icon property from script")
    public void testAbilityIconSupport() throws Exception {
        String script = """
                ability {
                    setup {
                        id = "hackersandslashers:katana_ultimate"
                        type = "ULTIMATE"
                        icon = "hackersandslashers:textures/gui/icons/katana_ultimate.png"
                        duration = 100
                    }
                    requiredStylePoints = 100
                }
                """;
        ParsedHnsScript parsed = HnsExtensionParser.parseScript(script, "katana_ultimate.hns");
        Ability ult = Ability.fromParsedScript(parsed);
        Assertions.assertNotNull(ult);
        Assertions.assertTrue(ult.isUltimate());
        Assertions.assertEquals("hackersandslashers:textures/gui/icons/katana_ultimate.png", ult.getIcon());
        Assertions.assertEquals("hackersandslashers:textures/gui/icons/katana_ultimate.png", ult.icon());
    }

    @Test
    @DisplayName("Verify that TooltipAbility deserializes icon and integrates with tooltipItemAbilities")
    public void testTooltipAbilityIcon() throws Exception {
        String jsonStr = """
                {
                    "icon": "hackersandslashers:textures/gui/icons/double_strike.png",
                    "abilityTitle": "&bDouble Strike",
                    "abilityDescription": "&7Description here"
                }
                """;
        JsonObject json = JsonParser.parseString(jsonStr).getAsJsonObject();
        ItemScriptableObject.TooltipAbility tooltipAbility = ItemScriptableObject.TooltipAbility.fromJson(json);
        Assertions.assertEquals("hackersandslashers:textures/gui/icons/double_strike.png", tooltipAbility.icon);
        Assertions.assertEquals("&bDouble Strike", tooltipAbility.abilityTitle);
    }
}
