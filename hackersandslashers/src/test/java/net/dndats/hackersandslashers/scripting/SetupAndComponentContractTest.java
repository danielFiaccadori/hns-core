package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.AbilityActivationComponent;
import net.dndats.hackersandslashers.scripting.components.AttributesComponent;
import net.dndats.hackersandslashers.scripting.components.AugmentVisualsComponent;
import net.dndats.hackersandslashers.scripting.components.HitboxComponent;
import net.dndats.hackersandslashers.scripting.components.MobCombatComponent;
import net.dndats.hackersandslashers.scripting.components.MobPerceptionComponent;
import net.dndats.hackersandslashers.scripting.components.MobStancesComponent;
import net.dndats.hackersandslashers.scripting.components.TooltipComponent;
import net.dndats.hackersandslashers.scripting.components.TrailExtrasComponent;
import net.dndats.hackersandslashers.scripting.components.VisualTransformComponent;
import net.dndats.hackersandslashers.scripting.components.WeaponHandlingComponent;
import net.dndats.hackersandslashers.scripting.enums.AugmentType;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hackersandslashers.scripting.script_classes.PlayerVfxDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WorldVfxDefinition;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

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
        Assertions.assertThrows(IllegalArgumentException.class, () -> HnsObjectSchema.of(RuneDefinition.class).fromJson(missingAugment, dummyId));

        JsonObject missingCombatItem = HnsExtensionInterpreter.interpret("""
                combat_item {
                    weaponStyle = "SWORD"
                }
                """, "bad_item.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> HnsObjectSchema.of(CombatItem.class).fromJson(missingCombatItem));

        JsonObject missingFightStyle = HnsExtensionInterpreter.interpret("""
                fightstyle {
                    stances {}
                }
                """, "bad_style.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> HnsObjectSchema.of(FightStyle.class).fromJson(missingFightStyle));

        JsonObject missingAbility = HnsExtensionInterpreter.interpret("""
                ability {
                    id = "hackersandslashers:test_ability"
                }
                """, "bad_ability.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> HnsObjectSchema.of(Ability.class).fromJson(missingAbility));

        JsonObject missingTrail = HnsExtensionInterpreter.interpret("""
                weapon_vfx {
                    uvMode = "arc_progress"
                }
                """, "bad_weapon_vfx.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> HnsObjectSchema.of(TrailDefinition.class).fromJson(missingTrail));

        JsonObject missingPlayerVfx = HnsExtensionInterpreter.interpret("""
                player_vfx {
                    duration = 20
                }
                """, "bad_player_vfx.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> HnsObjectSchema.of(PlayerVfxDefinition.class).fromJson(missingPlayerVfx, dummyId));

        JsonObject missingWorldVfx = HnsExtensionInterpreter.interpret("""
                world_vfx {
                    duration = 40
                }
                """, "bad_world_vfx.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> HnsObjectSchema.of(WorldVfxDefinition.class).fromJson(missingWorldVfx, dummyId));

        JsonObject missingMob = HnsExtensionInterpreter.interpret("""
                mob_modifiers {
                    priority = 1
                }
                """, "bad_mob.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> HnsObjectSchema.of(MobModifiersOverride.class).fromJson(missingMob));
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
                        colorModifier = "#FF0000"
                    }
                }
                """, "no_type_augment.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> HnsObjectSchema.of(RuneDefinition.class).fromJson(noTypeAugment, runeId));

        // CombatItem WEAPON without fightstyle
        JsonObject weaponNoStyle = HnsExtensionInterpreter.interpret("""
                combat_item {
                    setup {
                        applyTo { byKeywords = ["sword"] }
                        itemCategory = "WEAPON"
                        weaponCategory = "MELEE"
                        handedness = "ONE_HANDED"
                    }
                }
                """, "weapon_no_style.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> HnsObjectSchema.of(CombatItem.class).fromJson(weaponNoStyle));

        // CombatItem TOOL without fightstyle should pass
        JsonObject toolNoStyle = HnsExtensionInterpreter.interpret("""
                combat_item {
                    setup {
                        applyTo { byKeywords = ["pickaxe"] }
                        itemCategory = "TOOL"
                        weaponCategory = "MELEE"
                        handedness = "ONE_HANDED"
                    }
                }
                """, "tool_no_style.hns");
        CombatItem toolItem = HnsObjectSchema.of(CombatItem.class).fromJson(toolNoStyle);
        Assertions.assertEquals(ItemCategory.TOOL, toolItem.itemCategory);
        Assertions.assertNull(toolItem.fightstyle);

        // FightStyle without ultimate key and with nullable stances should pass
        JsonObject styleNullable = HnsExtensionInterpreter.interpret("""
                fightstyle {
                    setup {
                        stances {
                            onIdle = null
                            onWalk {
                                thirdPerson = null
                                firstPerson = null
                            }
                        }
                        moveset {}
                    }
                }
                """, "style_nullable.hns");
        FightStyle validNullableStyle = HnsObjectSchema.of(FightStyle.class).fromJson(styleNullable);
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
                        weaponCategory = "MELEE"
                        handedness = "TWO_HANDED"
                        weaponStyle = "KATANA"
                        fightstyle = "hackersandslashers:katana"
                    }

                    attributes {
                        "generic.attack_speed" {
                            amount = 2.0
                            operation = "set"
                        }
                        "hackersandslashers:critical_multiplier" {
                            amount = 1.8
                            operation = "add_value"
                        }
                    }
                    handling {
                        weight = 0.6
                    }
                    hitboxData {
                        hitboxStart = [0.0, 0.0, 0.0]
                        hitboxEnd = [0.0, 1.5, 0.0]
                    }
                    visualTransform {
                        scale = 1.4
                        offset = [0.0, 0.25, 0.0]
                    }
                    tooltip {
                        category = "&eAgile Blade"
                        description = "&7Fast sweeping strikes."
                    }
                }
                """, "loose_item.hns");
        CombatItem item = HnsObjectSchema.of(CombatItem.class).fromJson(itemJson);
        Assertions.assertTrue(item.hasComponent(AttributesComponent.class));
        Assertions.assertTrue(item.hasComponent(WeaponHandlingComponent.class));
        Assertions.assertTrue(item.hasComponent(HitboxComponent.class));
        Assertions.assertTrue(item.hasComponent(VisualTransformComponent.class));
        Assertions.assertTrue(item.hasComponent(TooltipComponent.class));
        Assertions.assertEquals(1.4f, item.getComponent(VisualTransformComponent.class).getScale().get(0), 0.001f);
        Assertions.assertEquals(0.25f, item.getComponent(VisualTransformComponent.class).getOffset().get(1), 0.001f);
        Assertions.assertEquals("&eAgile Blade", item.tooltipData.tooltipItemCategory);
        Assertions.assertEquals("&7Fast sweeping strikes.", item.tooltipData.tooltipItemDescription);

        // Rebuild after clearing transient components simulates Gson network sync
        CombatItem copy = new CombatItem();
        copy.attributes = item.attributes;
        copy.handling = item.handling;
        copy.hitboxData = item.hitboxData;
        copy.tooltipData = item.tooltipData;
        copy.scale = item.scale;
        copy.offset = item.offset;
        copy.rebuildComponents();
        Assertions.assertTrue(copy.hasComponent(WeaponHandlingComponent.class));
        Assertions.assertTrue(copy.hasComponent(VisualTransformComponent.class));
        Assertions.assertTrue(copy.hasComponent(TooltipComponent.class));

        // 2. Augment with loose visuals/tooltip/attributes and toJson/fromJson round-trip
        String furyRaw = Files.readString(
                Path.of("src/main/resources/data/hackersandslashers/scripts/augments/fragments/fury_fragment.hns"),
                StandardCharsets.UTF_8
        );
        JsonObject furyJson = HnsExtensionInterpreter.interpret(furyRaw, "fury_fragment.hns");
        RuneDefinition fury = HnsObjectSchema.of(RuneDefinition.class).fromJson(furyJson, ResourceLocation.parse("hackersandslashers:fury_fragment"));
        Assertions.assertEquals(AugmentType.FRAGMENT, fury.getAugmentType());
        Assertions.assertTrue(fury.hasComponent(AttributesComponent.class));
        Assertions.assertTrue(fury.hasComponent(TooltipComponent.class));
        Assertions.assertTrue(fury.hasComponent(AugmentVisualsComponent.class));
        Assertions.assertFalse(fury.tooltipAbilities().isEmpty());

        RuneDefinition syncedFury = HnsObjectSchema.of(RuneDefinition.class).fromJson(fury.toJson(), fury.getId());
        Assertions.assertEquals(fury.getName(), syncedFury.getName());
        Assertions.assertEquals(fury.getAugmentType(), syncedFury.getAugmentType());
        Assertions.assertEquals(fury.getColorModifier(), syncedFury.getColorModifier());

        // 3. Ultimate ability with loose AbilityActivationComponent
        ParsedHnsScript parsedUlt = HnsExtensionParser.parseScript("""
                ability {
                    setup {
                        id = "hackersandslashers:test_ult"
                        type = "ULTIMATE"
                        icon = "hackersandslashers:textures/gui/icons/test.png"
                        durationTicks = 40
                    }
                    cost {
                        requiredStylePoints = 90
                    }
                }
                """, "test_ult.hns");
        Ability ult = HnsObjectSchema.of(Ability.class).fromParsedScript(parsedUlt);
        Assertions.assertTrue(ult.hasComponent(AbilityActivationComponent.class));
        Assertions.assertEquals(90, ult.getComponent(AbilityActivationComponent.class).getRequiredStylePoints());

        // 4. weapon_vfx with loose impactParticle array (trail_slash.hns) and toJson/fromJson round-trip
        String slashTrailRaw = Files.readString(
                Path.of("src/main/resources/data/hackersandslashers/scripts/weapon_vfx/trail_slash.hns"),
                StandardCharsets.UTF_8
        );
        TrailDefinition slashTrail = HnsObjectSchema.of(TrailDefinition.class).fromJson(HnsExtensionInterpreter.interpret(slashTrailRaw, "trail_slash.hns"));
        Assertions.assertTrue(slashTrail.hasComponent(TrailExtrasComponent.class));
        Assertions.assertFalse(slashTrail.getImpactParticles().isEmpty());
        TrailDefinition roundTrippedTrail = HnsObjectSchema.of(TrailDefinition.class).fromJson(slashTrail.toJson());
        Assertions.assertFalse(roundTrippedTrail.getImpactParticles().isEmpty());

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
                        attackRange = 3.5
                    }
                }
                """, "test_mob.hns");
        MobModifiersOverride mob = HnsObjectSchema.of(MobModifiersOverride.class).fromJson(mobJson);
        Assertions.assertEquals(2, mob.priority);
        Assertions.assertEquals(1, mob.modifiers.size());
        Assertions.assertTrue(mob.hasComponent(MobStancesComponent.class));
        Assertions.assertTrue(mob.hasComponent(MobPerceptionComponent.class));
        Assertions.assertTrue(mob.hasComponent(MobCombatComponent.class));
        Assertions.assertEquals(24, mob.perception.visionRange);
        Assertions.assertEquals(3.5f, mob.combat.attackRange);
    }

    @Test
    @DisplayName("Strict literal mode rejects removed aliases, mis-scoped properties, and cross-domain leaks")
    public void testStrictLiteralModeRejectsRemovedAliasesAndLeakyDomains() {
        ResourceLocation dummyId = ResourceLocation.parse("hackersandslashers:strict_test");

        // 1. duration alias removed on Ability (must be durationTicks)
        JsonObject abilityWithDurationAlias = HnsExtensionInterpreter.interpret("""
                ability {
                    setup {
                        id = "hackersandslashers:bad_dur"
                        type = "ACTIVE"
                        duration = 40
                    }
                }
                """, "bad_dur.hns");
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> HnsObjectSchema.of(Ability.class).fromJson(abilityWithDurationAlias, dummyId));

        // 2. color_modifier snake_case alias removed on RuneDefinition (must be colorModifier)
        JsonObject runeWithSnakeColor = HnsExtensionInterpreter.interpret("""
                augment {
                    setup {
                        type = "RUNE"
                        name = "Bad Color"
                        color_modifier = "#FFFFFF"
                    }
                }
                """, "bad_color.hns");
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> HnsObjectSchema.of(RuneDefinition.class).fromJson(runeWithSnakeColor, dummyId));

        // 3. damage_multiplier alias removed on WeaponComboStep inside FightStyle moveset (must be damageMultiplier)
        JsonObject styleWithSnakeStep = HnsExtensionInterpreter.interpret("""
                fightstyle {
                    setup {
                        stances {}
                        moveset {
                            onBasicAttack = [
                                {
                                    attack = "hackersandslashers:sword_1"
                                    damage_multiplier = 1.5
                                }
                            ]
                        }
                    }
                }
                """, "bad_step.hns");
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> HnsObjectSchema.of(FightStyle.class).fromJson(styleWithSnakeStep, dummyId));

        // 4. abilities and triggerItems rejected on FightStyle (domain isolation)
        JsonObject styleWithAbilities = HnsExtensionInterpreter.interpret("""
                fightstyle {
                    setup {
                        stances {}
                        moveset {}
                    }
                    abilities = ["hackersandslashers:parry"]
                }
                """, "leaky_style.hns");
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> HnsObjectSchema.of(FightStyle.class).fromJson(styleWithAbilities, dummyId));

        // 5. critAttack removed from CombatItem
        JsonObject itemWithCritAttack = HnsExtensionInterpreter.interpret("""
                combat_item {
                    setup {
                        applyTo { byKeywords = ["sword"] }
                        weaponCategory = "MELEE"
                        handedness = "ONE_HANDED"
                    }
                    critAttack = "hackersandslashers:hnsattack_crit_rh"
                }
                """, "bad_crit.hns");
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> HnsObjectSchema.of(CombatItem.class).fromJson(itemWithCritAttack, dummyId));

        // 6. weaponCategory missing on CombatItem rejected
        JsonObject itemWithoutWeaponCategory = HnsExtensionInterpreter.interpret("""
                combat_item {
                    setup {
                        applyTo { byKeywords = ["sword"] }
                        handedness = "ONE_HANDED"
                    }
                }
                """, "no_category.hns");
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> HnsObjectSchema.of(CombatItem.class).fromJson(itemWithoutWeaponCategory, dummyId));

        // 7. Non-object entries directly inside moveset {} rejected (strict MovesetData)
        JsonObject badMoveset = HnsExtensionInterpreter.interpret("""
                fightstyle {
                    setup {
                        stances {}
                        moveset {
                            lightAttack = [
                                {
                                    attack = "hackersandslashers:sword_1"
                                }
                            ]
                        }
                    }
                }
                """, "bad_moveset.hns");
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> HnsObjectSchema.of(FightStyle.class).fromJson(badMoveset, dummyId));

        // 8. Unknown keys inside literal sound layer objects rejected
        JsonObject badSoundLayer = HnsExtensionInterpreter.interpret("""
                fightstyle {
                    setup {
                        stances {}
                        moveset {
                            onBasicAttack = [
                                {
                                    attack = "hackersandslashers:sword_1"
                                    weaponSounds {
                                        swing = [
                                            {
                                                sound = "hackersandslashers:metal_medium_swing"
                                                bogusKey = true
                                            }
                                        ]
                                    }
                                }
                            ]
                        }
                    }
                }
                """, "bad_sound_layer.hns");
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> HnsObjectSchema.of(FightStyle.class).fromJson(badSoundLayer, dummyId));

        // 9. Legacy sound keys ('sounds', 'swingSound', 'impactSound') and scalar weaponSounds phases rejected
        for (String legacyBlock : List.of(
                "sounds { swing = [\"hackersandslashers:metal_medium_swing\"] }",
                "swingSound = \"hackersandslashers:metal_medium_swing\"",
                "impactSound = \"hackersandslashers:impact\"",
                "weaponSounds { swing = \"hackersandslashers:metal_medium_swing\" }"
        )) {
            JsonObject legacyStyle = HnsExtensionInterpreter.interpret("""
                    fightstyle {
                        setup {
                            stances {}
                            moveset {
                                onBasicAttack = [
                                    {
                                        attack = "hackersandslashers:sword_1"
                                        %s
                                    }
                                ]
                            }
                        }
                    }
                    """.formatted(legacyBlock), "legacy_sound_style.hns");
            Assertions.assertThrows(IllegalArgumentException.class,
                    () -> HnsObjectSchema.of(FightStyle.class).fromJson(legacyStyle, dummyId),
                    "Legacy or scalar sound syntax must be rejected: " + legacyBlock);
        }
    }
}

