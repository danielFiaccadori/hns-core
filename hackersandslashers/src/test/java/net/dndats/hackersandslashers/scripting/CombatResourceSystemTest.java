package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceTickManager;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.utils.helper.DefenseModificationHelper;
import net.dndats.hnscript.api.annotations.HnsResource;
import net.dndats.hnscript.api.events.HnsScriptingRegisterEvent;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hnscript.api.resources.ResourceHudStyle;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class CombatResourceSystemTest {

    private final List<ResourceLocation> tempProviders = new ArrayList<>();

    @AfterEach
    public void cleanupProviders() {
        for (ResourceLocation id : this.tempProviders) {
            CombatResourceRegistry.unregisterProvider(id);
        }
        this.tempProviders.clear();
    }

    @Test
    @DisplayName("Built-in @HnsResource providers expose canonical metadata, colors, HUD styles, and aliases")
    public void testBuiltinAnnotatedResources() {
        ICombatResourceProvider energy = CombatResourceRegistry.resolveProvider(VanillaResourceProviders.ENERGY_ID);
        Assertions.assertNotNull(energy);
        Assertions.assertEquals(10.0, energy.getMax(null), 0.001);
        Assertions.assertEquals(0xB21AFF, energy.getHudColor());
        Assertions.assertEquals(ResourceHudStyle.PILLS, energy.getHudStyle());
        Assertions.assertEquals(VanillaResourceProviders.ENERGY_ID, CombatResourceRegistry.resolveResourceId("energy"));
        Assertions.assertEquals(VanillaResourceProviders.ENERGY_ID, CombatResourceRegistry.resolveResourceId("stamina"));

        ICombatResourceProvider style = CombatResourceRegistry.resolveProvider(VanillaResourceProviders.STYLE_ID);
        Assertions.assertNotNull(style);
        Assertions.assertEquals(100.0, style.getMax(null), 0.001);
        Assertions.assertEquals(ResourceHudStyle.NONE, style.getHudStyle());
        Assertions.assertEquals(VanillaResourceProviders.STYLE_ID, CombatResourceRegistry.resolveResourceId("style"));
        Assertions.assertEquals(VanillaResourceProviders.STYLE_ID, CombatResourceRegistry.resolveResourceId("style_points"));
    }

    @Test
    @DisplayName("Custom @HnsResource provider reads annotation defaults, supports regenerateResource, and respects isEnabled")
    public void testAnnotatedCustomResourceAndLifecycle() {
        ResourceLocation bloodId = ResourceLocation.fromNamespaceAndPath("mineterra", "blood_charges");
        this.tempProviders.add(bloodId);

        HnsAnnotationManager.registerAnnotatedClass(TestBloodChargesResource.class);

        ICombatResourceProvider provider = CombatResourceRegistry.resolveProvider(bloodId);
        Assertions.assertNotNull(provider);
        Assertions.assertEquals(5.0, provider.getMax(null), 0.001);
        Assertions.assertEquals(0xAA0000, provider.getHudColor());
        Assertions.assertEquals(ResourceHudStyle.BAR, provider.getHudStyle());
        Assertions.assertSame(provider, CombatResourceRegistry.resolveFirstAvailable("blood"));

        Assertions.assertEquals(3.0, provider.getCurrent(null), 0.001);
        provider.regenerateResource(null);
        Assertions.assertEquals(4.0, provider.getCurrent(null), 0.001);

        // Disabled provider is excluded from resolveProvider and hasAvailableResource
        ResourceLocation disabledId = ResourceLocation.fromNamespaceAndPath("test", "disabled_pool");
        this.tempProviders.add(disabledId);
        HnsScriptingRegisterEvent event = new HnsScriptingRegisterEvent();
        event.registerResource(new ICombatResourceProvider() {
            @Override
            public ResourceLocation getId() {
                return disabledId;
            }

            @Override
            public boolean isEnabled() {
                return false;
            }

            @Override
            public double getCurrent(LivingEntity entity) {
                return 0.0;
            }

            @Override
            public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
                return false;
            }

            @Override
            public double restore(LivingEntity entity, double amount) {
                return 0.0;
            }

            @Override
            public void set(LivingEntity entity, double value) {
            }
        });

        Assertions.assertFalse(CombatResourceRegistry.isResourceActive(disabledId));
        Assertions.assertFalse(CombatResourceRegistry.hasAvailableResource("test:disabled_pool"));
        Assertions.assertDoesNotThrow(() -> ResourceTickManager.tickResources(null));
    }

    @Test
    @DisplayName("Fallback cost chains, modifyDefense resource target, and combo step costSpec parse cleanly")
    public void testCostFallbackChainsAndModifyDefense() {
        String abilityHns = """
                ability {
                    setup {
                        id = "mineterra:arcane_slash"
                        type = "ACTIVE"
                    }
                    cost {
                        "irons_spellbooks:mana" | "energy" = [25.0, 3.0]
                        requireResource = false
                    }
                    events {
                        onDefenseHit {
                            modifyDefense {
                                resource = "irons_spellbooks:mana" | "energy"
                                energyCostMultiplier = 2.0
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsedAbility = HnsExtensionInterpreter.interpretScript(abilityHns, "arcane_slash.hns");
        Assertions.assertNotNull(parsedAbility);
        Ability ability = HnsObjectSchema.of(Ability.class).fromParsedScript(parsedAbility);
        Assertions.assertNotNull(ability);

        ResourceCostSpec costSpec = ability.getCostSpec();
        Assertions.assertFalse(costSpec.isEmpty());
        Assertions.assertFalse(costSpec.requireResource());
        Assertions.assertEquals(1, costSpec.clauses().size());
        Assertions.assertEquals(List.of("irons_spellbooks:mana", "hackersandslashers:energy"),
                costSpec.clauses().get(0).resourceChain());
        Assertions.assertEquals(List.of(25.0, 3.0), costSpec.clauses().get(0).amounts());
        Assertions.assertEquals(3.0, costSpec.extractEnergyCost(), 0.001);

        DefenseModificationHelper.DefenseModifierState state = new DefenseModificationHelper.DefenseModifierState();
        DefenseModificationHelper.DefenseModifierState prev = DefenseModificationHelper.pushDefenseModifierScope(state);
        try {
            ScriptEventBlock onDefHit = ability.getEventBlock("onDefenseHit");
            Assertions.assertNotNull(onDefHit);
            onDefHit.execute(new ScriptExecutionContext(new CombatContext(null, null, null, null)));
        } finally {
            DefenseModificationHelper.popDefenseModifierScope(prev);
        }
        Assertions.assertEquals("irons_spellbooks:mana | energy", state.getResourceTarget());
        Assertions.assertEquals(8.0f, state.resolveEnergyCost(4.0f), 0.001f);

        String comboItemHns = """
                combat_item {
                    setup { id = "minecraft:iron_sword" }
                    combos = [
                        {
                            attack = "hackersandslashers:hnsattack_one_handed_slash"
                            cost {
                                "mod_x:mana" | "energy" = [15.0, 2.0]
                                requireResource = true
                            }
                        }
                    ]
                }
                """;
        ParsedHnsScript parsedItem = HnsExtensionInterpreter.interpretScript(comboItemHns, "sword_cost.hns");
        Assertions.assertNotNull(parsedItem);
        WeaponComboStep step = HnsComponentSchema.of(WeaponComboStep.class).instantiateAndPopulate(
                parsedItem.rootObject().getAsJsonArray("combos").get(0).getAsJsonObject(),
                null
        );
        Assertions.assertTrue(step.resolveEffectiveCostSpec().requireResource());
        Assertions.assertEquals(2.0, step.resolveEffectiveCostSpec().extractEnergyCost(), 0.001);
    }

    @Test
    @DisplayName("@HnsResource provider with custom maxValue and HnScript resource builtins work declaratively")
    public void testAnnotatedManaAndBuiltins() {
        ResourceLocation manaId = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "mana");
        this.tempProviders.add(manaId);

        HnsAnnotationManager.registerAnnotatedClass(TestAnnotatedManaProvider.class);

        Assertions.assertNotNull(CombatResourceRegistry.resolveResourceId("irons_spellbooks:mana"));
        Assertions.assertNotNull(CombatResourceRegistry.resolveResourceId("mana"));
        ICombatResourceProvider resolved = CombatResourceRegistry.resolveFirstAvailable("mana");
        Assertions.assertNotNull(resolved);
        Assertions.assertEquals(200.0, resolved.getMax(null), 0.001);
        Assertions.assertTrue(resolved.tryConsume(null, 25.0, false));
        Assertions.assertEquals(75.0, resolved.getCurrent(null), 0.001);
        Assertions.assertEquals(10.0, resolved.restore(null, 10.0), 0.001);
        Assertions.assertEquals(85.0, resolved.getCurrent(null), 0.001);

        String scriptHns = """
                combat_item {
                    local var manaAvail = false
                    local var curMana = -1.0
                    local var maxMana = -1.0
                    local var pctMana = -1.0
                    events {
                        onAttackHit {
                            manaAvail = hasResource("irons_spellbooks:mana" | "energy")
                            curMana = resource("irons_spellbooks:mana" | "energy")
                            maxMana = resourceMax("mana")
                            pctMana = resourcePct("mana")
                            optional consumeResource {
                                resource = "mana" | "energy"
                                amount = 10.0
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(scriptHns, "resource_builtins_test.hns");
        Assertions.assertNotNull(parsed);

        ScriptEventBlock block = parsed.eventBlocks().values().iterator().next();
        Assertions.assertNotNull(block);
        ScriptExecutionContext execCtx = new ScriptExecutionContext(new CombatContext(null, null, null, null));
        block.execute(execCtx);

        Assertions.assertEquals(Boolean.TRUE, execCtx.getVariable("manaAvail"));
        Assertions.assertEquals(0.0, ScriptExecutionContext.toDouble(execCtx.getVariable("curMana")), 0.001);
        Assertions.assertTrue(ActionExecutor.isRegistered("consumeResource"));
        Assertions.assertTrue(ActionExecutor.isRegistered("restoreResource"));
        Assertions.assertTrue(ActionExecutor.isRegistered("setResource"));
    }

    @HnsResource(
            id = "mineterra:blood_charges",
            aliases = {"blood"},
            maxValue = 5.0,
            color = "#AA0000",
            hud = ResourceHudStyle.BAR
    )
    public static class TestBloodChargesResource implements ICombatResourceProvider {
        private double value = 3.0;
        private final AtomicInteger regenTicks = new AtomicInteger();

        @Override
        public double getCurrent(LivingEntity entity) {
            return this.value;
        }

        @Override
        public void regenerateResource(LivingEntity entity) {
            this.regenTicks.incrementAndGet();
            restore(entity, 1.0);
        }

        @Override
        public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
            if (this.value < amount) {
                return false;
            }
            if (!simulate) {
                this.value -= amount;
            }
            return true;
        }

        @Override
        public double restore(LivingEntity entity, double amount) {
            double before = this.value;
            this.value = Math.min(getMax(entity), before + amount);
            return this.value - before;
        }

        @Override
        public void set(LivingEntity entity, double value) {
            this.value = Math.clamp(value, 0.0, getMax(entity));
        }
    }

    @HnsResource(
            id = "irons_spellbooks:mana",
            aliases = {"mana"},
            maxValue = 200.0,
            color = "#0099FF",
            hud = ResourceHudStyle.BAR
    )
    public static class TestAnnotatedManaProvider implements ICombatResourceProvider {
        private double mana = 100.0;

        @Override
        public double getCurrent(LivingEntity entity) {
            return this.mana;
        }

        @Override
        public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
            if (this.mana < amount) {
                return false;
            }
            if (!simulate) {
                this.mana -= amount;
            }
            return true;
        }

        @Override
        public double restore(LivingEntity entity, double amount) {
            double before = this.mana;
            this.mana = Math.min(getMax(entity), before + amount);
            return this.mana - before;
        }

        @Override
        public void set(LivingEntity entity, double value) {
            this.mana = Math.clamp(value, 0.0, getMax(entity));
        }
    }
}
