package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatEventDispatcher;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.events.EventDomain;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.TooltipEntry;
import net.dndats.hnscript.utils.helper.CombatEventParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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

        Ability ult = HnsObjectSchema.of(Ability.class).fromParsedScript(parsed);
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
    @DisplayName("Verify that FightStyle and CombatItem preserve attached Ultimate abilities across conversion and mergeWith")
    public void testUltimateBinding() {
        ResourceLocation ultId = ResourceLocation.parse("hackersandslashers:test_ult");

        FightStyle style = new FightStyle();
        style.addComponent(new AbilitiesComponent(List.of(ultId)));

        CombatItem converted = style.toCombatItem();
        Assertions.assertTrue(converted.getAttachedAbilityIds().contains(ultId));

        CombatItem customItem = new CombatItem();
        customItem.addComponent(new AbilitiesComponent(List.of(ultId)));
        CombatItem merged = customItem.mergeWith(converted);
        Assertions.assertTrue(merged.getAttachedAbilityIds().contains(ultId));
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
        Ability ult = HnsObjectSchema.of(Ability.class).fromParsedScript(parsed);
        Assertions.assertNotNull(ult);
        Assertions.assertTrue(ult.isUltimate());
        Assertions.assertEquals("hackersandslashers:textures/gui/icons/katana_ultimate.png", ult.getIcon());
        Assertions.assertEquals("hackersandslashers:textures/gui/icons/katana_ultimate.png", ult.icon());
    }

    @Test
    @DisplayName("Verify that TooltipEntry deserializes icon, title, and description (plus legacy aliases)")
    public void testTooltipAbilityIcon() throws Exception {
        String genericJsonStr = """
                {
                    "icon": "hackersandslashers:textures/gui/icons/double_strike.png",
                    "title": "&bDouble Strike",
                    "description": "&7Description here"
                }
                """;
        TooltipEntry genericEntry = HnsComponentSchema.of(TooltipEntry.class)
                .instantiateAndPopulate(JsonParser.parseString(genericJsonStr).getAsJsonObject(), null);
        Assertions.assertEquals("hackersandslashers:textures/gui/icons/double_strike.png", genericEntry.icon);
        Assertions.assertEquals("&bDouble Strike", genericEntry.title);
        Assertions.assertEquals("&7Description here", genericEntry.description);

        String legacyJsonStr = """
                {
                    "icon": "hackersandslashers:textures/gui/icons/double_strike.png",
                    "abilityTitle": "&bLegacy Title",
                    "abilityDescription": "&7Legacy Desc"
                }
                """;
        TooltipEntry legacyEntry = HnsComponentSchema.of(TooltipEntry.class)
                .instantiateAndPopulate(JsonParser.parseString(legacyJsonStr).getAsJsonObject(), null);
        Assertions.assertEquals("&bLegacy Title", legacyEntry.title);
        Assertions.assertEquals("&7Legacy Desc", legacyEntry.description);
    }

    @Test
    @DisplayName("Ability tooltip definitions resolve from abilities/ultimates while parry and jump_attack stay hidden by default")
    public void testAbilityDefinedTooltipsAndDefaultHiding() throws Exception {
        String greatswordRaw = Files.readString(
                Path.of("src/main/resources/data/hackersandslashers/scripts/combat_items/greatsword.hns"),
                StandardCharsets.UTF_8);
        String greatswordUltRaw = Files.readString(
                Path.of("src/main/resources/data/hackersandslashers/scripts/ultimates/greatsword/greatsword_ultimate.hns"),
                StandardCharsets.UTF_8);

        CombatItem greatsword = HnsObjectSchema.of(CombatItem.class).fromJson(
                HnsExtensionParser.parseScript(greatswordRaw, "greatsword.hns").rootObject());
        Ability greatswordUlt = HnsObjectSchema.of(Ability.class).fromParsedScript(
                HnsExtensionParser.parseScript(greatswordUltRaw, "greatsword_ultimate.hns"));

        Assertions.assertNotNull(greatswordUlt);
        Assertions.assertTrue(greatsword.getAttachedAbilityIds().contains(greatswordUlt.getId()),
                "greatsword.hns should attach greatsword_ultimate via abilities");
        Assertions.assertEquals("&bUltimate", greatswordUlt.getTitle());
        Assertions.assertTrue(greatswordUlt.shouldDisplayInTooltip());

        Ability parry = AbilityLoader.INSTANCE.getAbility("parry");
        Ability jumpAttack = AbilityLoader.INSTANCE.getAbility("jump_attack");
        Assertions.assertNotNull(parry);
        Assertions.assertNotNull(jumpAttack);
        Assertions.assertFalse(parry.shouldDisplayInTooltip(), "parry must stay hidden in tooltips by default");
        Assertions.assertFalse(jumpAttack.shouldDisplayInTooltip(), "jump_attack must stay hidden in tooltips by default");

        String bleedingPassiveHns = """
                ability {
                    setup {
                        id = "testpack:bleeding_edge"
                        type = "PASSIVE"
                        description {
                            icon = "testpack:textures/gui/bleeding_edge.png"
                            title = "&cBleeding Edge"
                            description = "&7Applies bleed for &e{bleedStacks}x&7 stacks."
                        }
                        param var bleedStacks = 2
                    }
                }
                """;
        Ability bleedingPassive = HnsObjectSchema.of(Ability.class).fromParsedScript(
                HnsExtensionParser.parseScript(bleedingPassiveHns, "bleeding_edge.hns"));
        Assertions.assertNotNull(bleedingPassive.getTooltipEntry());

        String suppressedHns = """
                ability {
                    setup {
                        id = "testpack:suppressed_passive"
                        type = "PASSIVE"
                        description {
                            title = "&7Internal"
                            description = "&7Should stay hidden"
                        }
                        showInTooltip = false
                    }
                }
                """;
        Ability suppressed = HnsObjectSchema.of(Ability.class).fromParsedScript(
                HnsExtensionParser.parseScript(suppressedHns, "suppressed_passive.hns"));
        Assertions.assertFalse(suppressed.shouldDisplayInTooltip());

        Ability prevGreatswordUlt = AbilityLoader.INSTANCE.getAbility(greatswordUlt.getId());
        AbilityLoader.INSTANCE.registerAbility(greatswordUlt);
        AbilityLoader.INSTANCE.registerAbility(bleedingPassive);
        AbilityLoader.INSTANCE.registerAbility(suppressed);
        try {
            greatsword.addComponent(AbilitiesComponent.ofEntries(List.of(
                    new AbilitiesComponent.AbilityEntry(ResourceLocation.parse("hackersandslashers:parry"), Map.of()),
                    new AbilitiesComponent.AbilityEntry(ResourceLocation.parse("hackersandslashers:jump_attack"), Map.of()),
                    new AbilitiesComponent.AbilityEntry(bleedingPassive.getId(), Map.of("bleedStacks", 5)),
                    new AbilitiesComponent.AbilityEntry(greatswordUlt.getId(), Map.of()),
                    new AbilitiesComponent.AbilityEntry(suppressed.getId(), Map.of())
            )));

            List<TooltipEntry> resolved = AbilityHelper.resolveItemTooltipAbilities(greatsword);
            Assertions.assertEquals(2, resolved.size(),
                    "Only bleeding_edge passive and greatsword_ultimate should appear; parry, jump_attack, and suppressed stay hidden");
            Assertions.assertEquals("&cBleeding Edge", resolved.get(0).title);
            Assertions.assertEquals("&7Applies bleed for &e5x&7 stacks.", resolved.get(0).description);
            Assertions.assertEquals("testpack:textures/gui/bleeding_edge.png", resolved.get(0).icon);
            Assertions.assertEquals("&bUltimate", resolved.get(1).title);
            Assertions.assertEquals("data/hackersandslashers/scripts/ultimates/greatsword/greatsword_ultimate_icon.png", resolved.get(1).icon);
        } finally {
            AbilityLoader.INSTANCE.abilities.remove(bleedingPassive.getId());
            AbilityLoader.INSTANCE.abilities.remove(suppressed.getId());
            if (prevGreatswordUlt != null) {
                AbilityLoader.INSTANCE.registerAbility(prevGreatswordUlt);
            } else {
                AbilityLoader.INSTANCE.abilities.remove(greatswordUlt.getId());
            }
        }
    }

    @Test
    @DisplayName("hitstop action and critical_hits.hns global event emitter parse cleanly")
    public void testHitstopActionAndCriticalHitsEmitter() throws Exception {
        String script = """
                ability {
                    setup {
                        id = "testpack:hitstop_probe"
                        type = "PASSIVE"
                    }
                    events {
                        onAttackHit {
                            hitstop {
                                ticks = 6
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionParser.parseScript(script, "hitstop_probe.hns");
        Assertions.assertNotNull(parsed);
        Ability parsedAbility = HnsObjectSchema.of(Ability.class).fromParsedScript(parsed);
        Assertions.assertNotNull(parsedAbility);
        Assertions.assertNotNull(parsedAbility.getEventBlock("onAttackHit"));

        Path critEmitterPath = Path.of("src/main/resources/data/hackersandslashers/scripts/event_emitters/critical_hits.hns");
        String critSource = Files.readString(critEmitterPath, StandardCharsets.UTF_8);
        ParsedHnsScript critParsed = HnsExtensionParser.parseScript(critSource, critEmitterPath.toString());
        Assertions.assertNotNull(critParsed);
        Assertions.assertTrue(critParsed.eventBlocks().containsKey("onAttackHit"));
    }

    @Test
    @DisplayName("power_attack passive, rapier fightstyle, rapier_ultimate, and redirected flurry style parse cleanly and swap hold listeners")
    public void testPowerAttackDecouplingAndRapierUltimateRedirect() throws Exception {
        Path powerAttackPath = Path.of("src/main/resources/data/hackersandslashers/scripts/abilities/power_attack.hns");
        Path rapierItemPath = Path.of("src/main/resources/data/hackersandslashers/scripts/combat_items/rapier.hns");
        Path rapierStylePath = Path.of("src/main/resources/data/hackersandslashers/scripts/fightstyles/rapier.hns");
        Path rapierUltPath = Path.of("src/main/resources/data/hackersandslashers/scripts/ultimates/rapier/rapier_ultimate.hns");
        Path rapierUltStylePath = Path.of("src/main/resources/data/hackersandslashers/scripts/ultimates/rapier/rapier_ultimate_style.hns");

        Ability powerAttack = HnsObjectSchema.of(Ability.class).fromParsedScript(
                HnsExtensionParser.parseScript(Files.readString(powerAttackPath, StandardCharsets.UTF_8), powerAttackPath.toString()));
        CombatItem rapierItem = HnsObjectSchema.of(CombatItem.class).fromParsedScript(
                HnsExtensionParser.parseScript(Files.readString(rapierItemPath, StandardCharsets.UTF_8), rapierItemPath.toString()));
        FightStyle rapierStyle = HnsObjectSchema.of(FightStyle.class).fromParsedScript(
                HnsExtensionParser.parseScript(Files.readString(rapierStylePath, StandardCharsets.UTF_8), rapierStylePath.toString()));
        Ability rapierUltimate = HnsObjectSchema.of(Ability.class).fromParsedScript(
                HnsExtensionParser.parseScript(Files.readString(rapierUltPath, StandardCharsets.UTF_8), rapierUltPath.toString()));
        FightStyle rapierUltStyle = HnsObjectSchema.of(FightStyle.class).fromParsedScript(
                HnsExtensionParser.parseScript(Files.readString(rapierUltStylePath, StandardCharsets.UTF_8), rapierUltStylePath.toString()));

        Assertions.assertNotNull(powerAttack);
        Assertions.assertTrue(powerAttack.isPassive());
        Assertions.assertFalse(powerAttack.shouldDisplayInTooltip());
        Assertions.assertNotNull(powerAttack.getEventBlock("onAttackHoldStart"));
        Assertions.assertNotNull(powerAttack.getEventBlock("onAttackHolding"));
        Assertions.assertNotNull(powerAttack.getEventBlock("onAttackHoldRelease"));
        Assertions.assertNotNull(powerAttack.getEventBlock("onAttackRelease"));
        Assertions.assertNotNull(powerAttack.getEventBlock("onAttackHit"));

        Assertions.assertNotNull(rapierItem);
        Assertions.assertTrue(rapierItem.getAttachedAbilityIds().contains(ResourceLocation.parse("hackersandslashers:rapier_ultimate")));
        Assertions.assertTrue(rapierItem.getAttachedAbilityIds().contains(ResourceLocation.parse("hackersandslashers:power_attack")));

        Assertions.assertNotNull(rapierStyle);
        Assertions.assertTrue(rapierStyle.getAttachedAbilityIds().isEmpty());
        Assertions.assertTrue(rapierStyle.moveset.actions.get("hackersandslashers:hns_weapon_attack_event").oneHanded
                .stream().noneMatch(step -> step.onPowerAttack != null));

        Assertions.assertNotNull(rapierUltimate);
        Assertions.assertTrue(rapierUltimate.isUltimate());
        Assertions.assertEquals(100, rapierUltimate.getDurationTicks());
        Assertions.assertEquals(100, rapierUltimate.getRequiredStylePoints());
        Assertions.assertNotNull(rapierUltimate.getTooltipEntry());
        Assertions.assertEquals("data/hackersandslashers/scripts/ultimates/rapier/rapier_ultimate_icon.png",
                rapierUltimate.getTooltipEntry().icon);
        Assertions.assertNotNull(rapierUltimate.getEventBlock("onAbilityCast"));
        Assertions.assertNotNull(rapierUltimate.getEventBlock("onAbilityEnd"));

        Assertions.assertNotNull(rapierUltStyle);
        Assertions.assertTrue(rapierUltStyle.hasEventBlocks());
        Assertions.assertNotNull(rapierUltStyle.getEventBlock("onAttackHoldStart"));
        Assertions.assertNotNull(rapierUltStyle.getEventBlock("onAttackHolding"));
        var ultSteps = rapierUltStyle.moveset.actions.get("hackersandslashers:hns_weapon_attack_event").oneHanded;
        Assertions.assertFalse(ultSteps.isEmpty());
        for (int i = 0; i < ultSteps.size(); i++) {
            Assertions.assertTrue(ultSteps.get(i).moveId.startsWith("hackersandslashers:hnsattack_rapier_fast_thrust"));
            Assertions.assertEquals(1.0f, ultSteps.get(i).haste);
        }

        // Verify generic hold & release event triggers resolve cleanly in CombatEventRegistry
        CombatEventTrigger holdStart = CombatEventParser.parse("onAttackHoldStart");
        CombatEventTrigger holdDuring = CombatEventParser.parse("onAttackHolding");
        CombatEventTrigger holdRelease = CombatEventParser.parse("onAttackHoldRelease");
        Assertions.assertNotNull(holdStart);
        Assertions.assertNotNull(holdDuring);
        Assertions.assertNotNull(holdRelease);
        Assertions.assertTrue(holdStart.matches(CombatEventRegistry.CHARGE, EventPhase.PRE));
        Assertions.assertTrue(holdDuring.matches(CombatEventRegistry.CHARGE, EventPhase.DURING));
        Assertions.assertTrue(holdRelease.matches(CombatEventRegistry.CHARGE, EventPhase.POST));
        Assertions.assertTrue(CombatEventRegistry.ATTACK.hasParameter(EventPhase.POST, "attackTag"));
        Assertions.assertTrue(CombatEventRegistry.ATTACK.hasParameter(EventPhase.POST, "isPowerAttack"));
        Assertions.assertTrue(CombatEventRegistry.CHARGE.hasParameter(EventPhase.PRE, "energy"));
        Assertions.assertTrue(CombatEventRegistry.CHARGE.hasParameter(EventPhase.PRE, "isDualWielding"));

        // Verify FightStyleManager redirection & null-safe dispatcher fallback
        ResourceLocation ultStyleId = ResourceLocation.parse("hackersandslashers:rapier_ultimate_style");
        FightStyle prevUltStyle = FightStyleLoader.INSTANCE.getStyle(ultStyleId);
        Ability prevPowerAttack = AbilityLoader.INSTANCE.getAbility(powerAttack.getId());
        AbilityLoader.INSTANCE.registerAbility(powerAttack);
        FightStyleLoader.INSTANCE.fightStyles.put(ultStyleId, rapierUltStyle);

        UUID playerUuid = UUID.randomUUID();
        FightStyleManager.clearPlayer(playerUuid);

        try {
            Assertions.assertFalse(CombatEventDispatcher.hasScriptedHoldListeners(null, null));
            Assertions.assertTrue(FightStyleManager.setRedirectedStyle(playerUuid, ultStyleId));
            Assertions.assertEquals(ultStyleId, FightStyleManager.getRedirectedStyle(playerUuid));
            FightStyleManager.clearPlayer(playerUuid);
            Assertions.assertNull(FightStyleManager.getRedirectedStyle(playerUuid));
        } finally {
            FightStyleManager.clearPlayer(playerUuid);
            if (prevUltStyle != null) {
                FightStyleLoader.INSTANCE.fightStyles.put(ultStyleId, prevUltStyle);
            } else {
                FightStyleLoader.INSTANCE.fightStyles.remove(ultStyleId);
            }
            if (prevPowerAttack != null) {
                AbilityLoader.INSTANCE.registerAbility(prevPowerAttack);
            } else {
                AbilityLoader.INSTANCE.abilities.remove(powerAttack.getId());
            }
        }
    }
}
