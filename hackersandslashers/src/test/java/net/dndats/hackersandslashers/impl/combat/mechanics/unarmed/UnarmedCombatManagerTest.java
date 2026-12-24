package net.dndats.hackersandslashers.impl.combat.mechanics.unarmed;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public class UnarmedCombatManagerTest {

    private final UUID testPlayerId = UUID.randomUUID();

    @AfterEach
    void cleanup() {
        UnarmedCombatManager.clearPlayer(this.testPlayerId);
    }

    @Test
    @DisplayName("hnsattack_punch animation defines attack_window_start and attack_window_end markers")
    public void testPunchAnimationTimelineMarkersPresent() throws Exception {
        try (InputStream in = UnarmedCombatManagerTest.class.getResourceAsStream(
                "/assets/hackersandslashers/player_animations/hns_fist_pose.json")) {
            Assertions.assertNotNull(in, "hns_fist_pose.json resource must exist on classpath");
            JsonObject root = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject anims = root.getAsJsonObject("animations");
            JsonObject punch = anims.getAsJsonObject("hnsattack_punch");
            Assertions.assertNotNull(punch, "hnsattack_punch animation must exist");
            JsonObject timeline = punch.getAsJsonObject("timeline");
            Assertions.assertNotNull(timeline, "hnsattack_punch timeline must exist");
            Assertions.assertEquals(
                    "attack_window_start",
                    AnimationTimelineCache.normalizeInstruction(timeline.get("0.3").getAsString())
            );
            Assertions.assertEquals(
                    "attack_window_end",
                    AnimationTimelineCache.normalizeInstruction(timeline.get("0.5").getAsString())
            );
        }
    }

    @Test
    @DisplayName("UnarmedCombatManager blocks bare-hand punches only when hurtTime exceeds impact windup")
    public void testDamageReadinessAtImpactWindup() {
        int windupTicks = UnarmedCombatManager.computeWindupTicks(0.3f);
        Assertions.assertEquals(6, windupTicks);

        Assertions.assertTrue(UnarmedCombatManager.isHurtTimeClearAtImpact(0, windupTicks));
        Assertions.assertTrue(UnarmedCombatManager.isHurtTimeClearAtImpact(6, windupTicks));
        Assertions.assertFalse(UnarmedCombatManager.isHurtTimeClearAtImpact(7, windupTicks));
        Assertions.assertFalse(UnarmedCombatManager.isHurtTimeClearAtImpact(1, 0));
        Assertions.assertTrue(UnarmedCombatManager.isHurtTimeClearAtImpact(0, 0));
    }

    @Test
    @DisplayName("UnarmedCombatManager tracks active punch window cleanly and enforces eligibility guards")
    public void testPunchWindowTrackingLifecycle() {
        Assertions.assertFalse(UnarmedCombatManager.isBareHandPunchActive(this.testPlayerId));
        Assertions.assertFalse(UnarmedCombatManager.handleClientStartAttack(null, null));
        Assertions.assertFalse(UnarmedCombatManager.canEntityReceiveDamageAtWindow(null, null, 6));

        UnarmedCombatManager.PunchWindowTimings timings = new UnarmedCombatManager.PunchWindowTimings(0.3f, 0.5f, 0.5f);
        Assertions.assertEquals(0.45f, timings.fadeOutTriggerSeconds(), 1e-4f);

        UnarmedCombatManager.startPunchWindowTracking(this.testPlayerId, 0.3f, 0.5f);
        Assertions.assertTrue(UnarmedCombatManager.isBareHandPunchActive(this.testPlayerId));

        UnarmedCombatManager.clearPlayer(this.testPlayerId);
        Assertions.assertFalse(UnarmedCombatManager.isBareHandPunchActive(this.testPlayerId));
    }
}
