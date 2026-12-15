package net.dndats.hackersandslashers.scripting;

import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hackersandslashers.client.gui.CombatHudManager;
import net.dndats.hackersandslashers.client.gui.CombatHudManager.HudLayout;
import net.dndats.hackersandslashers.client.gui.CombatHudManager.OrderedSlotEntry;
import net.dndats.hackersandslashers.common.data.PlayerComboData;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerAbility;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncAbilityCooldown;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncActiveAbilities;
import net.dndats.hackersandslashers.impl.combat.events.CombatEventContextBuilder;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper.ResolvedAbility;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.actions.CombatActionSupport;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.actions.CombatGameplayActions;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.actions.CombatVisualActions;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hackersandslashers.impl.combat.resources.style.StyleResourceHelper;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.CombatResourceDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.Ability.AbilityHudFrame;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TooltipEntry;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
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

    @Test
    @DisplayName("Directional movement impulse, Ability input context, and heavy_stride.hns script resolve cleanly")
    public void testDirectionalMovementImpulseAndHeavyStrideScript() throws Exception {
        HnsBootstrapManager.ensureBootstrapped();

        // Yaw = 0 faces +Z (South); Left is +X, Right is -X
        Vec3 forward = CombatActionSupport.computeDirectionalImpulse(
                0.0f, 1.0f, 0.0f, 0.0, 0.05, 0.85, true, false, null, false
        );
        Assertions.assertEquals(0.0, forward.x, 1.0E-4);
        Assertions.assertEquals(0.05, forward.y, 1.0E-4);
        Assertions.assertEquals(0.85, forward.z, 1.0E-4);

        Vec3 backward = CombatActionSupport.computeDirectionalImpulse(
                0.0f, -1.0f, 0.0f, 0.0, 0.05, 0.85, true, false, null, false
        );
        Assertions.assertEquals(0.0, backward.x, 1.0E-4);
        Assertions.assertEquals(-0.85, backward.z, 1.0E-4);

        Vec3 strafeLeft = CombatActionSupport.computeDirectionalImpulse(
                0.0f, 0.0f, 1.0f, 0.0, 0.05, 0.85, true, false, null, false
        );
        Assertions.assertEquals(0.85, strafeLeft.x, 1.0E-4);
        Assertions.assertEquals(0.0, strafeLeft.z, 1.0E-4);

        // Diagonals remain normalized to horizontal magnitude 0.85
        Vec3 diag = CombatActionSupport.computeDirectionalImpulse(
                0.0f, 1.0f, 1.0f, 0.0, 0.0, 0.85, true, false, null, false
        );
        Assertions.assertEquals(0.85, Math.hypot(diag.x, diag.z), 1.0E-4);

        // Stationary falls back to forward
        Vec3 stationary = CombatActionSupport.computeDirectionalImpulse(
                0.0f, 0.0f, 0.0f, 0.0, 0.0, 0.85, true, false, null, false
        );
        Assertions.assertEquals(0.85, stationary.z, 1.0E-4);

        // Packet clamping and Ability domain parameter declarations
        C2S_PacketTriggerAbility packet = new C2S_PacketTriggerAbility("ability_1", 2.0f, -2.0f, true);
        Assertions.assertEquals(1.0f, packet.moveForward(), 1.0E-4f);
        Assertions.assertEquals(-1.0f, packet.moveStrafe(), 1.0E-4f);
        Assertions.assertTrue(packet.isAttacking());

        Assertions.assertTrue(CombatEventRegistry.ABILITY.hasParameter(EventPhase.PRE, "moveForward"));
        Assertions.assertTrue(CombatEventRegistry.ABILITY.hasParameter(EventPhase.PRE, "moveStrafe"));
        Assertions.assertTrue(CombatEventRegistry.ABILITY.hasParameter(EventPhase.PRE, "isAttacking"));

        // Actual heavy_stride.hns on disk parses cleanly with onAbilityCast event block
        Path heavyStridePath = Path.of("src/main/resources/data/hackersandslashers/scripts/abilities/greatsword/heavy_stride.hns");
        String script = Files.readString(heavyStridePath, StandardCharsets.UTF_8);
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(script, "heavy_stride.hns");
        Assertions.assertNotNull(parsed);
        Ability heavyStride = HnsObjectSchema.of(Ability.class).fromParsedScript(parsed);
        Assertions.assertNotNull(heavyStride);

        Assertions.assertEquals(AbilityType.ACTIVE, heavyStride.getType());
        Assertions.assertEquals(60, heavyStride.getCooldownTicks());
        Assertions.assertTrue(heavyStride.isActiveTriggerable());
        Assertions.assertFalse(heavyStride.getEventBlocks().isEmpty());
    }

    @Test
    @DisplayName("Combat HUD and tooltip preserve exact abilities list order including Ultimates")
    public void testOrderedAbilityHudAndTooltipPreservation() throws Exception {
        HnsBootstrapManager.ensureBootstrapped();

        Map<ResourceLocation, Ability> savedAbilities = new HashMap<>(AbilityLoader.INSTANCE.abilities);
        try {
            Ability ult = parseAbilityFromDisk("src/main/resources/data/hackersandslashers/scripts/ultimates/greatsword/greatsword_ultimate.hns");
            Ability stride = parseAbilityFromDisk("src/main/resources/data/hackersandslashers/scripts/abilities/greatsword/heavy_stride.hns");
            Ability heavyBlade = parseAbilityFromDisk("src/main/resources/data/hackersandslashers/scripts/abilities/greatsword/heavy_blade.hns");
            Ability powerAttack = parseAbilityFromDisk("src/main/resources/data/hackersandslashers/scripts/abilities/power_attack.hns");
            Ability parry = parseAbilityFromDisk("src/main/resources/data/hackersandslashers/scripts/abilities/parry.hns");
            Ability jumpAttack = parseAbilityFromDisk("src/main/resources/data/hackersandslashers/scripts/abilities/jump_attack.hns");

            for (Ability a : List.of(ult, stride, heavyBlade, powerAttack, parry, jumpAttack)) {
                AbilityLoader.INSTANCE.registerAbility(a);
            }

            String gsScript = Files.readString(
                    Path.of("src/main/resources/data/hackersandslashers/scripts/combat_items/greatsword.hns"),
                    StandardCharsets.UTF_8
            );
            CombatItem greatsword = HnsObjectSchema.of(CombatItem.class)
                    .fromParsedScript(HnsExtensionInterpreter.interpretScript(gsScript, "greatsword.hns"));
            Assertions.assertNotNull(greatsword);

            // Tooltip order: greatsword_ultimate -> heavy_stride -> heavy_blade
            List<TooltipEntry> tooltipEntries = AbilityHelper.resolveItemTooltipAbilities(greatsword);
            Assertions.assertEquals(3, tooltipEntries.size());
            Assertions.assertEquals("&bUltimate", tooltipEntries.get(0).title);
            Assertions.assertEquals("&Heavy stride", tooltipEntries.get(1).title);
            Assertions.assertEquals("&6Heavy blade", tooltipEntries.get(2).title);

            // Greatsword HUD order: greatsword_ultimate -> heavy_stride -> basic_attack (power_attack anchor) -> defense (parry anchor)
            List<ResolvedAbility> gsOrder = List.of(
                    new ResolvedAbility(ult, Map.of(), true, "ultimate"),
                    new ResolvedAbility(stride, Map.of(), true, "ability_1"),
                    new ResolvedAbility(heavyBlade, Map.of(), true, null),
                    new ResolvedAbility(powerAttack, Map.of(), true, null),
                    new ResolvedAbility(parry, Map.of(), true, null),
                    new ResolvedAbility(jumpAttack, Map.of(), true, null)
            );
            List<OrderedSlotEntry> gsPlan = CombatHudManager.buildOrderedSlotPlan(
                    gsOrder,
                    true,
                    true,
                    r -> r.ability().isActiveTriggerable()
            );
            Assertions.assertEquals(
                    List.of("hackersandslashers:greatsword_ultimate", "hackersandslashers:heavy_stride", CombatHudManager.SLOT_BASIC_ATTACK, CombatHudManager.SLOT_DEFENSE),
                    gsPlan.stream().map(OrderedSlotEntry::slotId).toList()
            );
            Assertions.assertEquals(AbilityHudFrame.ULTIMATE, gsPlan.get(0).frame());
            Assertions.assertEquals(AbilityHudFrame.ABILITY, gsPlan.get(1).frame());

            // Non-first Ultimate keeps its exact declared list position
            List<ResolvedAbility> midUltOrder = List.of(
                    new ResolvedAbility(stride, Map.of(), true, "ability_1"),
                    new ResolvedAbility(ult, Map.of(), true, "ultimate"),
                    new ResolvedAbility(powerAttack, Map.of(), true, null),
                    new ResolvedAbility(parry, Map.of(), true, null)
            );
            List<OrderedSlotEntry> midUltPlan = CombatHudManager.buildOrderedSlotPlan(
                    midUltOrder,
                    true,
                    true,
                    r -> r.ability().isActiveTriggerable()
            );
            Assertions.assertEquals(
                    List.of("hackersandslashers:heavy_stride", "hackersandslashers:greatsword_ultimate", CombatHudManager.SLOT_BASIC_ATTACK, CombatHudManager.SLOT_DEFENSE),
                    midUltPlan.stream().map(OrderedSlotEntry::slotId).toList()
            );
            Assertions.assertEquals(AbilityHudFrame.ABILITY, midUltPlan.get(0).frame());
            Assertions.assertEquals(AbilityHudFrame.ULTIMATE, midUltPlan.get(1).frame());

            // Layout geometry preserves non-overlapping slots when Ultimate is first or in the middle
            HudLayout ultFirstLayout = CombatHudManager.computeHudLayout(
                    List.of(AbilityHudFrame.ULTIMATE, AbilityHudFrame.ABILITY, AbilityHudFrame.ABILITY, AbilityHudFrame.ABILITY),
                    100,
                    200
            );
            Assertions.assertEquals(111, ultFirstLayout.trayX());
            Assertions.assertEquals(100, ultFirstLayout.placements().get(0).x());
            Assertions.assertEquals(124, ultFirstLayout.placements().get(1).x());
            Assertions.assertEquals(142, ultFirstLayout.placements().get(2).x());
            Assertions.assertEquals(160, ultFirstLayout.placements().get(3).x());

            HudLayout ultMiddleLayout = CombatHudManager.computeHudLayout(
                    List.of(AbilityHudFrame.ABILITY, AbilityHudFrame.ULTIMATE, AbilityHudFrame.ABILITY),
                    100,
                    200
            );
            Assertions.assertEquals(100, ultMiddleLayout.trayX());
            Assertions.assertEquals(105, ultMiddleLayout.placements().get(0).x());
            Assertions.assertEquals(123, ultMiddleLayout.placements().get(1).x());
            Assertions.assertEquals(147, ultMiddleLayout.placements().get(2).x());
        } finally {
            AbilityLoader.INSTANCE.abilities.clear();
            AbilityLoader.INSTANCE.abilities.putAll(savedAbilities);
        }
    }

    private static Ability parseAbilityFromDisk(String relativePath) throws Exception {
        String source = Files.readString(Path.of(relativePath), StandardCharsets.UTF_8);
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(source, Path.of(relativePath).getFileName().toString());
        Assertions.assertNotNull(parsed);
        Ability ability = HnsObjectSchema.of(Ability.class).fromParsedScript(parsed);
        Assertions.assertNotNull(ability);
        return ability;
    }

    @Test
    @DisplayName("resetCooldown action, sourceAbilityId NBT propagation, and double_sweep.hns resolve cleanly")
    public void testResetCooldownSyncPropagationAndDoubleSweep() throws Exception {
        HnsBootstrapManager.ensureBootstrapped();

        // sourceAbilityId survives PlayerComboData step NBT round-trip and populates event abilityId
        WeaponComboStep step = new WeaponComboStep();
        step.moveId = "hackersandslashers:hnsattack_katana_large_rightswing";
        step.tag = "double_sweep_1";
        step.sourceAbilityId = "hackersandslashers:double_sweep";

        CompoundTag savedStepTag = PlayerComboData.serializeStep(step);
        WeaponComboStep restoredStep = PlayerComboData.deserializeStep(savedStepTag);

        Assertions.assertNotNull(restoredStep);
        Assertions.assertEquals("hackersandslashers:double_sweep", restoredStep.sourceAbilityId);

        Map<String, Object> hitParams = CombatEventContextBuilder.buildParameters(
                null, null, restoredStep, CombatEventRegistry.ATTACK, null
        );
        Assertions.assertEquals("hackersandslashers:double_sweep", hitParams.get("abilityId"));

        // S2C_PacketSyncAbilityCooldown holds abilityId and ticks cleanly
        ResourceLocation sweepId = ResourceLocation.parse("hackersandslashers:double_sweep");
        S2C_PacketSyncAbilityCooldown syncPacket = new S2C_PacketSyncAbilityCooldown(sweepId, 0);
        Assertions.assertEquals(sweepId, syncPacket.abilityId());
        Assertions.assertEquals(0, syncPacket.remainingTicks());

        // Safe null-player execution of resetCooldown with explicit param or context abilityId
        CombatContext ctx = new CombatContext(null, null, null, null, restoredStep, hitParams);
        Assertions.assertDoesNotThrow(() -> CombatGameplayActions.resetCooldown(ctx, null));
        Assertions.assertDoesNotThrow(() -> CombatGameplayActions.resetCooldown(ctx, "hackersandslashers:double_sweep"));
        Assertions.assertDoesNotThrow(() -> CombatGameplayActions.resetCooldown(ctx, "hackersandslashers:double_sweep", 20));

        // double_sweep.hns parses cleanly with both onAbilityCast and onAttackHit blocks
        Ability doubleSweep = parseAbilityFromDisk("src/main/resources/data/hackersandslashers/scripts/abilities/katana/double_sweep.hns");
        Assertions.assertEquals(AbilityType.ACTIVE, doubleSweep.getType());
        Assertions.assertEquals(60, doubleSweep.getCooldownTicks());
        Assertions.assertTrue(doubleSweep.hasEventBlocks());
        Assertions.assertNotNull(doubleSweep.getEventBlock("onAbilityCast"));
        Assertions.assertNotNull(doubleSweep.getEventBlock("onAttackHit"));
    }

    @Test
    @DisplayName("event.subject resolves inside scoped contexts and rapier lunge.hns parses cleanly")
    public void testEventSubjectAndRapierLungeAbility() throws Exception {
        HnsBootstrapManager.ensureBootstrapped();

        // event.subject resolves cleanly inside ScriptExecutionContext (null player/subject -> null, non-null safe)
        ScriptExecutionContext rootCtx = new ScriptExecutionContext(null, null, null, null);
        Assertions.assertNull(rootCtx.getEventParameter("subject"));

        // lunge.hns using directional dash + afterimage + 3s basic-attack override parses cleanly
        Assertions.assertTrue(ActionExecutor.isRegistered("applyAfterimage"));
        Assertions.assertTrue(ActionExecutor.isVisualSafeAction("applyAfterimage"));
        Assertions.assertTrue(ActionExecutor.supportsAudience("applyAfterimage"));
        Assertions.assertDoesNotThrow(() -> CombatVisualActions.applyAfterimage(
                new CombatContext(null, null, null, null, null, Map.of()),
                ActionParams.EMPTY
        ));
        Ability lunge = parseAbilityFromDisk("src/main/resources/data/hackersandslashers/scripts/abilities/rapier/lunge.hns");
        Assertions.assertEquals(AbilityType.ACTIVE, lunge.getType());
        Assertions.assertEquals(60, lunge.getCooldownTicks());
        Assertions.assertEquals(60, lunge.getDurationTicks());
        Assertions.assertNotNull(lunge.getEventBlock("onAbilityCast"));
        Assertions.assertNotNull(lunge.getEventBlock("onAttackInput"));
        Assertions.assertNotNull(lunge.getEventBlock("onAbilityEnd"));

        // S2C_PacketSyncActiveAbilities holds active IDs and handles null player safely
        ResourceLocation lungeId = ResourceLocation.parse("hackersandslashers:lunge");
        S2C_PacketSyncActiveAbilities syncActivePacket = new S2C_PacketSyncActiveAbilities(List.of(lungeId));
        Assertions.assertEquals(List.of(lungeId), syncActivePacket.activeAbilityIds());
        Assertions.assertDoesNotThrow(() -> AbilityManager.applySyncedActiveAbilities(null, List.of(lungeId)));

        // rapier.hns attaches lunge cleanly after rapier_ultimate
        String rapierSrc = Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/combat_items/rapier.hns"), StandardCharsets.UTF_8);
        ParsedHnsScript parsedRapier = HnsExtensionInterpreter.interpretScript(rapierSrc, "rapier.hns");
        CombatItem rapier = HnsObjectSchema.of(CombatItem.class).fromParsedScript(parsedRapier);
        List<ResourceLocation> ids = List.copyOf(rapier.getComponent(AbilitiesComponent.class).getAbilityIds());
        int ultIdx = ids.indexOf(ResourceLocation.parse("hackersandslashers:rapier_ultimate"));
        int lungeIdx = ids.indexOf(ResourceLocation.parse("hackersandslashers:lunge"));
        Assertions.assertTrue(ultIdx >= 0 && lungeIdx == ultIdx + 1, "Expected lunge immediately after rapier_ultimate");
    }

    @Test
    @DisplayName("distortTerrain action registers with visualSafe/audience flags and greatsword ultimate trail parses cleanly")
    public void testDistortTerrainActionAndGreatswordUltimateScript() throws Exception {
        HnsBootstrapManager.ensureBootstrapped();

        Assertions.assertTrue(ActionExecutor.isRegistered("distortTerrain"));
        Assertions.assertTrue(ActionExecutor.isVisualSafeAction("distortTerrain"));
        Assertions.assertTrue(ActionExecutor.supportsAudience("distortTerrain"));
        Assertions.assertTrue(CombatEventRegistry.IMPACT.hasParameter(EventPhase.INSTANT, "capsuleRadius"));
        Assertions.assertDoesNotThrow(() -> CombatVisualActions.distortTerrain(
                new CombatContext(null, null, null, null, null, Map.of()),
                ActionParams.EMPTY
        ));

        String gsTrailSrc = Files.readString(
                Path.of("src/main/resources/data/hackersandslashers/scripts/ultimates/greatsword/trail_greatsword_ultimate.hns"),
                StandardCharsets.UTF_8
        );
        Assertions.assertTrue(gsTrailSrc.contains("distortTerrain"));
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(gsTrailSrc, "trail_greatsword_ultimate.hns");
        Assertions.assertNotNull(parsed);
        Assertions.assertNotNull(parsed.eventBlocks().get("onImpact"));
    }
}
