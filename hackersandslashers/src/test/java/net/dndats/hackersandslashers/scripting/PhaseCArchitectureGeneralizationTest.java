package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.scripting.sync.HnsCombatDomainSync;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.manager.TemporaryAttributeManager;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.scripting.registry.ScriptDomainDescriptor;
import net.dndats.hnscript.scripting.registry.ScriptDomainRegistry;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Tests covering Phase C architecture generalizations:
 * {@link ScriptDomainRegistry} unified domain/sync descriptors, {@link MoveDefinition} as a full
 * {@link ScriptableObject} with {@link WeaponComboStep#withMoveDefaults(MoveDefinition)} inheritance,
 * and entity-agnostic action/manager registrations.
 */
public class PhaseCArchitectureGeneralizationTest {

    private Map<ResourceLocation, MoveDefinition> savedMoves;

    @BeforeEach
    public void snapshotMoves() {
        savedMoves = new HashMap<>(MoveDefinitionLoader.INSTANCE.moves);
    }

    @AfterEach
    public void restoreMoves() {
        MoveDefinitionLoader.INSTANCE.moves.clear();
        MoveDefinitionLoader.INSTANCE.moves.putAll(savedMoves);
    }

    @Test
    @DisplayName("ScriptDomainRegistry unifies all 13 HnScript domains, loaders, capabilities, and sync order")
    public void testScriptDomainRegistryCoverageAndOrder() {
        List<ScriptDomainDescriptor> descriptors = ScriptDomainRegistry.getAllDescriptors();
        Assertions.assertEquals(13, descriptors.size());
        Assertions.assertEquals("animatable_channel", descriptors.get(0).canonicalRootType());
        Assertions.assertEquals("resource", descriptors.get(1).canonicalRootType());

        for (ScriptDomainDescriptor descriptor : descriptors) {
            Assertions.assertNotNull(descriptor.loader(), "Loader missing for " + descriptor.canonicalRootType());
            Assertions.assertEquals(descriptor.canonicalRootType(),
                    HnsExtensionParser.canonicalizeRootType(descriptor.canonicalRootType()));
            Assertions.assertEquals(descriptor.capability(),
                    ScriptEventCapability.forRootType(descriptor.canonicalRootType()));
        }
    }

    @Test
    @DisplayName("MoveDefinition extends ScriptableObject, compiles events, and inherits defaults into WeaponComboStep")
    public void testMoveDefinitionScriptableInheritanceAndSync() throws Exception {
        String moveHns = """
                move {
                    animation = "testpack:custom_thrust"
                    hitType = "THRUST"
                    isRootMotion = true
                    impactSound = "testpack:thrust_hit"
                    swingSound = "testpack:thrust_swing"
                    weaponVfx = "hackersandslashers:trail_slash"
                    events {
                        onAttackHit {
                            playSound { sound = "minecraft:entity.arrow.hit_player" }
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionParser.parseScript(moveHns, "custom_thrust.hns");
        Assertions.assertTrue(parsed.isType("move"));

        MoveDefinition move = HnsObjectSchema.of(MoveDefinition.class).fromJson(parsed.rootObject());
        ResourceLocation moveId = ResourceLocation.parse("testpack:custom_thrust");
        move.setId(moveId);
        move.populateFromParsedScript(parsed);

        Assertions.assertInstanceOf(ScriptableObject.class, move);
        Assertions.assertTrue(move.hasEventBlocks());
        Assertions.assertNotNull(move.getEventBlock("onAttackHit"));
        Assertions.assertEquals(HitType.THRUST, move.hitType);
        Assertions.assertTrue(move.isRootMotion);

        // Sparse combo step inherits hitType, weaponVfx, isRootMotion, and missing sounds while preserving overrides
        WeaponComboStep sparseStep = new WeaponComboStep();
        sparseStep.moveId = "testpack:custom_thrust";
        sparseStep.damageMultiplier = 1.6f;

        WeaponComboStep resolved = sparseStep.withMoveDefaults(move);
        Assertions.assertEquals(HitType.THRUST, resolved.hitType);
        Assertions.assertEquals(Boolean.TRUE, resolved.isRootMotion);
        Assertions.assertNotNull(resolved.weaponVfx);
        Assertions.assertEquals("hackersandslashers:trail_slash", resolved.weaponVfx.base_vfx.toString());
        Assertions.assertTrue(resolved.sounds.containsKey("swing"));
        Assertions.assertTrue(resolved.sounds.containsKey("impact"));
        Assertions.assertEquals(1.6f, resolved.damageMultiplier, 0.001f);

        // Step override takes priority over MoveDefinition defaults
        WeaponComboStep overrideStep = new WeaponComboStep();
        overrideStep.moveId = "testpack:custom_thrust";
        overrideStep.hitType = HitType.SLAM;
        overrideStep.isRootMotion = false;
        WeaponComboStep resolvedOverride = overrideStep.withMoveDefaults(move);
        Assertions.assertEquals(HitType.SLAM, resolvedOverride.hitType);
        Assertions.assertEquals(Boolean.FALSE, resolvedOverride.isRootMotion);

        // Sync round-trip preserves MoveDefinition events
        ScriptSyncHelper.SyncBundle bundle = new ScriptSyncHelper.SyncBundle();
        bundle.categories.put(HnsCombatDomainSync.CATEGORY_MOVES,
                new ScriptSyncHelper.CategorySyncData(Map.of("testpack:custom_thrust", moveHns)));
        ScriptSyncHelper.SyncBundle decoded = ScriptSyncHelper.decompressBundle(ScriptSyncHelper.compressBundle(bundle));
        MoveDefinitionLoader.INSTANCE.moves.clear();
        HnsCombatDomainSync.applyMoves(decoded.categories.get(HnsCombatDomainSync.CATEGORY_MOVES));

        MoveDefinition synced = MoveDefinitionLoader.getRegisteredMove("testpack:custom_thrust");
        Assertions.assertNotNull(synced);
        Assertions.assertTrue(synced.hasEventBlocks());
    }

    @Test
    @DisplayName("Entity-agnostic actions and TemporaryAttributeManager handle null/non-player safety cleanly")
    public void testEntityAgnosticActionsAndSafeNullSubjectHandling() {
        Assertions.assertTrue(ActionExecutor.isRegistered("attachPlayerVfx"));
        Assertions.assertTrue(ActionExecutor.isVisualSafeAction("attachPlayerVfx"));
        Assertions.assertTrue(ActionExecutor.supportsAudience("attachPlayerVfx"));
        Assertions.assertFalse(ActionExecutor.isRegistered("attachEntityVfx"));
        Assertions.assertFalse(TemporaryAttributeManager.hasActiveModifiers(null));

        // Executing applyImpulse / applyAttributeModifier / heal without a player must safely no-op without throwing
        CombatContext emptyCtx = new CombatContext(null, null, null, null);
        Assertions.assertDoesNotThrow(() -> {
            ActionExecutor.executeAction(emptyCtx, "applyImpulse", ActionParams.of(Map.of("xyz", List.of(0.0, 0.2, 0.5))));
            ActionExecutor.executeAction(emptyCtx, "applyAttributeModifier", ActionParams.of(Map.of("attribute", "generic.attack_damage", "amount", 2.0)));
            ActionExecutor.executeAction(emptyCtx, "heal", ActionParams.of(Map.of("amount", 4.0)));
            ActionExecutor.executeAction(emptyCtx, "attachPlayerVfx", ActionParams.of(Map.of("model", "test:none")));
        });

        Assertions.assertEquals(Set.of(
                "animatable_channel", "resource", "combat_item", "mob_modifiers",
                "move", "fightstyle", "weapon_vfx", "sound_effect", "player_vfx", "world_vfx",
                "augment", "ability", "event_emitter"
        ), ScriptDomainRegistry.getAllDescriptors().stream()
                .map(ScriptDomainDescriptor::canonicalRootType)
                .collect(Collectors.toSet()));
    }
}

