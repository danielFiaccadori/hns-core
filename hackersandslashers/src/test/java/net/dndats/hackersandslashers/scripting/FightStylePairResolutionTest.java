package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.scripting.enums.UsedHand;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.utils.helper.FightStyleHelper;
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

/**
 * Tests for the clean {@code MovesetData}, {@code canOffhandAttack}, and bidirectional {@code withOffhand}
 * pair resolution architecture.
 */
public class FightStylePairResolutionTest {

    @BeforeAll
    static void bootstrap() {
        HnsBootstrapManager.ensureBootstrapped();
    }

    @Test
    @DisplayName("WeaponHandedness exposes only ONE_HANDED and TWO_HANDED, and canOffhandAttack parses cleanly")
    public void testHandednessAndCanOffhandAttack() throws Exception {
        Assertions.assertEquals(2, WeaponHandedness.values().length);

        String shieldSource = Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/combat_items/shield.hns"));
        ParsedHnsScript parsedShield = HnsExtensionInterpreter.interpretScript(shieldSource, "combat_items/shield.hns");
        CombatItem shield = HnsObjectSchema.of(CombatItem.class).fromParsedScript(
                parsedShield, ResourceLocation.parse("hackersandslashers:shield"));
        Assertions.assertEquals(WeaponHandedness.ONE_HANDED, shield.handedness);
        Assertions.assertTrue(shield.canOffhandAttack);

        String punchesSource = Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/combat_items/punches.hns"));
        ParsedHnsScript parsedPunches = HnsExtensionInterpreter.interpretScript(punchesSource, "combat_items/punches.hns");
        CombatItem punches = HnsObjectSchema.of(CombatItem.class).fromParsedScript(
                parsedPunches, ResourceLocation.parse("hackersandslashers:punches"));
        Assertions.assertEquals(WeaponHandedness.ONE_HANDED, punches.handedness);
        Assertions.assertTrue(punches.canOffhandAttack);
    }

    @Test
    @DisplayName("withOffhand resolves weaponStyle, empty, and namespaced fightstyle IDs bidirectionally with RIGHT/LEFT mirror")
    public void testBidirectionalWithOffhandResolution() {
        String swordStyleHns = """
                fightstyle {
                    setup {
                        stances {
                            onIdle = "hackersandslashers:hns_sword_idle"
                            onDefense = "hackersandslashers:hns_sword_parry"
                        }
                        moveset {
                            onBasicAttack = [
                                {
                                    attack = "hackersandslashers:sword_slash"
                                    usedHand = "RIGHT"
                                }
                            ]
                            onMountedAttack = [
                                {
                                    attack = "hackersandslashers:mounted_slash"
                                    usedHand = "RIGHT"
                                }
                            ]
                        }
                    }
                }
                """;
        String pistolStyleHns = """
                fightstyle {
                    setup {
                        stances {
                            onIdle = "modx:pistol_idle"
                        }
                        moveset {
                            onBasicAttack = [
                                {
                                    attack = "modx:pistol_shot"
                                    usedHand = "RIGHT"
                                }
                            ]
                        }
                        withOffhand {
                            sword {
                                stances {
                                    onIdle = "modx:pistol_and_sword_idle"
                                }
                                moveset {
                                    onBasicAttack = [
                                        {
                                            attack = "modx:pistol_shot"
                                            usedHand = "RIGHT"
                                        },
                                        {
                                            attack = "hackersandslashers:sword_slash"
                                            usedHand = "LEFT"
                                        }
                                    ]
                                }
                            }
                            "hackersandslashers:sword" {
                                moveset {
                                    onBasicAttack = [
                                        {
                                            attack = "modx:namespaced_pistol_shot"
                                            usedHand = "RIGHT"
                                        }
                                    ]
                                }
                            }
                        }
                    }
                }
                """;

        FightStyle swordStyle = parseStyle(swordStyleHns, "hackersandslashers:sword");
        FightStyle pistolStyle = parseStyle(pistolStyleHns, "modx:pistol");

        CombatItem sword = buildItem("hackersandslashers:sword", "hackersandslashers:sword", "SWORD", swordStyle);
        CombatItem pistol = buildItem("modx:pistol", "modx:pistol", "PISTOL", pistolStyle);
        // Direct match (pistol main + sword off): namespaced "hackersandslashers:sword" takes priority over weaponStyle "sword"
        FightStyleHelper.ResolvedPair directNamespaced = FightStyleHelper.findOffhandPair(null, pistol, false, sword);
        Assertions.assertNotNull(directNamespaced);
        Assertions.assertFalse(directNamespaced.swappedHands());
        Assertions.assertEquals("modx:namespaced_pistol_shot",
                directNamespaced.override().moveset.onBasicAttack.get(0).moveId);

        // Reciprocal match (sword main + pistol off): sword has no withOffhand, so pistol.withOffhand resolves reciprocally with swappedHands = true
        FightStyleHelper.ResolvedPair reciprocalPair = FightStyleHelper.findOffhandPair(null, sword, false, pistol);
        Assertions.assertNotNull(reciprocalPair);
        Assertions.assertTrue(reciprocalPair.swappedHands());

        // "empty" offhand match on punches (bare hands)
        CombatItem punches = buildItem("hackersandslashers:punches", "hackersandslashers:punches", "PUNCHES",
                parseStyle("""
                        fightstyle {
                            setup {
                                stances { onDash = "one_handed_dash" }
                                moveset {
                                    onBasicAttack = [{ attack = "hackersandslashers:single_punch", usedHand = "RIGHT" }]
                                }
                                withOffhand {
                                    empty {
                                        moveset {
                                            onBasicAttack = [
                                                { attack = "hackersandslashers:dual_punch_r", usedHand = "RIGHT" },
                                                { attack = "hackersandslashers:dual_punch_l", usedHand = "LEFT" }
                                            ]
                                        }
                                    }
                                }
                            }
                        }
                        """, "hackersandslashers:punches"));

        CombatItem effectiveBareHands = FightStyleHelper.resolveEffectiveStats(null, punches, true, null);
        Assertions.assertNotNull(effectiveBareHands);
        Assertions.assertEquals(2, effectiveBareHands.moveset.onBasicAttack.size());
        Assertions.assertEquals("hackersandslashers:dual_punch_l", effectiveBareHands.moveset.onBasicAttack.get(1).moveId);

        // Reciprocal applyPairOverride test: pistol.withOffhand applied onto sword with swappedHands = true
        FightStyleHelper.ResolvedPair reversed = new FightStyleHelper.ResolvedPair(pistol.withOffhand.get("sword"), true);
        CombatItem reversedEffective = FightStyleHelper.applyPairOverride(sword, reversed);
        Assertions.assertNotNull(reversedEffective);
        Assertions.assertEquals("modx:pistol_and_sword_idle", reversedEffective.stances.onIdle.thirdPerson);
        Assertions.assertEquals("hackersandslashers:hns_sword_parry", reversedEffective.stances.onDefense.thirdPerson);
        Assertions.assertEquals(1, reversedEffective.moveset.onMountedAttack.size(), "Mounted attack should inherit fallback");
        WeaponComboStep step0 = reversedEffective.moveset.onBasicAttack.get(0);
        WeaponComboStep step1 = reversedEffective.moveset.onBasicAttack.get(1);
        Assertions.assertEquals(UsedHand.LEFT, step0.usedHand, "Pistol RIGHT becomes LEFT on reciprocal match");
        Assertions.assertEquals(UsedHand.RIGHT, step1.usedHand, "Sword LEFT becomes RIGHT on reciprocal match");

        // Verify original cached pistol style steps were NOT mutated by reciprocal mirroring
        Assertions.assertEquals(UsedHand.RIGHT, pistol.withOffhand.get("sword").moveset.onBasicAttack.get(0).usedHand);
    }

    @Test
    @DisplayName("Real katana.hns dual stances and knife.hns dagger pairing deserialize into withOffhand cleanly")
    public void testRealMigratedFightStyles() throws Exception {
        String katanaSource = Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/fightstyles/katana.hns"));
        FightStyle katanaStyle = parseStyle(katanaSource, "hackersandslashers:katana");
        Assertions.assertTrue(katanaStyle.withOffhand.containsKey("katana"));
        Assertions.assertEquals("hackersandslashers:hns_dual_handed_katana_idle",
                katanaStyle.withOffhand.get("katana").stances.onIdle.thirdPerson);

        String knifeSource = Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/fightstyles/knife.hns"));
        FightStyle knifeStyle = parseStyle(knifeSource, "hackersandslashers:knife");
        Assertions.assertTrue(knifeStyle.withOffhand.containsKey("dagger"));
        Assertions.assertFalse(knifeStyle.withOffhand.get("dagger").moveset.onBasicAttack.isEmpty());
    }

    private static FightStyle parseStyle(String source, String id) {
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(source, id + ".hns");
        FightStyle style = HnsObjectSchema.of(FightStyle.class).fromParsedScript(parsed, ResourceLocation.parse(id));
        style.populateFromParsedScript(parsed);
        return style;
    }

    private static CombatItem buildItem(String id, String fightstyleId, String weaponStyle, FightStyle style) {
        CombatItem item = new CombatItem(ResourceLocation.parse(id));
        item.fightstyle = fightstyleId;
        item.weaponStyle = weaponStyle;
        item.weaponCategory = WeaponCategory.MELEE;
        item.handedness = WeaponHandedness.ONE_HANDED;
        item.stances = style.stances;
        item.moveset = style.moveset;
        item.withOffhand.putAll(style.withOffhand);
        return item;
    }
}
