package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class SynergySystemTest {

    private Map<ResourceLocation, CombatItem> savedItems;
    private Map<ResourceLocation, FightStyle> savedStyles;

    @BeforeAll
    static void bootstrap() {
        HnsBootstrapManager.ensureBootstrapped();
    }

    @BeforeEach
    void saveRegistries() {
        this.savedItems = new HashMap<>(CombatItemLoader.INSTANCE.items);
        this.savedStyles = new HashMap<>(FightStyleLoader.INSTANCE.fightStyles);
        SynergyHelper.clearCache();
    }

    @AfterEach
    void restoreRegistries() {
        CombatItemLoader.INSTANCE.items.clear();
        CombatItemLoader.INSTANCE.items.putAll(this.savedItems);
        FightStyleLoader.INSTANCE.fightStyles.clear();
        FightStyleLoader.INSTANCE.fightStyles.putAll(this.savedStyles);
        SynergyHelper.clearCache();
    }

    @Test
    @DisplayName("SynergyHelper.canPairStats enforces MELEE category and valid synergy pair")
    public void testCanPairStatsConstraints() {
        CombatItem dagger = parseCombatItem("""
                combat_item {
                    setup {
                        fightstyle = dagger
                        weaponCategory = "MELEE"
                        weaponStyle = "DAGGER"
                        applyTo { byKeywords = ["dagger"] }
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }
                    synergies {
                        dagger {
                            weaponStyle = "DUAL_DAGGER"
                        }
                    }
                }
                """, "hackersandslashers:dagger");

        CombatItem bow = parseCombatItem("""
                combat_item {
                    setup {
                        fightstyle = dagger
                        weaponCategory = "RANGED"
                        weaponStyle = "BOW"
                        applyTo { byKeywords = ["bow"] }
                        handedness = "TWO_HANDED"
                        itemCategory = "WEAPON"
                    }
                    synergies {
                        dagger {
                            weaponStyle = "HYBRID"
                        }
                    }
                }
                """, "hackersandslashers:bow");

        CombatItem sword = parseCombatItem("""
                combat_item {
                    setup {
                        fightstyle = dagger
                        weaponCategory = "MELEE"
                        weaponStyle = "SWORD"
                        applyTo { byKeywords = ["sword"] }
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }
                }
                """, "hackersandslashers:sword");

        Assertions.assertTrue(SynergyHelper.canPairStats(dagger, dagger));
        Assertions.assertFalse(SynergyHelper.canPairStats(dagger, bow));
        Assertions.assertFalse(SynergyHelper.canPairStats(bow, dagger));
        Assertions.assertFalse(SynergyHelper.canPairStats(dagger, sword));
        Assertions.assertFalse(SynergyHelper.canPairStats(null, dagger));
        Assertions.assertFalse(SynergyHelper.canPairStats(dagger, null));
    }

    @Test
    @DisplayName("SynergiesComponent flattens nested setup blocks and preserves partial overrides")
    public void testSynergyNestedSetupAndPartialOverrides() {
        CombatItem base = parseCombatItem("""
                combat_item {
                    setup {
                        fightstyle = dagger
                        weaponCategory = "MELEE"
                        weaponStyle = "RAPIER"
                        applyTo { byKeywords = ["rapier"] }
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }
                    handling {
                        weight = 0.5
                        swayAmplitude = 0.25
                    }
                    hitboxData {
                        rangeMultiplier = 1.1
                        visuals {
                            trailThickness = 0.4
                        }
                    }
                    abilities = [ parry ]
                    synergies {
                        dagger {
                            setup {
                                handedness = "TWO_HANDED"
                                canOffhandAttack = true
                                scale = [1.2, 1.2, 1.2]
                                handling {
                                    swayAmplitude = 0.6
                                }
                                hitboxData {
                                    rangeMultiplier = 1.5
                                }
                                abilities = [
                                    power_attack {
                                        damageMultiplier = 2.0
                                    }
                                ]
                                tooltip {
                                    description = "Dual rapier & dagger stance"
                                }
                            }
                        }
                    }
                }
                """, "hackersandslashers:rapier");

        SynergyData synergy = base.synergies.get("dagger");
        Assertions.assertNotNull(synergy);

        CombatItem applied = synergy.applyTo(base);
        Assertions.assertNotNull(applied);
        Assertions.assertEquals(WeaponCategory.MELEE, applied.weaponCategory);
        Assertions.assertEquals("RAPIER", applied.weaponStyle);
        Assertions.assertEquals(WeaponHandedness.TWO_HANDED, applied.handedness);
        Assertions.assertTrue(applied.canOffhandAttack);
        Assertions.assertEquals(3, applied.scale.size());
        Assertions.assertEquals(1.2f, applied.scale.get(0));
        Assertions.assertEquals(0.5f, applied.handling.weight);
        Assertions.assertEquals(0.6f, applied.handling.sway_amplitude);
        Assertions.assertEquals(1.5f, applied.hitboxData.rangeMultiplier);
        Assertions.assertEquals(0.4f, applied.hitboxData.visuals.trailThickness);
        Assertions.assertEquals("Dual rapier & dagger stance", applied.tooltipData.tooltipItemDescription);

        AbilitiesComponent abilities = applied.getComponent(AbilitiesComponent.class);
        Assertions.assertNotNull(abilities);
        Assertions.assertTrue(abilities.getAbilityIds().contains(ResourceLocation.parse("hackersandslashers:parry")));
        Assertions.assertTrue(abilities.getAbilityIds().contains(ResourceLocation.parse("hackersandslashers:power_attack")));
    }

    @Test
    @DisplayName("SynergyHelper resolves compatible partner IDs reciprocally and across namespaces")
    public void testCompatibleSynergyIdsAndPartnerResolution() {
        CombatItem customDagger = parseCombatItem("""
                combat_item {
                    setup {
                        fightstyle = dagger
                        weaponCategory = "MELEE"
                        weaponStyle = "DAGGER"
                        applyTo { byKeywords = ["kris"] }
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }
                    synergies {
                        offhand_blade {
                            weaponStyle = "DUAL_CUSTOM"
                        }
                    }
                }
                """, "custommod:kris");

        CombatItem offhandBlade = parseCombatItem("""
                combat_item {
                    setup {
                        fightstyle = dagger
                        weaponCategory = "MELEE"
                        weaponStyle = "DAGGER"
                        applyTo { byKeywords = ["blade"] }
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }
                }
                """, "custommod:offhand_blade");

        CombatItem unrelatedMace = parseCombatItem("""
                combat_item {
                    setup {
                        fightstyle = dagger
                        weaponCategory = "MELEE"
                        weaponStyle = "MACE"
                        applyTo { byKeywords = ["mace"] }
                        handedness = "ONE_HANDED"
                        itemCategory = "WEAPON"
                    }
                }
                """, "hackersandslashers:mace");

        CombatItemLoader.INSTANCE.items.put(customDagger.getId(), customDagger);
        CombatItemLoader.INSTANCE.items.put(offhandBlade.getId(), offhandBlade);
        CombatItemLoader.INSTANCE.items.put(unrelatedMace.getId(), unrelatedMace);

        Assertions.assertEquals(
                ResourceLocation.parse("custommod:offhand_blade"),
                SynergyHelper.resolveSynergyPartnerId(customDagger.getId(), "offhand_blade")
        );
        Assertions.assertNull(SynergyHelper.resolveSynergyPartnerId(customDagger.getId(), "   "));

        Set<ResourceLocation> krisPartners = SynergyHelper.getCompatibleSynergyIds(customDagger);
        Assertions.assertEquals(Set.of(offhandBlade.getId()), krisPartners);

        Set<ResourceLocation> bladePartners = SynergyHelper.getCompatibleSynergyIds(offhandBlade);
        Assertions.assertEquals(Set.of(customDagger.getId()), bladePartners);

        Assertions.assertTrue(SynergyHelper.isSynergyEligible(customDagger));
        Assertions.assertTrue(SynergyHelper.isSynergyEligible(offhandBlade));
        Assertions.assertFalse(SynergyHelper.isSynergyEligible(unrelatedMace));
    }

    private static CombatItem parseCombatItem(String source, String id) {
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(source, id + ".hns");
        return HnsObjectSchema.of(CombatItem.class).fromParsedScript(parsed, ResourceLocation.parse(id));
    }
}
