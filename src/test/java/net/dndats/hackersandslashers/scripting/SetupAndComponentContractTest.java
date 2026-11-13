package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.AbilityPropertiesComponent;
import net.dndats.hackersandslashers.scripting.components.AttributesComponent;
import net.dndats.hackersandslashers.scripting.components.AugmentVisualsComponent;
import net.dndats.hackersandslashers.scripting.components.CombatSoundComponent;
import net.dndats.hackersandslashers.scripting.components.HitboxComponent;
import net.dndats.hackersandslashers.scripting.components.MobCombatComponent;
import net.dndats.hackersandslashers.scripting.components.MobPerceptionComponent;
import net.dndats.hackersandslashers.scripting.components.MobStancesComponent;
import net.dndats.hackersandslashers.scripting.components.ParryParticleComponent;
import net.dndats.hackersandslashers.scripting.components.TooltipComponent;
import net.dndats.hackersandslashers.scripting.components.TrailExtrasComponent;
import net.dndats.hackersandslashers.scripting.components.UltimateConfigComponent;
import net.dndats.hackersandslashers.scripting.components.VisualTransformComponent;
import net.dndats.hackersandslashers.scripting.components.WeaponAttributesComponent;
import net.dndats.hackersandslashers.scripting.components.WeaponHandlingComponent;
import net.dndats.hackersandslashers.scripting.enums.AugmentType;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.BasicAbility;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.EnvelopmentDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hackersandslashers.scripting.script_classes.PassiveAbility;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.UltimateAbility;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class SetupAndComponentContractTest {

    @Test
    @DisplayName("Missing setup constructor block is rejected across all ScriptableObject types")
    public void testMissingSetupBlockIsRejected() {
        ResourceLocation dummyId = ResourceLocation.parse("hackersandslashers:test");

        JsonObject missingAugment = HnsExtensionInterpreter.interpret("""
                augment {
                    name = "Invalid Rune"
                    color_modifier = "#FFFFFF"
                }
                """, "bad_augment.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> RuneDefinition.fromJson(dummyId, missingAugment));

        JsonObject missingCombatItem = HnsExtensionInterpreter.interpret("""
                combat_item {
                    weaponStyle = "SWORD"
                }
                """, "bad_item.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> CombatItem.fromJson(missingCombatItem));

        JsonObject missingFightStyle = HnsExtensionInterpreter.interpret("""
                fightstyle {
                    stances {}
                }
                """, "bad_style.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> FightStyle.fromJson(missingFightStyle));

        JsonObject missingAbility = HnsExtensionInterpreter.interpret("""
                ability {
                    id = "hackersandslashers:test_ability"
                }
                """, "bad_ability.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> BasicAbility.fromJson(missingAbility));
        Assertions.assertThrows(IllegalArgumentException.class, () -> PassiveAbility.fromJson(missingAbility));
        Assertions.assertThrows(IllegalArgumentException.class, () -> UltimateAbility.fromJson(missingAbility));

        JsonObject missingTrail = HnsExtensionInterpreter.interpret("""
                trail {
                    uvMode = "arc_progress"
                }
                """, "bad_trail.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> TrailDefinition.fromJson(missingTrail));

        JsonObject missingEnv = HnsExtensionInterpreter.interpret("""
                envelopment {
                    layers = []
                }
                """, "bad_env.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> EnvelopmentDefinition.fromJson(dummyId, missingEnv));

        JsonObject missingMob = HnsExtensionInterpreter.interpret("""
                mob_modifiers {
                    priority = 1
                }
                """, "bad_mob.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> MobModifiersOverride.fromJson(missingMob));
    }

    @Test
    @DisplayName("Required setup fields are enforced for augment, combat_item, fightstyle, ability, trail, and mob_modifiers")
    public void testRequiredSetupFieldsEnforcement() {
        ResourceLocation runeId = ResourceLocation.parse("hackersandslashers:test_rune");

        // Augment without type
        JsonObject noTypeAugment = HnsExtensionInterpreter.interpret("""
                augment {
                    setup {
                        name = "No Type"
                        color_modifier = "#FF0000"
                    }
                }
                """, "no_type_augment.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> RuneDefinition.fromJson(runeId, noTypeAugment));

        // CombatItem WEAPON without fightstyle
        JsonObject weaponNoStyle = HnsExtensionInterpreter.interpret("""
                combat_item {
                    setup {
                        applyTo { byKeywords = ["sword"] }
                        itemCategory = "WEAPON"
                        handedness = "ONE_HANDED"
                    }
                }
                """, "weapon_no_style.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> CombatItem.fromJson(weaponNoStyle));

        // CombatItem TOOL without fightstyle should pass
        JsonObject toolNoStyle = HnsExtensionInterpreter.interpret("""
                combat_item {
                    setup {
                        applyTo { byKeywords = ["pickaxe"] }
                        itemCategory = "TOOL"
                        handedness = "ONE_HANDED"
                    }
                }
                """, "tool_no_style.hns");
        CombatItem toolItem = CombatItem.fromJson(toolNoStyle);
        Assertions.assertEquals(ItemCategory.TOOL, toolItem.itemCategory);
        Assertions.assertNull(toolItem.fightstyle);

        // FightStyle missing ultimate key altogether should fail
        JsonObject styleMissingUltKey = HnsExtensionInterpreter.interpret("""
                fightstyle {
                    setup {
                        weaponCategory = "MELEE"
                        weaponStyle = "SWORD"
                        handedness = "ONE_HANDED"
                        stances {}
                        moveset {}
                    }
                }
                """, "style_no_ult_key.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> FightStyle.fromJson(styleMissingUltKey));

        // FightStyle with ultimate = null and nullable stances should pass
        JsonObject styleNullable = HnsExtensionInterpreter.interpret("""
                fightstyle {
                    setup {
                        weaponCategory = "MELEE"
                        weaponStyle = "SWORD"
                        handedness = "ONE_HANDED"
                        ultimate = null
                        stances {
                            onIdle = null
                            onWalk {
                                third_person = null
                                first_person = null
                            }
                        }
                        moveset {}
                    }
                }
                """, "style_nullable.hns");
        FightStyle validNullableStyle = FightStyle.fromJson(styleNullable);
        Assertions.assertEquals(WeaponCategory.MELEE, validNullableStyle.weaponCategory);
        Assertions.assertEquals("SWORD", validNullableStyle.weaponStyle);
        Assertions.assertEquals(WeaponHandedness.ONE_HANDED, validNullableStyle.handedness);
        Assertions.assertNull(validNullableStyle.ultimateId);
        Assertions.assertNotNull(validNullableStyle.stances);
        Assertions.assertNull(validNullableStyle.stances.onIdle);
        Assertions.assertNull(validNullableStyle.stances.onWalk);
    }

    @Test
    @DisplayName("Loose ScriptComponents are parsed, resolved polymorphically, and preserved across toJson/fromJson and mergeWith")
    public void testLooseComponentResolutionAcrossSubtypes() throws Exception {
        // 1. CombatItem with loose components + rebuildComponents + mergeWith
        JsonObject itemJson = HnsExtensionInterpreter.interpret("""
                combat_item {
                    setup {
                        applyTo { byKeywords = ["katana"] }
                        itemCategory = "WEAPON"
                        handedness = "TWO_HANDED"
                        weaponStyle = "KATANA"
                        fightstyle = "hackersandslashers:katana"
                    }

                    attributes {
                        "generic.attack_speed" {
                            amount = 2.0
                            operation = "set"
                        }
                    }
                    weaponAttributes {
                        criticalMultiplier = 1.8
                        attackRange = 0.5
                    }
                    handling {
                        weight = 0.6
                    }
                    hitboxData {
                        hitboxStart = [0.0, 0.0, 0.0]
                        hitboxEnd = [0.0, 1.5, 0.0]
                    }
                    parryParticle = "hackersandslashers:trail_parry"
                    attackSound = "minecraft:entity.player.attack.sweep"
                    scale_override = 1.4
                    offset_y = 0.25
                    tooltipItemCategory = "&eAgile Blade"
                }
                """, "loose_item.hns");
        CombatItem item = CombatItem.fromJson(itemJson);
        Assertions.assertTrue(item.hasComponent(AttributesComponent.class));
        Assertions.assertTrue(item.hasComponent(WeaponAttributesComponent.class));
        Assertions.assertTrue(item.hasComponent(WeaponHandlingComponent.class));
        Assertions.assertTrue(item.hasComponent(HitboxComponent.class));
        Assertions.assertTrue(item.hasComponent(ParryParticleComponent.class));
        Assertions.assertTrue(item.hasComponent(CombatSoundComponent.class));
        Assertions.assertTrue(item.hasComponent(VisualTransformComponent.class));
        Assertions.assertTrue(item.hasComponent(TooltipComponent.class));
        Assertions.assertEquals(1.8f, item.getComponent(WeaponAttributesComponent.class).getWeaponAttributes().criticalMultiplier);
        Assertions.assertEquals(0.25f, item.getComponent(VisualTransformComponent.class).getOffsetY());

        // Rebuild after clearing transient components simulates Gson network sync
        CombatItem copy = new CombatItem();
        copy.attributes = item.attributes;
        copy.weaponAttributes = item.weaponAttributes;
        copy.handling = item.handling;
        copy.hitboxData = item.hitboxData;
        copy.tooltipData = item.tooltipData;
        copy.scale_override = item.scale_override;
        copy.offset_y = item.offset_y;
        copy.rebuildComponents();
        Assertions.assertTrue(copy.hasComponent(WeaponHandlingComponent.class));
        Assertions.assertTrue(copy.hasComponent(TooltipComponent.class));

        // 2. Augment with loose visuals/tooltip/attributes and toJson/fromJson round-trip
        String furyRaw = Files.readString(
                Path.of("src/main/resources/data/hackersandslashers/augments/fragments/fury_fragment.hns"),
                StandardCharsets.UTF_8
        );
        JsonObject furyJson = HnsExtensionInterpreter.interpret(furyRaw, "fury_fragment.hns");
        RuneDefinition fury = RuneDefinition.fromJson(ResourceLocation.parse("hackersandslashers:fury_fragment"), furyJson);
        Assertions.assertEquals(AugmentType.FRAGMENT, fury.getAugmentType());
        Assertions.assertTrue(fury.hasComponent(AttributesComponent.class));
        Assertions.assertTrue(fury.hasComponent(TooltipComponent.class));
        Assertions.assertTrue(fury.hasComponent(AugmentVisualsComponent.class));

        RuneDefinition syncedFury = RuneDefinition.fromJson(fury.getId(), fury.toJson());
        Assertions.assertEquals(fury.getName(), syncedFury.getName());
        Assertions.assertEquals(fury.getAugmentType(), syncedFury.getAugmentType());
        Assertions.assertEquals(fury.getColorModifier(), syncedFury.getColorModifier());

        // 3. Ultimate with loose UltimateConfigComponent + AbilityPropertiesComponent
        ParsedHnsScript parsedUlt = HnsExtensionParser.parseScript("""
                ultimate {
                    setup {
                        id = "hackersandslashers:test_ult"
                        icon = "hackersandslashers:textures/gui/icons/test.png"
                        duration = 40
                    }
                    requiredStylePoints = 90
                    consumeAllStyle = false
                    customPower = 12
                }
                """, "test_ult.hns");
        UltimateAbility ult = UltimateAbility.fromParsedScript(parsedUlt);
        Assertions.assertTrue(ult.hasComponent(UltimateConfigComponent.class));
        Assertions.assertTrue(ult.hasComponent(AbilityPropertiesComponent.class));
        Assertions.assertEquals(90, ult.getComponent(UltimateConfigComponent.class).getRequiredStylePoints());
        Assertions.assertEquals(12, ((Number) ult.getComponent(AbilityPropertiesComponent.class).getProperties().get("customPower")).intValue());

        // 4. Trail with loose parryParticle array (trail_parry.hns) and toJson/fromJson round-trip
        String parryTrailRaw = Files.readString(
                Path.of("src/main/resources/data/hackersandslashers/scripts/trails/trail_parry.hns"),
                StandardCharsets.UTF_8
        );
        TrailDefinition parryTrail = TrailDefinition.fromJson(HnsExtensionInterpreter.interpret(parryTrailRaw, "trail_parry.hns"));
        Assertions.assertTrue(parryTrail.hasComponent(TrailExtrasComponent.class));
        Assertions.assertFalse(parryTrail.getParryParticles().isEmpty());
        TrailDefinition roundTrippedTrail = TrailDefinition.fromJson(parryTrail.toJson());
        Assertions.assertFalse(roundTrippedTrail.getParryParticles().isEmpty());

        // 5. MobModifiersOverride with setup + loose perception/combat/stances
        JsonObject mobJson = HnsExtensionInterpreter.interpret("""
                mob_modifiers {
                    setup {
                        priority = 2
                        modifiers = ["hackersandslashers:aggressive"]
                    }
                    stances {
                        onIdle = "hackersandslashers:zombie_idle"
                    }
                    perception {
                        visionRange = 24
                    }
                    combat {
                        windup_ticks = 8
                    }
                }
                """, "test_mob.hns");
        MobModifiersOverride mob = MobModifiersOverride.fromJson(mobJson);
        Assertions.assertEquals(2, mob.priority);
        Assertions.assertEquals(1, mob.modifiers.size());
        Assertions.assertTrue(mob.hasComponent(MobStancesComponent.class));
        Assertions.assertTrue(mob.hasComponent(MobPerceptionComponent.class));
        Assertions.assertTrue(mob.hasComponent(MobCombatComponent.class));
        Assertions.assertEquals(24, mob.perception.visionRange);
        Assertions.assertEquals(8, mob.combat.windupTicks);
    }
}

