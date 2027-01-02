package net.dndats.hackersandslashers.compat.emf;

/** Per-player PAL influence. A second model pass in the same frame must not advance the fade. */
final class PoseBlend {
    static final int RIGHT_ARM = 0, LEFT_ARM = 1, TORSO = 2, HEAD = 3, RIGHT_LEG = 4, LEFT_LEG = 5;
    private final float[] weights = new float[6];
    private float lastTick = Float.NEGATIVE_INFINITY;
    private float step;

    void advance(float tick, boolean action) {
        float elapsed = tick - lastTick;
        lastTick = tick;
        // Match the stance fade on walk and sprint changes. A strike needs its
        // arms sooner, before the first hit can land.
        step = elapsed < 0 ? 1 : elapsed / (action ? 2 : 5);
    }

    float weight(int part, boolean owned) {
        float next = Math.clamp(weights[part] + (owned ? step : -step), 0F, 1F);
        weights[part] = next;
        return next * next * (3 - 2 * next);
    }
}
