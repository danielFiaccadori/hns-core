package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.client.gui.inspection.ArtifactInspectionSection;
import net.dndats.hackersandslashers.client.gui.inspection.AugmentInspectionSection;
import net.dndats.hackersandslashers.client.gui.inspection.InspectionManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.unarmed.UnarmedCombatManager;
import net.dndats.hackersandslashers.impl.manager.ArtifactManager;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hackersandslashers.scripting.enums.AugmentType;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.ArtifactLoader;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.ArtifactDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.utils.helper.ArtifactHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.ObjectConventionValidator;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UnarmedAndArtifactSystemTest {

    private Map<ResourceLocation, Ability> savedAbilities;
    private Map<ResourceLocation, ArtifactDefinition> savedArtifacts;
    private Map<ResourceLocation, RuneDefinition> savedRunes;

    @BeforeAll
    static void bootstrap() {
        HnsBootstrapManager.ensureBootstrapped();
    }

    @BeforeEach
    void saveRegistries() {
        this.savedAbilities = new HashMap<>(AbilityLoader.INSTANCE.abilities);
        this.savedArtifacts = new HashMap<>(ArtifactLoader.INSTANCE.artifacts);
        this.savedRunes = new HashMap<>(RuneDefinitionLoader.INSTANCE.runes);
        InspectionManager.clear();
    }

    @AfterEach
    void restoreRegistries() {
        AbilityLoader.INSTANCE.abilities.clear();
        AbilityLoader.INSTANCE.abilities.putAll(this.savedAbilities);
        ArtifactLoader.INSTANCE.artifacts.clear();
        ArtifactLoader.INSTANCE.artifacts.putAll(this.savedArtifacts);
        RuneDefinitionLoader.INSTANCE.runes.clear();
        RuneDefinitionLoader.INSTANCE.runes.putAll(this.savedRunes);
        InspectionManager.clear();
    }

    @Test
    @DisplayName("ItemCategory removes UNARMED and empty ItemStack resolves to null CombatItem")
    public void testUnarmedRemovedFromCombatItems() {
        Assertions.assertEquals(3, ItemCategory.values().length);
        for (ItemCategory category : ItemCategory.values()) {
            Assertions.assertNotEquals("UNARMED", category.name());
        }
        Assertions.assertNull(ItemHelper.resolveScriptStats(null));
        Assertions.assertNull(ArtifactHelper.resolveArtifact(null));
        Assertions.assertFalse(ItemHelper.usesScriptedAttackCooldown(null));
        Assertions.assertFalse(ItemHelper.canComboSystemHandleAttack(null));
        Assertions.assertFalse(UnarmedCombatManager.isEligibleForBareHandPunch(null, null));

        Assertions.assertThrows(IllegalArgumentException.class, () ->
                HnsObjectSchema.of(CombatItem.class).fromParsedScript(
                        HnsExtensionInterpreter.interpretScript("""
                                combat_item {
                                    setup {
                                        fightstyle = sword
                                        weaponCategory = "MELEE"
                                        handedness = "ONE_HANDED"
                                    }
                                }
                                """, "missing_apply_to.hns")));

        Assertions.assertNull(ArtifactManager.resolveKeybindForSlot(-1));
        Assertions.assertEquals("ability_2", ArtifactManager.resolveKeybindForSlot(0));
        Assertions.assertEquals("ability_3", ArtifactManager.resolveKeybindForSlot(1));
        Assertions.assertEquals("ability_4", ArtifactManager.resolveKeybindForSlot(2));
        Assertions.assertNull(ArtifactManager.resolveKeybindForSlot(3));
    }

    @Test
    @DisplayName("ArtifactDefinition parses singular ability with param overrides and rejects forbidden fields")
    public void testArtifactSchemaAndStrictContract() {
        String validScript = """
                artifact {
                    setup {
                        applyTo {
                            byIdentifier = ["meuaddon:ninja_headband"]
                        }
                    }

                    ability = ninja_kick {
                        damageMultiplier = 1.4
                    }

                    tooltip {
                        abilities = [
                            {
                                title = "&eNinja Kick"
                                description = "&7Performs an acrobatic roundhouse kick."
                            }
                        ]
                    }
                }
                """;
        ResourceLocation id = ResourceLocation.parse("meuaddon:ninja_headband_artifact");
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(validScript, "ninja_headband.hns");
        Assertions.assertNotNull(parsed);
        ArtifactDefinition def = HnsObjectSchema.of(ArtifactDefinition.class).fromParsedScript(parsed, id);
        Assertions.assertNotNull(def);
        Assertions.assertNotNull(def.getAbilityEntry());
        Assertions.assertEquals(ResourceLocation.parse("hackersandslashers:ninja_kick"), def.getAbilityEntry().abilityId());
        Assertions.assertEquals(1.4, ((Number) def.getAbilityEntry().parameters().get("damageMultiplier")).doubleValue(), 1e-4);
        Assertions.assertEquals(1, def.tooltipAbilities().size());

        String withAttributes = """
                artifact {
                    setup { applyTo { byIdentifier = ["a:b"] } }
                    ability = ninja_kick
                    attributes = [{ attribute = "minecraft:generic.attack_damage", amount = 2.0, operation = "add_value" }]
                }
                """;
        Assertions.assertThrows(IllegalArgumentException.class, () ->
                HnsObjectSchema.of(ArtifactDefinition.class).fromParsedScript(
                        HnsExtensionInterpreter.interpretScript(withAttributes, "bad_attr.hns"), id));

        String withAbilityArray = """
                artifact {
                    setup { applyTo { byIdentifier = ["a:b"] } }
                    abilities = [ninja_kick]
                }
                """;
        Assertions.assertThrows(IllegalArgumentException.class, () ->
                HnsObjectSchema.of(ArtifactDefinition.class).fromParsedScript(
                        HnsExtensionInterpreter.interpretScript(withAbilityArray, "bad_arr.hns"), id));

        String withFightStyle = """
                artifact {
                    setup {
                        applyTo { byIdentifier = ["a:b"] }
                        fightstyle = sword
                    }
                    ability = ninja_kick
                }
                """;
        Assertions.assertThrows(IllegalArgumentException.class, () ->
                HnsObjectSchema.of(ArtifactDefinition.class).fromParsedScript(
                        HnsExtensionInterpreter.interpretScript(withFightStyle, "bad_style.hns"), id));
    }

    @Test
    @DisplayName("Strict 4-object convention enforces AugmentType polymorphism, Artifact ACTIVE-only, and Weapon limits")
    public void testFourObjectConventionValidation() {
        ResourceLocation activeId = ResourceLocation.parse("test:active_skill");
        ResourceLocation activeTwoId = ResourceLocation.parse("test:active_skill_two");
        ResourceLocation passiveId = ResourceLocation.parse("test:passive_trait");
        ResourceLocation ultId = ResourceLocation.parse("test:ult_one");
        ResourceLocation ultTwoId = ResourceLocation.parse("test:ult_two");

        AbilityLoader.INSTANCE.abilities.put(activeId, new Ability(activeId, AbilityType.ACTIVE));
        AbilityLoader.INSTANCE.abilities.put(activeTwoId, new Ability(activeTwoId, AbilityType.ACTIVE));
        AbilityLoader.INSTANCE.abilities.put(passiveId, new Ability(passiveId, AbilityType.PASSIVE));
        AbilityLoader.INSTANCE.abilities.put(ultId, new Ability(ultId, AbilityType.ULTIMATE));
        AbilityLoader.INSTANCE.abilities.put(ultTwoId, new Ability(ultTwoId, AbilityType.ULTIMATE));

        Assertions.assertTrue(AugmentType.RUNE.allowsAbilities());
        Assertions.assertFalse(AugmentType.RUNE.allowsAttributes());
        Assertions.assertTrue(AugmentType.RUNE.allowsAbilityType(AbilityType.PASSIVE));
        Assertions.assertFalse(AugmentType.RUNE.allowsAbilityType(AbilityType.ACTIVE));
        Assertions.assertTrue(AugmentType.FRAGMENT.allowsAttributes());
        Assertions.assertFalse(AugmentType.FRAGMENT.allowsAbilities());
        Assertions.assertFalse(AugmentType.FRAGMENT.allowsEvents());

        // Structural rejection: RUNE with attributes, FRAGMENT with abilities/events
        ResourceLocation rId = ResourceLocation.parse("test:bad_rune");
        Assertions.assertThrows(IllegalArgumentException.class, () ->
                HnsObjectSchema.of(RuneDefinition.class).fromParsedScript(
                        HnsExtensionInterpreter.interpretScript("""
                                augment {
                                    setup { type = "RUNE" name = "Bad" colorModifier = "#FFFFFF" }
                                    attributes = [{ attribute = "minecraft:generic.attack_damage", amount = 1.0, operation = "add_value" }]
                                }
                                """, "bad_rune.hns"), rId));

        Assertions.assertThrows(IllegalArgumentException.class, () ->
                HnsObjectSchema.of(RuneDefinition.class).fromParsedScript(
                        HnsExtensionInterpreter.interpretScript("""
                                augment {
                                    setup { type = "FRAGMENT" name = "BadShard" colorModifier = "#FFFFFF" }
                                    abilities = ["test:passive_trait"]
                                }
                                """, "bad_shard.hns"), rId));

        // Cross-object validation: Artifact accepts ACTIVE and rejects PASSIVE / ULTIMATE
        List<String> artifactErrors = new ArrayList<>();
        ArtifactDefinition goodArtifact = HnsObjectSchema.of(ArtifactDefinition.class).fromParsedScript(
                HnsExtensionInterpreter.interpretScript("""
                        artifact {
                            setup { applyTo { byIdentifier = ["a:b"] } }
                            ability = "test:active_skill"
                        }
                        """, "good_art.hns"), ResourceLocation.parse("test:good_art"));
        ObjectConventionValidator.validateArtifact(goodArtifact.getId(), goodArtifact,
                (cat, owner, msg, sug) -> artifactErrors.add(msg));
        Assertions.assertTrue(artifactErrors.isEmpty(), "Expected no errors for ACTIVE artifact");

        ArtifactDefinition badPassiveArtifact = HnsObjectSchema.of(ArtifactDefinition.class).fromParsedScript(
                HnsExtensionInterpreter.interpretScript("""
                        artifact {
                            setup { applyTo { byIdentifier = ["a:b"] } }
                            ability = "test:passive_trait"
                        }
                        """, "bad_art.hns"), ResourceLocation.parse("test:bad_art"));
        ObjectConventionValidator.validateArtifact(badPassiveArtifact.getId(), badPassiveArtifact,
                (cat, owner, msg, sug) -> artifactErrors.add(msg));
        Assertions.assertEquals(1, artifactErrors.size());

        // CombatItem limits: max 1 ULTIMATE and 1 ACTIVE
        List<String> weaponErrors = new ArrayList<>();
        CombatItem validWeapon = HnsObjectSchema.of(CombatItem.class).fromParsedScript(
                HnsExtensionInterpreter.interpretScript("""
                        combat_item {
                            setup {
                                applyTo { byKeywords = ["blade"] }
                                fightstyle = sword
                                weaponCategory = "MELEE"
                                handedness = "ONE_HANDED"
                            }
                            abilities = ["test:ult_one", "test:active_skill", "test:passive_trait"]
                        }
                        """, "valid_weapon.hns"), ResourceLocation.parse("test:valid_weapon"));
        ObjectConventionValidator.validateCombatItem(validWeapon.getId(), validWeapon,
                (cat, owner, msg, sug) -> weaponErrors.add(msg));
        Assertions.assertTrue(weaponErrors.isEmpty());

        CombatItem overloadedWeapon = HnsObjectSchema.of(CombatItem.class).fromParsedScript(
                HnsExtensionInterpreter.interpretScript("""
                        combat_item {
                            setup {
                                applyTo { byKeywords = ["blade"] }
                                fightstyle = sword
                                weaponCategory = "MELEE"
                                handedness = "ONE_HANDED"
                            }
                            abilities = ["test:ult_one", "test:ult_two", "test:active_skill", "test:active_skill_two"]
                        }
                        """, "overloaded_weapon.hns"), ResourceLocation.parse("test:overloaded_weapon"));
        ObjectConventionValidator.validateCombatItem(overloadedWeapon.getId(), overloadedWeapon,
                (cat, owner, msg, sug) -> weaponErrors.add(msg));
        Assertions.assertEquals(2, weaponErrors.size(), "Expected 2 errors (excess ACTIVE and ULTIMATE)");
    }

    @Test
    @DisplayName("ArtifactInspectionSection activates inspection screen when only artifacts are loaded")
    public void testArtifactInspectionSectionAvailability() {
        RuneDefinitionLoader.INSTANCE.runes.clear();
        ArtifactLoader.INSTANCE.artifacts.clear();

        InspectionManager.register(new AugmentInspectionSection());
        InspectionManager.register(new ArtifactInspectionSection());
        Assertions.assertFalse(InspectionManager.hasAvailableSections(null));

        ArtifactDefinition artifact = HnsObjectSchema.of(ArtifactDefinition.class).fromParsedScript(
                HnsExtensionInterpreter.interpretScript("""
                        artifact {
                            setup { applyTo { byIdentifier = ["a:b"] } }
                            ability = "test:active_skill"
                        }
                        """, "art.hns"), ResourceLocation.parse("test:art"));
        ArtifactLoader.INSTANCE.artifacts.put(artifact.getId(), artifact);

        Assertions.assertTrue(InspectionManager.hasAvailableSections(null));
        Assertions.assertEquals(ArtifactInspectionSection.ID, InspectionManager.getPrimarySection(null).id());
    }
}
