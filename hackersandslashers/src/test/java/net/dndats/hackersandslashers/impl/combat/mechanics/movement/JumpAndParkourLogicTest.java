package net.dndats.hackersandslashers.impl.combat.mechanics.movement;

import net.dndats.hackersandslashers.common.data.JumpStateData;
import net.dndats.hackersandslashers.impl.combat.mechanics.movement.jump.JumpOrigin;
import net.dndats.hackersandslashers.impl.combat.mechanics.movement.jump.JumpStateManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.movement.parkour.CombatParkourManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.stream.Stream;

/**
 * Unit tests covering {@link JumpStateManager} state transitions, {@link JumpOrigin} permissions,
 * {@link JumpStateData} NBT serialization, and {@link CombatParkourManager} feature flags.
 */
public class JumpAndParkourLogicTest {

    private static HolderLookup.Provider createDummyLookup() {
        return new HolderLookup.Provider() {
            @Override
            public Stream<ResourceKey<? extends Registry<?>>> listRegistries() {
                return Stream.empty();
            }

            @Override
            public <T> Optional<HolderLookup.RegistryLookup<T>> lookup(ResourceKey<? extends Registry<? extends T>> registryKey) {
                return Optional.empty();
            }
        };
    }

    @Test
    @DisplayName("JumpOrigin permissions separate ground jumps, consumed jump attacks, un-jumped drops, and interruptions")
    public void testJumpOriginPermissionsAndOrdinals() {
        Assertions.assertTrue(JumpOrigin.GROUND_JUMP.allowsJumpActions());
        Assertions.assertTrue(JumpOrigin.GROUND_JUMP.allowsFallNegation());

        Assertions.assertFalse(JumpOrigin.GROUND_JUMP_CONSUMED.allowsJumpActions());
        Assertions.assertTrue(JumpOrigin.GROUND_JUMP_CONSUMED.allowsFallNegation());

        Assertions.assertFalse(JumpOrigin.NONE.allowsJumpActions());
        Assertions.assertFalse(JumpOrigin.NONE.allowsFallNegation());

        Assertions.assertFalse(JumpOrigin.INTERRUPTED.allowsJumpActions());
        Assertions.assertFalse(JumpOrigin.INTERRUPTED.allowsFallNegation());

        Assertions.assertEquals(JumpOrigin.GROUND_JUMP, JumpOrigin.fromOrdinal(JumpOrigin.GROUND_JUMP.ordinal()));
        Assertions.assertEquals(JumpOrigin.INTERRUPTED, JumpOrigin.fromOrdinal(JumpOrigin.INTERRUPTED.ordinal()));
        Assertions.assertEquals(JumpOrigin.NONE, JumpOrigin.fromOrdinal(-1));
        Assertions.assertEquals(JumpOrigin.NONE, JumpOrigin.fromOrdinal(999));
    }

    @Test
    @DisplayName("JumpStateManager distinguishes voluntary ground jumps from cliff pushes and mid-air knockback")
    public void testJumpStateTransitions() {
        // Voluntary jump from ground enables jump actions and roll fall negation while airborne
        JumpOrigin origin = JumpStateManager.evaluateJumpInitiation(JumpOrigin.NONE, true, false);
        Assertions.assertEquals(JumpOrigin.GROUND_JUMP, origin);
        Assertions.assertTrue(JumpStateManager.evaluateHasJumpedFromGround(origin, false, false));
        Assertions.assertTrue(JumpStateManager.evaluateCanNegateFallDamage(origin, false));
        Assertions.assertFalse(JumpStateManager.evaluateHasJumpedFromGround(origin, true, false));

        // Consuming single-use jump attack disables extra jump actions while keeping fall negation intact
        JumpOrigin consumed = JumpStateManager.evaluateConsumption(origin);
        Assertions.assertEquals(JumpOrigin.GROUND_JUMP_CONSUMED, consumed);
        Assertions.assertFalse(JumpStateManager.evaluateHasJumpedFromGround(consumed, false, false));
        Assertions.assertTrue(JumpStateManager.evaluateCanNegateFallDamage(consumed, false));

        // External knockback or un-dodged hit immediately interrupts jump and revokes fall negation
        JumpOrigin interrupted = JumpStateManager.evaluateInterruption(origin, false);
        Assertions.assertEquals(JumpOrigin.INTERRUPTED, interrupted);
        Assertions.assertFalse(JumpStateManager.evaluateHasJumpedFromGround(interrupted, false, false));
        Assertions.assertFalse(JumpStateManager.evaluateCanNegateFallDamage(interrupted, false));

        // Knockback while walking/dropped off a ledge also remains ineligible
        Assertions.assertFalse(JumpStateManager.evaluateHasJumpedFromGround(JumpOrigin.NONE, false, false));
        Assertions.assertFalse(JumpStateManager.evaluateCanNegateFallDamage(JumpOrigin.NONE, false));

        // Entering flight/water/climbable/passenger mid-air interrupts jump
        Assertions.assertEquals(
                JumpOrigin.INTERRUPTED,
                JumpStateManager.evaluateTickTransition(JumpOrigin.GROUND_JUMP, false, -0.2, true)
        );
        Assertions.assertEquals(
                JumpOrigin.GROUND_JUMP,
                JumpStateManager.evaluateJumpInitiation(JumpOrigin.NONE, false, false) == JumpOrigin.NONE
                        ? JumpOrigin.GROUND_JUMP : JumpOrigin.NONE
        );
        Assertions.assertEquals(
                JumpOrigin.INTERRUPTED,
                JumpStateManager.evaluateJumpInitiation(JumpOrigin.INTERRUPTED, false, false)
        );

        // Post-tick landing reset clears state back to NONE only when grounded with non-positive Y velocity
        Assertions.assertEquals(
                JumpOrigin.GROUND_JUMP,
                JumpStateManager.evaluateTickTransition(JumpOrigin.GROUND_JUMP, true, 0.42, false)
        );
        Assertions.assertEquals(
                JumpOrigin.NONE,
                JumpStateManager.evaluateTickTransition(JumpOrigin.GROUND_JUMP, true, 0.0, false)
        );
        Assertions.assertEquals(
                JumpOrigin.NONE,
                JumpStateManager.evaluateTickTransition(JumpOrigin.INTERRUPTED, true, -0.078, false)
        );
    }

    @Test
    @DisplayName("JumpStateData serializes and deserializes JumpOrigin across NBT round-trips")
    public void testJumpStateDataNbtRoundTrip() {
        HolderLookup.Provider lookup = createDummyLookup();
        JumpStateData data = new JumpStateData();
        data.setOrigin(JumpOrigin.GROUND_JUMP);

        CompoundTag tag = data.serializeNBT(lookup);
        JumpStateData restored = new JumpStateData();
        restored.deserializeNBT(lookup, tag);
        Assertions.assertEquals(JumpOrigin.GROUND_JUMP, restored.getOrigin());

        data.setOrigin(JumpOrigin.INTERRUPTED);
        CompoundTag interruptedTag = data.serializeNBT(lookup);
        restored.deserializeNBT(lookup, interruptedTag);
        Assertions.assertEquals(JumpOrigin.INTERRUPTED, restored.getOrigin());
    }

    @Test
    @DisplayName("CombatParkourManager disables Grapple and Lean by default and keeps Roll energy cost active")
    public void testParkourFeatureFlagsAndRollDefaults() {
        Assertions.assertFalse(CombatParkourManager.ENABLE_GRAPPLE, "Grapple flag should default to false");
        Assertions.assertFalse(CombatParkourManager.ENABLE_LEAN, "Lean flag should default to false");
        Assertions.assertFalse(CombatParkourManager.canRoll(null));
        Assertions.assertEquals(2.0f, EnergyCosts.ROLL, 0.001f);
    }
}
