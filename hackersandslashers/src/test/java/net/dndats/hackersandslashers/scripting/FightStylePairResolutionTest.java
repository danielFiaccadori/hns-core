package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.enums.UsedHand;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.SynergyData;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

public class FightStylePairResolutionTest {

    @BeforeAll
    static void bootstrap() {
        HnsBootstrapManager.ensureBootstrapped();
    }

    @Test
    @DisplayName("WeaponHandedness and canOffhandAttack parse cleanly for shield and punches")
    public void testHandednessAndCanOffhandAttack() throws Exception {
        Assertions.assertEquals(2, WeaponHandedness.values().length);

        CombatItem shield = parseCombatItemFromPath(
                "src/main/resources/data/hackersandslashers/scripts/combat_items/shield.hns",
                "combat_items/shield.hns",
                "hackersandslashers:shield"
        );
        Assertions.assertEquals(WeaponHandedness.ONE_HANDED, shield.handedness);
        Assertions.assertTrue(shield.canOffhandAttack);

        CombatItem punches = parseCombatItemFromPath(
                "src/main/resources/data/hackersandslashers/scripts/combat_items/punches.hns",
                "combat_items/punches.hns",
                "hackersandslashers:punches"
        );
        Assertions.assertEquals(WeaponHandedness.ONE_HANDED, punches.handedness);
        Assertions.assertTrue(punches.canOffhandAttack);
    }

    @Test
    @DisplayName("Synergy resolution prioritizes right hand and falls back reciprocally to left hand")
    public void testSynergyPriorityAndBidirectionalFallback() {
        FightStyle dualStyle = parseStyle("""
                fightstyle {
                    setup {
                        stances {
                            onIdle = "hackersandslashers:dual_idle"
                        }
                        moveset {
                            onBasicAttack = [
                                { attack = "hackersandslashers:slash_r", usedHand = "RIGHT" },
                                { attack = "hackersandslashers:slash_l", usedHand = "LEFT" }
                            ]
                        }
                    }
                }
                """, "hackersandslashers:dual_style");
        FightStyle altDualStyle = parseStyle("""
                fightstyle {
                    setup {
                        stances {
                            onIdle = "hackersandslashers:alt_dual_idle"
                        }
                        moveset {
                            onBasicAttack = [
                                { attack = "hackersandslashers:alt_r", usedHand = "RIGHT" }
                            ]
                        }
                    }
                }
                """, "hackersandslashers:alt_dual_style");
        FightStyleLoader.INSTANCE.fightStyles.put(ResourceLocation.parse("hackersandslashers:dual_style"), dualStyle);
        FightStyleLoader.INSTANCE.fightStyles.put(ResourceLocation.parse("hackersandslashers:alt_dual_style"), altDualStyle);

        CombatItem rapier = parseCombatItem("""
                combat_item {
                    setup {
                        fightstyle = dagger
                        weaponCategory = "MELEE"
                        weaponStyle = "RAPIER"
                        applyTo { byKeywords = ["rapier"] }
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }
                    synergies {
                        dagger {
                            fightstyle = dual_style
                            attributes {
                                "hackersandslashers:armor_penetration" = 3.0
                            }
                        }
                    }
                }
                """, "hackersandslashers:rapier");

        CombatItem daggerNoSynergy = parseCombatItem("""
                combat_item {
                    setup {
                        fightstyle = dagger
                        weaponCategory = "MELEE"
                        weaponStyle = "DAGGER"
                        applyTo { byKeywords = ["dagger"] }
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }
                }
                """, "hackersandslashers:dagger");

        // Direct match on right hand (rapier)
        SynergyData direct = SynergyHelper.resolveEffectiveSynergy(rapier, daggerNoSynergy);
        Assertions.assertNotNull(direct);
        Assertions.assertEquals("hackersandslashers:dual_style", direct.fightstyle);

        // Reciprocal fallback when swapped (dagger on right has no entry, inherits rapier's synergy)
        SynergyData reciprocal = SynergyHelper.resolveEffectiveSynergy(daggerNoSynergy, rapier);
        Assertions.assertNotNull(reciprocal);
        Assertions.assertEquals("hackersandslashers:dual_style", reciprocal.fightstyle);

        // When left hand (dagger) also defines its own synergy for rapier, right hand always takes priority
        SynergyData daggerOverride = new SynergyData();
        daggerOverride.fightstyle = "hackersandslashers:alt_dual_style";
        daggerNoSynergy.synergies.put("rapier", daggerOverride);

        CombatItem mergedWhenDaggerRight = SynergyHelper.resolveEffectiveSynergy(daggerNoSynergy, rapier).applyTo(daggerNoSynergy);
        Assertions.assertEquals("hackersandslashers:alt_dual_idle", mergedWhenDaggerRight.stances.onIdle.thirdPerson);

        CombatItem mergedWhenRapierRight = SynergyHelper.resolveEffectiveSynergy(rapier, daggerNoSynergy).applyTo(rapier);
        Assertions.assertEquals("hackersandslashers:dual_idle", mergedWhenRapierRight.stances.onIdle.thirdPerson);
        Assertions.assertEquals(3.0, mergedWhenRapierRight.getAttributeAmount(ResourceLocation.parse("hackersandslashers:armor_penetration")));
    }

    @Test
    @DisplayName("Real dagger.hns, dual_daggers.hns, and punches.hns parse cleanly without withOffhand")
    public void testRealDaggerSynergyAndPunches() throws Exception {
        CombatItem dagger = parseCombatItemFromPath(
                "src/main/resources/data/hackersandslashers/scripts/combat_items/dagger.hns",
                "combat_items/dagger.hns",
                "hackersandslashers:dagger"
        );
        Assertions.assertTrue(dagger.synergies.containsKey("dagger"));
        SynergyData daggerSynergy = dagger.synergies.get("dagger");
        Assertions.assertNotNull(daggerSynergy);
        Assertions.assertEquals("hackersandslashers:dual_daggers", daggerSynergy.fightstyle);
        Assertions.assertNotNull(daggerSynergy.abilities);
        Assertions.assertTrue(daggerSynergy.abilities.getAbilityIds().contains(ResourceLocation.parse("hackersandslashers:power_attack")));

        FightStyle dualDaggers = parseStyle(
                Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/fightstyles/dual_daggers.hns")),
                "hackersandslashers:dual_daggers"
        );
        Assertions.assertEquals(2, dualDaggers.moveset.onBasicAttack.size());
        Assertions.assertEquals(UsedHand.RIGHT, dualDaggers.moveset.onBasicAttack.get(0).usedHand);
        Assertions.assertEquals(UsedHand.LEFT, dualDaggers.moveset.onBasicAttack.get(1).usedHand);
        Assertions.assertNotEquals(Boolean.TRUE, dualDaggers.moveset.onBasicAttack.get(1).mirror);

        FightStyle punches = parseStyle(
                Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/fightstyles/punches.hns")),
                "hackersandslashers:punches"
        );
        Assertions.assertEquals(2, punches.moveset.onBasicAttack.size());
        Assertions.assertEquals(UsedHand.LEFT, punches.moveset.onBasicAttack.get(1).usedHand);
        Assertions.assertEquals(Boolean.TRUE, punches.moveset.onBasicAttack.get(1).mirror);

        CombatItem appliedDagger = daggerSynergy.applyTo(dagger);
        AbilitiesComponent mergedAbilities = appliedDagger.getComponent(AbilitiesComponent.class);
        Assertions.assertNotNull(mergedAbilities);
        Assertions.assertTrue(mergedAbilities.getAbilityIds().contains(ResourceLocation.parse("hackersandslashers:backstab")));
        Assertions.assertTrue(mergedAbilities.getAbilityIds().contains(ResourceLocation.parse("hackersandslashers:parry")));
        Assertions.assertTrue(mergedAbilities.getAbilityIds().contains(ResourceLocation.parse("hackersandslashers:power_attack")));
    }

    private static FightStyle parseStyle(String source, String id) {
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(source, id + ".hns");
        FightStyle style = HnsObjectSchema.of(FightStyle.class).fromParsedScript(parsed, ResourceLocation.parse(id));
        style.populateFromParsedScript(parsed);
        return style;
    }

    private static CombatItem parseCombatItem(String source, String id) {
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(source, id + ".hns");
        return HnsObjectSchema.of(CombatItem.class).fromParsedScript(parsed, ResourceLocation.parse(id));
    }

    private static CombatItem parseCombatItemFromPath(String path, String sourceName, String id) throws Exception {
        String source = Files.readString(Path.of(path));
        return parseCombatItem(source, id);
    }
}
