package net.dndats.hackersandslashers.compat.emf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PoseBlendTest {
    @Test
    void walkKeepsTheArmsThroughTheFirstFrameAndGivesTheLegsToEmf() {
        var blend = new PoseBlend();
        blend.advance(4, false);
        assertEquals(1, blend.weight(PoseBlend.RIGHT_ARM, true));
        assertEquals(1, blend.weight(PoseBlend.RIGHT_LEG, true));
        blend.advance(4.25F, false);
        float arm = blend.weight(PoseBlend.RIGHT_ARM, false);
        assertTrue(arm > 0.95F && arm < 1);
        blend.advance(4.25F, false);
        assertEquals(arm, blend.weight(PoseBlend.RIGHT_ARM, false));
        blend.advance(10, false);
        assertEquals(0, blend.weight(PoseBlend.RIGHT_LEG, false));
        assertEquals(1, blend.weight(PoseBlend.RIGHT_ARM, true));
    }

    @Test
    void reversingASprintFadeDoesNotRestartIt() {
        var blend = new PoseBlend();
        blend.advance(1, false);
        blend.weight(PoseBlend.TORSO, false);
        blend.advance(3, false);
        float start = blend.weight(PoseBlend.TORSO, true);
        blend.advance(4, false);
        float end = blend.weight(PoseBlend.TORSO, false);
        assertTrue(start > end && end > 0);
        blend.advance(6, true);
        assertEquals(1, blend.weight(PoseBlend.TORSO, true));
    }
}
