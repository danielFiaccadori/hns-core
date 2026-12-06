package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.scripting.sync.HnsCombatDomainSync;

import net.dndats.hnscript.api.events.HnsScriptingRegisterEvent;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.enums.ResourceHudType;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.loaders.CombatResourceDefinitionLoader;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.dndats.hackersandslashers.utils.helper.DefenseModificationHelper;
import net.dndats.hnscript.api.annotations.HnsResource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Tests for Phase 4 HnScript Universality:
 * Polymorphic {@link ICombatResourceProvider}, data-driven {@code resource { ... }} definitions
 * (including {@code energy.hns} and {@code style.hns}), global {@code redirectTo} conversion rules,
 * fallback {@code cost { ... }} clauses on abilities and combo steps, {@code modifyDefense { resource = ... }},
 * and IMC {@code register_resource}.
 */
public class CombatResourceSystemTest {

    private final List<ResourceLocation> tempNativeProviders = new ArrayList<>();
    private Map<ResourceLocation, CombatResourceDefinition> savedDefinitions;

    @BeforeEach
    public void saveState() {
        this.savedDefinitions = new HashMap<>(CombatResourceDefinitionLoader.INSTANCE.getAllDefinitions());
        CombatResourceDefinitionLoader.INSTANCE.replaceAll(Map.of());
    }

    @AfterEach
    public void restoreState() {
        for (ResourceLocation id : this.tempNativeProviders) {
            CombatResourceRegistry.unregisterNativeProvider(id);
        }
        this.tempNativeProviders.clear();
        CombatResourceDefinitionLoader.INSTANCE.replaceAll(this.savedDefinitions);
    }

    @Test
    @DisplayName("Built-in base resources energy.hns and style.hns parse cleanly from disk and sync via ScriptSyncHelper")
    public void testBaseResourceScriptsAndSyncRoundtrip() throws Exception {
        Path energyPath = Path.of("src/main/resources/data/hackersandslashers/scripts/resources/energy.hns");
        Path stylePath = Path.of("src/main/resources/data/hackersandslashers/scripts/resources/style.hns");
        Assertions.assertTrue(Files.exists(energyPath), "Missing energy.hns");
        Assertions.assertTrue(Files.exists(stylePath), "Missing style.hns");

        String energySrc = Files.readString(energyPath);
        String styleSrc = Files.readString(stylePath);

        ParsedHnsScript energyParsed = HnsExtensionInterpreter.interpretScript(energySrc, "energy.hns");
        ParsedHnsScript styleParsed = HnsExtensionInterpreter.interpretScript(styleSrc, "style.hns");
        Assertions.assertNotNull(energyParsed);
        Assertions.assertNotNull(styleParsed);

        CombatResourceDefinition energyDef = HnsObjectSchema.of(CombatResourceDefinition.class).fromParsedScript(
                energyParsed, VanillaResourceProviders.ENERGY_ID
        );
        CombatResourceDefinition styleDef = HnsObjectSchema.of(CombatResourceDefinition.class).fromParsedScript(
                styleParsed, VanillaResourceProviders.STYLE_ID
        );

        Assertions.assertNotNull(energyDef);
        Assertions.assertEquals(10.0, energyDef.getMax(), 0.001);
        Assertions.assertTrue(energyDef.isEnabled());
        Assertions.assertEquals(40, energyDef.getRegeneration().delayAfterUseTicks());
        Assertions.assertEquals(7, energyDef.getRegeneration().minFoodLevel());
        Assertions.assertTrue(energyDef.getRegeneration().pauseWhileDefending());
        Assertions.assertEquals(ResourceHudType.PILLS, energyDef.getHudSpec().type());
        Assertions.assertEquals(5, energyDef.getHudSpec().pills());
        Assertions.assertEquals(2, energyDef.getHudSpec().segmentsPerPill());
        Assertions.assertEquals(0xB21AFF, energyDef.getHudSpec().colorRgb());

        Assertions.assertNotNull(styleDef);
        Assertions.assertEquals(100.0, styleDef.getMax(), 0.001);
        Assertions.assertEquals(200, styleDef.getDecayDelayTicks());
        Assertions.assertEquals(ResourceHudType.NONE, styleDef.getHudSpec().type());

        // Custom datapack pool roundtrips cleanly through ScriptSyncHelper GZIP compression
        String bloodHns = """
                resource {
                    setup {
                        id = "mineterra:blood_charges"
                        aliases = ["blood"]
                        max = 5.0
                        initial = 1.0
                        decayPerSecond = 0.5
                        decayDelayTicks = 120
                    }
                    hud {
                        renderer = "segmented_gems"
                    }
                }
                """;
        CombatResourceDefinition bloodDef = HnsObjectSchema.of(CombatResourceDefinition.class).fromParsedScript(
                HnsExtensionInterpreter.interpretScript(bloodHns, "blood_charges.hns"),
                ResourceLocation.fromNamespaceAndPath("mineterra", "blood_charges")
        );
        ScriptSyncHelper.SyncBundle bundle = new ScriptSyncHelper.SyncBundle();
        bundle.categories.put(HnsCombatDomainSync.CATEGORY_RESOURCES, new ScriptSyncHelper.CategorySyncData(
                Map.of(
                        "hackersandslashers:energy", energySrc,
                        "hackersandslashers:style", styleSrc,
                        "mineterra:blood_charges", bloodHns
                )
        ));
        ScriptSyncHelper.SyncBundle decoded = ScriptSyncHelper.decompressBundle(ScriptSyncHelper.compressBundle(bundle));
        CombatResourceDefinitionLoader.INSTANCE.replaceAll(Map.of());
        HnsCombatDomainSync.applyResources(decoded.categories.get(HnsCombatDomainSync.CATEGORY_RESOURCES));

        Assertions.assertTrue(CombatResourceRegistry.hasAvailableResource("mineterra:blood_charges"));
        Assertions.assertTrue(CombatResourceRegistry.hasAvailableResource("blood"));
        CombatResourceDefinition syncedBlood = CombatResourceDefinitionLoader.INSTANCE.getDefinition(
                ResourceLocation.fromNamespaceAndPath("mineterra", "blood_charges")
        );
        Assertions.assertNotNull(syncedBlood);
        Assertions.assertEquals(5.0, syncedBlood.getMax(), 0.001);
        Assertions.assertEquals("segmented_gems", syncedBlood.getHudConfig().get("renderer").getAsString());
    }

    @Test
    @DisplayName("Global redirectTo scales consumptions/restores, hides default HUD cleanly, and falls back when target missing")
    public void testRedirectRulesAndScale() {
        // Test provider backed by an in-memory value map simulating ParCool stamina (no LivingEntity needed for logic math)
        final double[] staminaPool = {500.0};
        ResourceLocation parcoolStamina = ResourceLocation.fromNamespaceAndPath("parcool", "stamina");
        this.tempNativeProviders.add(parcoolStamina);

        ICombatResourceProvider mockParcool = new ICombatResourceProvider() {
            @Override
            public ResourceLocation getId() {
                return parcoolStamina;
            }

            @Override
            public double getCurrent(LivingEntity entity) {
                return staminaPool[0];
            }

            @Override
            public double getMax(LivingEntity entity) {
                return 1000.0;
            }

            @Override
            public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
                if (staminaPool[0] < amount) {
                    return false;
                }
                if (!simulate) {
                    staminaPool[0] -= amount;
                }
                return true;
            }

            @Override
            public double restore(LivingEntity entity, double amount) {
                double before = staminaPool[0];
                staminaPool[0] = Math.min(1000.0, before + amount);
                return staminaPool[0] - before;
            }

            @Override
            public void set(LivingEntity entity, double value) {
                staminaPool[0] = Math.max(0.0, Math.min(1000.0, value));
            }
        };

        // Load redirect rule pointing energy -> parcool:stamina with 100.0 scale BEFORE registering parcool
        String redirectHns = """
                resource {
                    setup {
                        id = "hackersandslashers:energy"
                        redirectTo = "parcool:stamina"
                        conversionScale = 100.0
                        hideDefaultHud = true
                    }
                }
                """;
        CombatResourceDefinition redirectDef = HnsObjectSchema.of(CombatResourceDefinition.class).fromParsedScript(
                HnsExtensionInterpreter.interpretScript(redirectHns, "energy_redirect.hns"),
                VanillaResourceProviders.ENERGY_ID
        );
        CombatResourceDefinitionLoader.INSTANCE.replaceAll(Map.of(redirectDef.getId(), redirectDef));

        // While ParCool is NOT registered, resolveTarget keeps HnS energy active and does NOT hide HUD
        var unredirected = CombatResourceRegistry.resolveTarget(VanillaResourceProviders.ENERGY_ID);
        Assertions.assertNotNull(unredirected);
        Assertions.assertFalse(unredirected.redirected());
        Assertions.assertEquals(VanillaResourceProviders.ENERGY_ID, unredirected.provider().getId());
        Assertions.assertFalse(CombatResourceRegistry.isDefaultHudHidden(VanillaResourceProviders.ENERGY_ID));

        // Once ParCool registers its provider (e.g. via typed event), energy seamlessly redirects with scale 100.0!
        HnsScriptingRegisterEvent event = new HnsScriptingRegisterEvent();
        event.registerResource(mockParcool);

        var redirected = CombatResourceRegistry.resolveTarget(VanillaResourceProviders.ENERGY_ID);
        Assertions.assertNotNull(redirected);
        Assertions.assertTrue(redirected.redirected());
        Assertions.assertEquals(parcoolStamina, redirected.provider().getId());
        Assertions.assertEquals(100.0, redirected.scale(), 0.001);
        Assertions.assertTrue(CombatResourceRegistry.isDefaultHudHidden(VanillaResourceProviders.ENERGY_ID));

        // Consuming 2.0 "energy" via resolved target drains 200.0 from parcool:stamina (500 -> 300)
        Assertions.assertTrue(redirected.provider().tryConsume(null, 2.0 * redirected.scale(), false));
        Assertions.assertEquals(300.0, staminaPool[0], 0.001);
        // Restoring 1.5 "energy" adds 150.0 (300 -> 450)
        Assertions.assertEquals(150.0, redirected.provider().restore(null, 1.5 * redirected.scale()), 0.001);
        Assertions.assertEquals(450.0, staminaPool[0], 0.001);
    }

    @Test
    @DisplayName("Fallback cost chains, disabled energy free bypass vs requireResource, and modifyDefense resource parse cleanly")
    public void testCostFallbackChainsAndDisabledBehavior() {
        // Parse an ability using multi-resource fallback chain syntax inside cost { ... }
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

        // Execute onDefenseHit -> DefenseModifierState must capture fallback resource target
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

        // Verify disabled energy behavior (rule 2 vs rule 3) via resolveFirstAvailable
        String disabledEnergyHns = """
                resource {
                    setup {
                        id = "hackersandslashers:energy"
                        enabled = false
                    }
                }
                """;
        CombatResourceDefinition disabledDef = HnsObjectSchema.of(CombatResourceDefinition.class).fromParsedScript(
                HnsExtensionInterpreter.interpretScript(disabledEnergyHns, "disabled_energy.hns"),
                VanillaResourceProviders.ENERGY_ID
        );
        CombatResourceDefinitionLoader.INSTANCE.replaceAll(Map.of(disabledDef.getId(), disabledDef));

        Assertions.assertFalse(CombatResourceRegistry.hasAvailableResource("energy"));
        Assertions.assertFalse(CombatResourceRegistry.hasAvailableResource("\"irons_spellbooks:mana\" | \"energy\""));
        Assertions.assertFalse(CombatResourceRegistry.isResourceActive(VanillaResourceProviders.ENERGY_ID));

        // Verify combo step also parses cost { ... }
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

    @HnsResource
    public static class TestAnnotatedManaProvider implements ICombatResourceProvider {
        private double mana = 100.0;

        @Override
        public ResourceLocation getId() {
            return ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "mana");
        }

        @Override
        public List<String> getAliases() {
            return List.of("mana");
        }

        @Override
        public double getCurrent(LivingEntity entity) {
            return this.mana;
        }

        @Override
        public double getMax(LivingEntity entity) {
            return 200.0;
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
            this.mana = Math.min(200.0, before + amount);
            return this.mana - before;
        }

        @Override
        public void set(LivingEntity entity, double value) {
            this.mana = Math.max(0.0, Math.min(200.0, value));
        }
    }

    @Test
    @DisplayName("@HnsResource provider and resource builtins/actions integrate declaratively")
    public void testAnnotatedResourceAndBuiltins() {
        ResourceLocation manaId = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "mana");
        this.tempNativeProviders.add(manaId);

        HnsAnnotationManager.registerAnnotatedClass(TestAnnotatedManaProvider.class);

        Assertions.assertNotNull(CombatResourceRegistry.resolveResourceId("irons_spellbooks:mana"));
        Assertions.assertNotNull(CombatResourceRegistry.resolveResourceId("mana"));
        CombatResourceRegistry.ResolvedTarget resolved = CombatResourceRegistry.resolveFirstAvailable("mana");
        Assertions.assertNotNull(resolved);
        Assertions.assertEquals(200.0, resolved.provider().getMax(null), 0.001);
        Assertions.assertTrue(resolved.provider().tryConsume(null, 25.0, false));
        Assertions.assertEquals(75.0, resolved.provider().getCurrent(null), 0.001);
        Assertions.assertEquals(10.0, resolved.provider().restore(null, 10.0), 0.001);
        Assertions.assertEquals(85.0, resolved.provider().getCurrent(null), 0.001);

        // HnScript expression parsing for hasResource / resource / resourceMax / resourcePct + consumeResource action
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
        // Without a real LivingEntity in this unit test, entity-bound reads safely return 0.0
        Assertions.assertEquals(0.0, ScriptExecutionContext.toDouble(execCtx.getVariable("curMana")), 0.001);
        Assertions.assertTrue(ActionExecutor.isRegistered("consumeResource"));
        Assertions.assertTrue(ActionExecutor.isRegistered("restoreResource"));
        Assertions.assertTrue(ActionExecutor.isRegistered("setResource"));
    }
}
