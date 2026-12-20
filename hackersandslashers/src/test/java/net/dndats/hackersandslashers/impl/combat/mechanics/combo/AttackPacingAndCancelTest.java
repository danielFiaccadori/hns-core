package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class AttackPacingAndCancelTest {

    @Test
    @DisplayName("AnimationTimelineCache strips trailing semicolons and whitespace from Bedrock timeline instructions")
    public void testNormalizeTimelineInstruction() throws Exception {
        Assertions.assertEquals("attack_window_start", AnimationTimelineCache.normalizeInstruction("attack_window_start;"));
        Assertions.assertEquals("attack_window_end", AnimationTimelineCache.normalizeInstruction("  attack_window_end;;  "));
        Assertions.assertEquals("hackersandslashers:swing", AnimationTimelineCache.normalizeInstruction("hackersandslashers:swing;"));
        Assertions.assertEquals("", AnimationTimelineCache.normalizeInstruction("  ;  "));
        Assertions.assertEquals("", AnimationTimelineCache.normalizeInstruction(null));

        try (InputStream in = AttackPacingAndCancelTest.class.getResourceAsStream(
                "/assets/hackersandslashers/player_animations/hns_dagger_pose.json")) {
            Assertions.assertNotNull(in, "hns_dagger_pose.json resource must exist on classpath");
            JsonObject root = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject anims = root.getAsJsonObject("animations");
            JsonObject rightSwing = anims.getAsJsonObject("hnsattack_dagger_basic_rightswing");
            JsonObject timeline = rightSwing.getAsJsonObject("timeline");
            Assertions.assertEquals(
                    "attack_window_start",
                    AnimationTimelineCache.normalizeInstruction(timeline.get("0.5").getAsString())
            );
            Assertions.assertEquals(
                    "attack_window_end",
                    AnimationTimelineCache.normalizeInstruction(timeline.get("0.9").getAsString())
            );
        }
    }

    @Test
    @DisplayName("CombatHelper blocks premature movement cancels until attack_window_end and post-window grace elapse")
    public void testMovementCancelRespectsWindowAndGrace() {
        // Walking during startup or active hitbox must never cancel, even if slowdown hits 0
        Assertions.assertFalse(CombatHelper.canCancelAttackByMovement(false, true, 0, false, -1, 100, false));
        // Just closed at tick 100: grace window (4 ticks) protects seamless combo chains
        Assertions.assertFalse(CombatHelper.canCancelAttackByMovement(false, true, 0, true, 100, 100, false));
        Assertions.assertFalse(CombatHelper.canCancelAttackByMovement(false, true, 0, true, 100, 103, false));
        // Pending queued follow-up blocks cancel even after grace ticks
        Assertions.assertFalse(CombatHelper.canCancelAttackByMovement(false, true, 0, true, 100, 105, true));
        // Root motion or remaining slowdown blocks cancel
        Assertions.assertFalse(CombatHelper.canCancelAttackByMovement(true, true, 0, true, 100, 105, false));
        Assertions.assertFalse(CombatHelper.canCancelAttackByMovement(false, true, 1, true, 100, 105, false));
        // Allowed once grace ticks elapsed, slowdown finished, and no follow-up is queued
        Assertions.assertTrue(CombatHelper.canCancelAttackByMovement(false, true, 0, true, 100, 104, false));
    }

    @Test
    @DisplayName("CombatHelper prevents anim-length completion before attack_window_end fires")
    public void testAnimLengthCompletionWaitsForAttackWindowEnd() {
        // Even if animTime >= animLength, do not kill a fast attack before attack_window_end closes
        Assertions.assertFalse(CombatHelper.canFinishAttackByLength(false, 1.9f, 1.9f));
        Assertions.assertFalse(CombatHelper.canFinishAttackByLength(false, 2.3f, 1.9f));
        // Safety cap still recovers if a broken animation never triggers attack_window_end
        Assertions.assertTrue(CombatHelper.canFinishAttackByLength(false, 2.4f, 1.9f));
        // Normal finish as soon as animLength passes after attack_window_end
        Assertions.assertTrue(CombatHelper.canFinishAttackByLength(true, 1.9f, 1.9f));
    }

    @Test
    @DisplayName("CombatHelper attack duration and PlayerAnimator fade-in scale cleanly with fast attack speeds")
    public void testSpeedDurationAndAdaptiveFadeIn() {
        float daggerScaled = CombatHelper.computeScaledAttackSpeed(4.0f, 1.0f);
        Assertions.assertEquals(7, CombatHelper.computeAttackDurationTicks(daggerScaled));

        Assertions.assertEquals(1, CombatHelper.resolveAttackFadeInTicks(3.2f));
        Assertions.assertEquals(1, CombatHelper.resolveAttackFadeInTicks(2.5f));
        Assertions.assertEquals(2, CombatHelper.resolveAttackFadeInTicks(2.0f));
        Assertions.assertEquals(3, CombatHelper.resolveAttackFadeInTicks(1.0f));
    }
}
