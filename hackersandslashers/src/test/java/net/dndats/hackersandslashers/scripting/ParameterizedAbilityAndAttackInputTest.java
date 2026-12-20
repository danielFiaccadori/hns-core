package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientScriptActionBridge;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.events.ExecutionSide;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public class ParameterizedAbilityAndAttackInputTest {

    private Map<ResourceLocation, Ability> savedAbilities;

    @BeforeEach
    public void saveState() {
        this.savedAbilities = new HashMap<>(AbilityLoader.INSTANCE.abilities);
        ClientScriptActionBridge.Holder.register(null);
    }

    @AfterEach
    public void restoreState() {
        AbilityLoader.INSTANCE.abilities.clear();
        AbilityLoader.INSTANCE.abilities.putAll(this.savedAbilities);
        ClientScriptActionBridge.Holder.register(null);
    }

    @Test
    @DisplayName("Ability setup declares param var defaults and attaches via prefixed '\"id\" { ... }' blocks")
    public void testParameterizedAbilitySetupAndAttachmentSyntax() throws Exception {
        String customAbilityHns = """
                ability {
                    setup {
                        id = "hackersandslashers:test_param_slam"
                        type = "PASSIVE"
                        param var attack = "hackersandslashers:default_slam"
                        param var damageMultiplier = 1.5
                        param var knockback = [0.0, -0.5, 0.2]
                    }
                    events {
                        onAttackInput {
                            if (event.isJumping && !event.isMounted) {
                                performAttack {
                                    attack = attack
                                    damageMultiplier = damageMultiplier
                                    tag = "test_slam"
                                }
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsedAbility = HnsExtensionParser.parseScript(customAbilityHns, "test_param_slam.hns");
        Ability ability = HnsObjectSchema.of(Ability.class).fromParsedScript(parsedAbility);

        Assertions.assertEquals("hackersandslashers:default_slam", ability.getDeclaredParameters().get("attack"));
        Assertions.assertEquals(1.5, ((Number) ability.getDeclaredParameters().get("damageMultiplier")).doubleValue(), 0.001);
        Assertions.assertInstanceOf(List.class, ability.getDeclaredParameters().get("knockback"));

        String itemHns = """
                combat_item {
                    setup {
                        applyTo { byKeywords = ["mace"] }
                        fightstyle = "hackersandslashers:mace"
                        weaponCategory = "MELEE"
                        weaponStyle = "MACE"
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }
                    abilities = [
                        "hackersandslashers:parry",
                        "hackersandslashers:test_param_slam" {
                            attack = "hackersandslashers:custom_mace_slam"
                            damageMultiplier = 2.25
                        }
                    ]
                }
                """;
        ParsedHnsScript parsedItem = HnsExtensionParser.parseScript(itemHns, "custom_mace.hns");
        CombatItem item = HnsObjectSchema.of(CombatItem.class).fromJson(parsedItem.rootObject());
        AbilitiesComponent comp = item.getComponent(AbilitiesComponent.class);
        Assertions.assertNotNull(comp);
        Assertions.assertEquals(2, comp.getEntries().size());
        Assertions.assertEquals(ResourceLocation.parse("hackersandslashers:parry"), comp.getEntries().get(0).abilityId());
        Assertions.assertTrue(comp.getEntries().get(0).parameters().isEmpty());

        AbilitiesComponent.AbilityEntry overrideEntry = comp.getEntries().get(1);
        Assertions.assertEquals(ResourceLocation.parse("hackersandslashers:test_param_slam"), overrideEntry.abilityId());
        Assertions.assertEquals("hackersandslashers:custom_mace_slam", overrideEntry.parameters().get("attack"));
        Assertions.assertEquals(2.25, ((Number) overrideEntry.parameters().get("damageMultiplier")).doubleValue(), 0.001);

        // Reject redeclaring id inside trailing override braces
        Assertions.assertNull(HnsExtensionInterpreter.interpretScript("""
                combat_item {
                    abilities = [
                        "hackersandslashers:parry" {
                            id = "hackersandslashers:something_else"
                        }
                    ]
                }
                """, "redeclare_id_inside_braces.hns"));

        // Reject param var declared outside ability setup / library action
        Assertions.assertNull(HnsExtensionInterpreter.interpretScript("""
                ability {
                    setup {
                        id = "hackersandslashers:bad_param_place"
                        type = "PASSIVE"
                    }
                    events {
                        onAttackHit {
                            param var illegal = 1
                        }
                    }
                }
                """, "param_outside_setup.hns"));
    }

    @Test
    @DisplayName("CombatItem.mergeWith merges FightStyle and CombatItem abilities while preserving item overrides")
    public void testAbilitiesMergeAcrossFightStyleAndCombatItem() throws Exception {
        ParsedHnsScript styleParsed = HnsExtensionParser.parseScript("""
                fightstyle {
                    setup {
                        stances {}
                        moveset {}
                    }
                    abilities = [
                        "hackersandslashers:jump_attack" {
                            haste = 1.5
                            weaponVfx = "hackersandslashers:trail_smash"
                        }
                    ]
                }
                """, "test_style.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () ->
                HnsObjectSchema.of(FightStyle.class).fromJson(styleParsed.rootObject()),
                "FightStyle must reject abilities in strict literal mode");

        ParsedHnsScript baseItemParsed = HnsExtensionParser.parseScript("""
                combat_item {
                    setup {
                        applyTo { byKeywords = ["mace"] }
                        fightstyle = "hackersandslashers:mace"
                        weaponCategory = "MELEE"
                        weaponStyle = "MACE"
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }
                    abilities = [
                        "hackersandslashers:jump_attack" {
                            haste = 1.5
                            weaponVfx = "hackersandslashers:trail_smash"
                        }
                    ]
                }
                """, "test_base_item.hns");
        CombatItem baseItem = HnsObjectSchema.of(CombatItem.class).fromJson(baseItemParsed.rootObject());

        ParsedHnsScript itemParsed = HnsExtensionParser.parseScript("""
                combat_item {
                    setup {
                        applyTo { byKeywords = ["mace"] }
                        fightstyle = "hackersandslashers:mace"
                        weaponCategory = "MELEE"
                        weaponStyle = "MACE"
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }
                    abilities = [
                        "hackersandslashers:parry",
                        "hackersandslashers:jump_attack" {
                            damageMultiplier = 2.0
                        }
                    ]
                }
                """, "test_item.hns");
        CombatItem item = HnsObjectSchema.of(CombatItem.class).fromJson(itemParsed.rootObject());
        CombatItem merged = item.mergeWith(baseItem);

        AbilitiesComponent mergedAbilities = merged.getComponent(AbilitiesComponent.class);
        Assertions.assertNotNull(mergedAbilities);
        Assertions.assertEquals(2, mergedAbilities.getEntries().size(), "Merged item must keep both jump_attack and parry");

        AbilitiesComponent.AbilityEntry jumpEntry = mergedAbilities.getEntries().get(0);
        Assertions.assertEquals(ResourceLocation.parse("hackersandslashers:jump_attack"), jumpEntry.abilityId());
        Assertions.assertEquals(1.5, ((Number) jumpEntry.parameters().get("haste")).doubleValue(), 0.001);
        Assertions.assertEquals("hackersandslashers:trail_smash", jumpEntry.parameters().get("weaponVfx"));
        Assertions.assertEquals(2.0, ((Number) jumpEntry.parameters().get("damageMultiplier")).doubleValue(), 0.001);
    }

    @Test
    @DisplayName("Attack.INPUT schema is registered on CLIENT side and WeaponComboStep parses tag/respectCooldown cleanly")
    public void testAttackInputSchemaAndStepMetadata() {
        Assertions.assertTrue(CombatEventRegistry.ATTACK.getSupportedPhases().contains(EventPhase.INPUT));
        Assertions.assertEquals(ExecutionSide.CLIENT, CombatEventRegistry.ATTACK.getExecutionSide(EventPhase.INPUT));
        Assertions.assertTrue(CombatEventRegistry.ATTACK.hasParameter(EventPhase.INPUT, "isJumping"));
        Assertions.assertTrue(CombatEventRegistry.ATTACK.hasParameter(EventPhase.INPUT, "isMounted"));
        Assertions.assertTrue(CombatEventRegistry.ATTACK.hasParameter(EventPhase.INPUT, "isGrappling"));
        Assertions.assertTrue(CombatEventRegistry.ATTACK.hasParameter(EventPhase.HIT, "attackTag"));
        Assertions.assertTrue(ActionExecutor.isRegistered("performAttack"));
        Assertions.assertFalse(ActionExecutor.supportsAudience("performAttack"));

        JsonObject stepJson = new JsonObject();
        stepJson.addProperty("attack", "hackersandslashers:hnsattack_one_handed_mace_slam");
        stepJson.addProperty("hitType", "SLAM");
        JsonObject weaponSoundsJson = new JsonObject();
        JsonArray swingArr = new JsonArray();
        swingArr.add("   ");
        JsonArray impactArr = new JsonArray();
        impactArr.add("hackersandslashers:mace_impact");
        weaponSoundsJson.add("swing", swingArr);
        weaponSoundsJson.add("impact", impactArr);
        stepJson.add("weaponSounds", weaponSoundsJson);
        stepJson.addProperty("tag", "jump_attack");
        stepJson.addProperty("respectCooldown", true);

        WeaponComboStep step = HnsComponentSchema.of(WeaponComboStep.class).instantiateAndPopulate(stepJson, null);
        Assertions.assertEquals("jump_attack", step.tag);
        Assertions.assertEquals(Boolean.TRUE, step.respectCooldown);
        Assertions.assertTrue(step.sounds.getOrDefault("swing", List.of()).isEmpty(), "Blank weaponSounds.swing entry must not create empty SoundLayer");
        Assertions.assertEquals(1, step.sounds.get("impact").size());
        Assertions.assertEquals("hackersandslashers:mace_impact", step.sounds.get("impact").get(0).sound);
    }

    @Test
    @DisplayName("Parameterized ability overrides execute isolated per instance and consume input only on valid execution")
    public void testParameterizedDispatchAndInputConsumptionSemantics() throws Exception {
        List<String> dispatchedSteps = new ArrayList<>();
        ActionExecutor.register("testCaptureStep", (CombatContext ctx, JsonObject params) -> {
            String attack = params.has("attack") ? params.get("attack").getAsString() : "";
            double mult = params.has("damageMultiplier") ? params.get("damageMultiplier").getAsDouble() : 1.0;
            dispatchedSteps.add(attack + "@" + mult);
        });

        ParsedHnsScript customPassive = HnsExtensionParser.parseScript("""
                ability {
                    setup {
                        id = "hackersandslashers:custom_aerial"
                        type = "PASSIVE"
                        param var attack = "hackersandslashers:default_air"
                        param var damageMultiplier = 1.5
                    }
                    events {
                        onAttackInput {
                            if (event.isJumping) {
                                testCaptureStep {
                                    attack = attack
                                    damageMultiplier = damageMultiplier
                                }
                            }
                        }
                    }
                }
                """, "custom_aerial.hns");
        Ability ability = HnsObjectSchema.of(Ability.class).fromParsedScript(customPassive);
        AbilityLoader.INSTANCE.registerAbility(ability);

        // Build two distinct ScriptableObjects attaching different overrides for the SAME ability
        ParsedHnsScript itemA = HnsExtensionParser.parseScript("""
                combat_item {
                    setup {
                        applyTo { byKeywords = ["sword_a"] }
                        fightstyle = "hackersandslashers:sword"
                        weaponCategory = "MELEE"
                        weaponStyle = "SWORD"
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }
                    abilities = [
                        "hackersandslashers:custom_aerial" {
                            attack = "hackersandslashers:sword_air"
                            damageMultiplier = 2.0
                        }
                    ]
                }
                """, "item_a.hns");
        ParsedHnsScript itemB = HnsExtensionParser.parseScript("""
                combat_item {
                    setup {
                        applyTo { byKeywords = ["mace_b"] }
                        fightstyle = "hackersandslashers:mace"
                        weaponCategory = "MELEE"
                        weaponStyle = "MACE"
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }
                    abilities = [
                        "hackersandslashers:custom_aerial" {
                            attack = "hackersandslashers:mace_air"
                        }
                    ]
                }
                """, "item_b.hns");

        CombatItem objA = HnsObjectSchema.of(CombatItem.class).fromJson(itemA.rootObject());
        CombatItem objB = HnsObjectSchema.of(CombatItem.class).fromJson(itemB.rootObject());

        executeSingleAbilityEntry(ability, objA.getAttachedAbilityEntries().get(0), Map.of("isJumping", true));
        executeSingleAbilityEntry(ability, objB.getAttachedAbilityEntries().get(0), Map.of("isJumping", true));

        Assertions.assertEquals(
                List.of(
                        "hackersandslashers:sword_air@2.0",
                        "hackersandslashers:mace_air@1.5"
                ),
                dispatchedSteps
        );
    }

    private static void executeSingleAbilityEntry(
            Ability ability,
            AbilitiesComponent.AbilityEntry entry,
            Map<String, Object> eventParams
    ) {
        Map<String, Object> statics = new HashMap<>(ability.getStaticVariables());
        statics.putAll(ability.getDeclaredParameters());
        statics.putAll(entry.parameters());

        ScriptEventBlock block = ability.getEventBlocks().get("onAttackInput");
        Assertions.assertNotNull(block);
        ScriptExecutionContext ctx = new ScriptExecutionContext(
                null, null, null, null, null, "test", eventParams, statics, Set.of()
        );
        block.execute(ctx);
    }

    @Test
    @DisplayName("All 24 fightstyles have no onPowerAttack/grapple/jump/ultimate and weapon combat_items attach parry, jump_attack, and power_attack")
    public void testMigratedFightStylesCleanAndValid() throws Exception {
        Path fightstylesDir = Paths.get("src/main/resources/data/hackersandslashers/scripts/fightstyles");
        List<Path> styleFiles;
        try (Stream<Path> stream = Files.list(fightstylesDir)) {
            styleFiles = stream.filter(p -> p.toString().endsWith(".hns")).toList();
        }
        Assertions.assertEquals(24, styleFiles.size());

        ResourceLocation jumpAttackId = ResourceLocation.parse("hackersandslashers:jump_attack");
        ResourceLocation parryId = ResourceLocation.parse("hackersandslashers:parry");
        ResourceLocation powerAttackId = ResourceLocation.parse("hackersandslashers:power_attack");

        for (Path file : styleFiles) {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            String fileName = file.getFileName().toString();

            Assertions.assertFalse(raw.contains("hns_weapon_grapple_attack_event"), fileName + " must not contain grapple attack event");
            Assertions.assertFalse(raw.contains("hns_weapon_jump_attack_event"), fileName + " must not contain jump attack event");
            Assertions.assertFalse(raw.contains("hns_weapon_bash_event"), fileName + " must not contain obsolete bash attack event");
            Assertions.assertFalse(raw.contains("hns_weapon_ultimate_attack_event"), fileName + " must not contain obsolete ultimate attack event");
            Assertions.assertFalse(raw.contains("onPowerAttack"), fileName + " must not contain inline onPowerAttack block");

            ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(raw, fileName);
            Assertions.assertNotNull(parsed, "Failed to parse migrated fightstyle " + fileName);
            FightStyle style = HnsObjectSchema.of(FightStyle.class).fromJson(parsed.rootObject());
            style.populateFromParsedScript(parsed);

            Assertions.assertTrue(style.getAttachedAbilityIds().isEmpty(),
                    "FightStyle " + fileName + " must not declare abilities directly (attach in combat_item)");
        }

        Path combatItemsDir = Paths.get("src/main/resources/data/hackersandslashers/scripts/combat_items");
        List<Path> itemFiles;
        try (Stream<Path> stream = Files.list(combatItemsDir)) {
            itemFiles = stream.filter(p -> p.toString().endsWith(".hns")).toList();
        }
        Assertions.assertEquals(23, itemFiles.size());

        Set<String> expectedJumpAttackItems = Set.of(
                "axe.hns", "battleaxe.hns", "chakram.hns", "glaive.hns",
                "greatsword.hns", "hammer.hns", "katana.hns", "knife.hns",
                "mace.hns", "pickaxe.hns", "rapier.hns", "scythe.hns",
                "staff.hns", "sword.hns"
        );
        Set<String> expectedPowerAttackItems = Set.of(
                "battleaxe.hns", "chakram.hns", "dagger.hns", "glaive.hns",
                "greatsword.hns", "hammer.hns", "katana.hns", "knife.hns",
                "mace.hns", "punches.hns", "rapier.hns", "scythe.hns", "spear.hns",
                "staff.hns", "sword.hns", "trident.hns"
        );

        for (Path file : itemFiles) {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            String fileName = file.getFileName().toString();
            ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(raw, fileName);
            Assertions.assertNotNull(parsed, "Failed to parse combat_item " + fileName);
            CombatItem item = HnsObjectSchema.of(CombatItem.class).fromJson(parsed.rootObject());
            item.populateFromParsedScript(parsed);

            if ("punches.hns".equals(fileName)) {
                Assertions.assertFalse(item.getAttachedAbilityIds().contains(parryId),
                        "punches.hns should NOT attach hackersandslashers:parry");
            } else {
                Assertions.assertTrue(item.getAttachedAbilityIds().contains(parryId),
                        fileName + " should attach hackersandslashers:parry");
            }
            if (expectedJumpAttackItems.contains(fileName)) {
                Assertions.assertTrue(item.getAttachedAbilityIds().contains(jumpAttackId),
                        fileName + " should attach hackersandslashers:jump_attack");
            } else {
                Assertions.assertFalse(item.getAttachedAbilityIds().contains(jumpAttackId),
                        fileName + " should NOT attach hackersandslashers:jump_attack");
            }
            if (expectedPowerAttackItems.contains(fileName)) {
                Assertions.assertTrue(item.getAttachedAbilityIds().contains(powerAttackId),
                        fileName + " should attach hackersandslashers:power_attack");
            } else {
                Assertions.assertFalse(item.getAttachedAbilityIds().contains(powerAttackId),
                        fileName + " should NOT attach hackersandslashers:power_attack");
            }
            if ("shield.hns".equals(fileName)) {
                Assertions.assertTrue(item.getAttachedAbilityIds().contains(ResourceLocation.parse("hackersandslashers:bash")),
                        "shield.hns should attach hackersandslashers:bash");
            }
        }
    }

    @Test
    @DisplayName("Decoupled bash.hns and shield.hns parse cleanly with onItemUse and isOffhand attack input param")
    public void testDecoupledBashAbilityAndShieldStance() throws Exception {
        Path bashPath = Paths.get("src/main/resources/data/hackersandslashers/scripts/abilities/bash.hns");
        String bashRaw = Files.readString(bashPath, StandardCharsets.UTF_8);
        ParsedHnsScript parsedBash = HnsExtensionParser.parseScript(bashRaw, "abilities/bash.hns");
        Ability bash = HnsObjectSchema.of(Ability.class).fromParsedScript(parsedBash);

        Assertions.assertEquals(ResourceLocation.parse("hackersandslashers:bash"), bash.getId());
        Assertions.assertTrue(bash.isPassive());
        Assertions.assertTrue(bash.getEventBlocks().containsKey("onAttackInput"));
        Assertions.assertTrue(bash.getEventBlocks().containsKey("onAttackHit"));
        Assertions.assertEquals("AUTO", bash.getDeclaredParameters().get("usedHand"));
        Assertions.assertEquals("hackersandslashers:hnsattack_shield_bash", bash.getDeclaredParameters().get("attack"));

        Path shieldStylePath = Paths.get("src/main/resources/data/hackersandslashers/scripts/fightstyles/shield.hns");
        String shieldRaw = Files.readString(shieldStylePath, StandardCharsets.UTF_8);
        ParsedHnsScript parsedShield = HnsExtensionInterpreter.interpretScript(shieldRaw, "fightstyles/shield.hns");
        FightStyle shieldStyle = HnsObjectSchema.of(FightStyle.class).fromJson(parsedShield.rootObject());
        shieldStyle.populateFromParsedScript(parsedShield);

        Assertions.assertNotNull(shieldStyle.stances);
        Assertions.assertEquals("hackersandslashers:hns_shield_block", shieldStyle.stances.getExplicitOnItemUse(null, false));
        Assertions.assertEquals("hackersandslashers:hns_shield_block_fp", shieldStyle.stances.getExplicitOnItemUse(null, true));
        Assertions.assertTrue(shieldStyle.moveset == null || shieldStyle.moveset.isEmpty());

        Assertions.assertTrue(
                CombatEventRegistry.ATTACK.hasParameter(EventPhase.INPUT, "isOffhand"),
                "Attack.INPUT should expose event.isOffhand"
        );
    }
}
