package net.dndats.hackersandslashers.scripting;

import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hackersandslashers.impl.combat.resources.style.StyleResourceHelper;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.loaders.CombatResourceDefinitionLoader;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

/**
 * Tests verifying the unified {@link AbilityManager} & {@link AbilityHelper} lifecycle refactoring
 * (active skills, ultimates, cooldowns, non-hardcoded resource checks, and passive vs active separation).
 */
public class AbilityManagerTest {

    private Map<ResourceLocation, CombatResourceDefinition> savedDefinitions;

    @BeforeEach
    public void saveState() {
        this.savedDefinitions = CombatResourceDefinitionLoader.INSTANCE.getAllDefinitions();
        CombatResourceDefinitionLoader.INSTANCE.replaceAll(Map.of());
    }

    @AfterEach
    public void restoreState() {
        CombatResourceDefinitionLoader.INSTANCE.replaceAll(this.savedDefinitions);
        CombatResourceRegistry.unregisterNativeProvider(ResourceLocation.fromNamespaceAndPath("mod_x", "mana"));
    }

    @Test
    @DisplayName("Unified Ability parses keybind, cooldown, duration, and polymorphic cost for ACTIVE and ULTIMATE types")
    public void testUnifiedAbilityKeybindAndCostModel() {
        String activeSkillHns = """
                ability {
                    setup {
                        id = "mineterra:arcane_step"
                        type = "ACTIVE"
                        keybind = "ability_1"
                        durationTicks = 40
                        cooldownTicks = 100
                        param var powerBonus = 2.0
                    }
                    cost {
                        "mod_x:mana" | "energy" = [15.0, 2.5]
                        requireResource = false
                    }
                    events {
                        onAbilityCast {
                            heal { amount = powerBonus }
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(activeSkillHns, "arcane_step.hns");
        Assertions.assertNotNull(parsed);
        Ability ability = HnsObjectSchema.of(Ability.class).fromParsedScript(parsed);
        Assertions.assertNotNull(ability);

        Assertions.assertEquals(AbilityType.ACTIVE, ability.getType());
        Assertions.assertTrue(ability.isActiveTriggerable());
        Assertions.assertFalse(ability.isPassive());
        Assertions.assertEquals("ability_1", ability.getKeybind());
        Assertions.assertEquals(40, ability.getDurationTicks());
        Assertions.assertEquals(100, ability.getCooldownTicks());
        Assertions.assertEquals(2.0, ((Number) ability.getDeclaredParameters().get("powerBonus")).doubleValue(), 0.001);

        ResourceCostSpec costSpec = ability.getCostSpec();
        Assertions.assertFalse(costSpec.isEmpty());
        Assertions.assertEquals(2.5, costSpec.extractEnergyCost(), 0.001);

        // Null-safe lifecycle API assertions
        AbilityManager.clearPlayer(UUID.randomUUID());
        AbilityManager.reconcilePlayerStateOnLogin(null);
        StyleResourceHelper.syncStyleToClient(null);
        Assertions.assertEquals(100, StyleResourceHelper.getMaxStylePoints());
        Assertions.assertTrue(AbilityManager.getActiveAbilities(null).isEmpty());
        Assertions.assertNull(AbilityManager.getActiveUltimate(null));
        Assertions.assertFalse(AbilityManager.isAbilityActive(null, ability.getId()));
        Assertions.assertFalse(AbilityManager.isOnCooldown(null, ability.getId()));
    }

    @Test
    @DisplayName("AbilityHelper.mergeAbilityParameters merges declared defaults with weapon attachment overrides cleanly")
    public void testAbilityParamMergingAndFallbackCostWithoutHardcodedLimits() {
        String ultHns = """
                ability {
                    setup {
                        id = "mineterra:half_cost_ult"
                        type = "ULTIMATE"
                        param var damageScale = 1.5
                    }
                    cost {
                        style = 50
                        "mod_x:mana" | "energy" = [20.0, 1.0]
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(ultHns, "half_cost_ult.hns");
        Ability ult = HnsObjectSchema.of(Ability.class).fromParsedScript(parsed);
        Assertions.assertNotNull(ult);
        Assertions.assertEquals(AbilityType.ULTIMATE, ult.getType());
        Assertions.assertEquals(50, ult.getRequiredStylePoints());
        Assertions.assertEquals(50, ult.getCostSpec().extractStyleCost());
        Assertions.assertEquals(0, ult.getCostSpec().withoutPrimaryStyleClauses().extractStyleCost());
        Assertions.assertFalse(ult.getCostSpec().withoutPrimaryStyleClauses().isEmpty());

        // Proportional Style drain model over duration
        AbilityManager.ActiveAbilityInstance timedUlt = new AbilityManager.ActiveAbilityInstance(
                ult.getId(), ult, null, true, 120, 100, 100
        );
        Assertions.assertEquals(100, timedUlt.computeTargetStylePoints());
        Assertions.assertEquals(50, timedUlt.computeTargetStylePointsForRemaining(60));
        Assertions.assertEquals(0, timedUlt.computeTargetStylePointsForRemaining(0));
        Assertions.assertEquals(0, timedUlt.getStyleTargetAfterDrain());

        Map<String, Object> merged = AbilityHelper.mergeAbilityParameters(ult, Map.of("damageScale", 3.25));
        Assertions.assertNotNull(merged);
        Assertions.assertEquals(3.25, ((Number) merged.get("damageScale")).doubleValue(), 0.001);

        // Register a mock custom resource pool and ensure it resolves cleanly for Ability costs
        CombatResourceRegistry.registerNativeProvider(new ICombatResourceProvider() {
            @Override
            public ResourceLocation getId() {
                return ResourceLocation.fromNamespaceAndPath("mod_x", "mana");
            }

            @Override
            public double getCurrent(LivingEntity entity) {
                return 30.0;
            }

            @Override
            public double getMax(LivingEntity entity) {
                return 100.0;
            }

            @Override
            public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
                return true;
            }

            @Override
            public double restore(LivingEntity entity, double amount) {
                return amount;
            }

            @Override
            public void set(LivingEntity entity, double value) {
            }
        });

        Assertions.assertTrue(CombatResourceRegistry.hasAvailableResource("mod_x:mana"));
        Assertions.assertTrue(CombatResourceRegistry.isResourceActive(VanillaResourceProviders.STYLE_ID));
    }
}
