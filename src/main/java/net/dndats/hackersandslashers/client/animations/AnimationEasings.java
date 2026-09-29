package net.dndats.hackersandslashers.client.animations;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.Locale;

/**
 * Provides all standard Blockbench/GeckoLib easing curves adapted to Minecraft's native Animation Engine.
 * 
 * <p>This maps easing names directly to math functions
 * that warp the delta (time) before applying linear interpolation.</p>
 */
public enum AnimationEasings {

    LINEAR("linear", EasingMath::linear),
    STEP("step", EasingMath::step),
    
    EASE_IN_SINE("easeinsine", EasingMath.easeIn(EasingMath::sine)),
    EASE_OUT_SINE("easeoutsine", EasingMath.easeOut(EasingMath::sine)),
    EASE_IN_OUT_SINE("easeinoutsine", EasingMath.easeInOut(EasingMath::sine)),
    
    EASE_IN_QUAD("easeinquad", EasingMath.easeIn(EasingMath::quadratic)),
    EASE_OUT_QUAD("easeoutquad", EasingMath.easeOut(EasingMath::quadratic)),
    EASE_IN_OUT_QUAD("easeinoutquad", EasingMath.easeInOut(EasingMath::quadratic)),
    
    EASE_IN_CUBIC("easeincubic", EasingMath.easeIn(EasingMath::cubic)),
    EASE_OUT_CUBIC("easeoutcubic", EasingMath.easeOut(EasingMath::cubic)),
    EASE_IN_OUT_CUBIC("easeinoutcubic", EasingMath.easeInOut(EasingMath::cubic)),
    
    EASE_IN_QUART("easeinquart", EasingMath.easeIn(EasingMath.pow(4.0f))),
    EASE_OUT_QUART("easeoutquart", EasingMath.easeOut(EasingMath.pow(4.0f))),
    EASE_IN_OUT_QUART("easeinoutquart", EasingMath.easeInOut(EasingMath.pow(4.0f))),
    
    EASE_IN_QUINT("easeinquint", EasingMath.easeIn(EasingMath.pow(5.0f))),
    EASE_OUT_QUINT("easeoutquint", EasingMath.easeOut(EasingMath.pow(5.0f))),
    EASE_IN_OUT_QUINT("easeinoutquint", EasingMath.easeInOut(EasingMath.pow(5.0f))),
    
    EASE_IN_EXPO("easeinexpo", EasingMath.easeIn(EasingMath::exp)),
    EASE_OUT_EXPO("easeoutexpo", EasingMath.easeOut(EasingMath::exp)),
    EASE_IN_OUT_EXPO("easeinoutexpo", EasingMath.easeInOut(EasingMath::exp)),
    
    EASE_IN_CIRC("easeincirc", EasingMath.easeIn(EasingMath::circle)),
    EASE_OUT_CIRC("easeoutcirc", EasingMath.easeOut(EasingMath::circle)),
    EASE_IN_OUT_CIRC("easeinoutcirc", EasingMath.easeInOut(EasingMath::circle)),
    
    EASE_IN_BACK("easeinback", EasingMath.easeIn(EasingMath.back(null))),
    EASE_OUT_BACK("easeoutback", EasingMath.easeOut(EasingMath.back(null))),
    EASE_IN_OUT_BACK("easeinoutback", EasingMath.easeInOut(EasingMath.back(null))),
    
    EASE_IN_ELASTIC("easeinelastic", EasingMath.easeIn(EasingMath.elastic(null))),
    EASE_OUT_ELASTIC("easeoutelastic", EasingMath.easeOut(EasingMath.elastic(null))),
    EASE_IN_OUT_ELASTIC("easeinoutelastic", EasingMath.easeInOut(EasingMath.elastic(null))),
    
    EASE_IN_BOUNCE("easeinbounce", EasingMath.easeIn(EasingMath.bounce(null))),
    EASE_OUT_BOUNCE("easeoutbounce", EasingMath.easeOut(EasingMath.bounce(null))),
    EASE_IN_OUT_BOUNCE("easeinoutbounce", EasingMath.easeInOut(EasingMath.bounce(null))),
    
    CATMULLROM("catmullrom", null); // Catmull-Rom requires 4 points, usually handled natively by Minecraft if needed

    private final String name;
    private final AnimationChannel.Interpolation interpolation;

    AnimationEasings(String name, EasingFunction mathFunc) {
        this.name = name;
        if (mathFunc != null) {
            this.interpolation = (Vector3f dest, float delta, Keyframe[] keyframes, int index, int nextIndex, float scale) -> {
                Vector3f start = keyframes[index].target();
                Vector3f end = keyframes[nextIndex].target();
                float easedDelta = mathFunc.apply(delta);
                return dest.set(start).lerp(end, easedDelta).mul(scale);
            };
        } else {
            // Fallback for special cases like Catmull-Rom
            this.interpolation = AnimationChannel.Interpolations.LINEAR;
        }
    }

    public AnimationChannel.Interpolation getInterpolation() {
        return interpolation;
    }

    public static AnimationChannel.Interpolation fromString(String name) {
        if (name == null || name.isEmpty()) return LINEAR.getInterpolation();
        String lower = name.toLowerCase(Locale.ROOT);
        for (AnimationEasings easing : values()) {
            if (easing.name.equals(lower)) {
                return easing.getInterpolation();
            }
        }
        return LINEAR.getInterpolation();
    }

    /**
     * Internal functional interface for delta mapping.
     */
    @FunctionalInterface
    public interface EasingFunction {
        float apply(float t);
    }

    /**
     * Core math functions adapted from PAL/GeckoLib to distort time from 0.0 to 1.0.
     */
    public static class EasingMath {

        public static EasingFunction easeIn(EasingFunction function) {
            return function;
        }

        public static EasingFunction easeOut(EasingFunction function) {
            return (time) -> 1.0f - function.apply(1.0f - time);
        }

        public static EasingFunction easeInOut(EasingFunction function) {
            return (time) -> time < 0.5f 
                ? function.apply(time * 2.0f) / 2.0f 
                : 1.0f - function.apply((1.0f - time) * 2.0f) / 2.0f;
        }

        public static float linear(float n) {
            return n;
        }

        public static float quadratic(float n) {
            return n * n;
        }

        public static float cubic(float n) {
            return n * n * n;
        }

        public static float sine(float n) {
            return 1.0f - Mth.cos(n * (float) Math.PI / 2.0f);
        }

        public static float circle(float n) {
            return 1.0f - (float) Math.sqrt(1.0f - n * n);
        }

        public static float exp(float n) {
            return (float) Math.pow(2.0f, 10.0f * (n - 1.0f));
        }

        public static EasingFunction elastic(Float n) {
            float n2 = n == null ? 1.0f : n;
            return (t) -> 1.0f - (float) Math.pow(Mth.cos(t * (float) Math.PI / 2.0f), 3.0) * Mth.cos(t * n2 * (float) Math.PI);
        }

        public static EasingFunction bounce(Float n) {
            float n2 = n == null ? 0.5f : n;
            EasingFunction one = (x) -> 7.5625f * x * x;
            EasingFunction two = (x) -> 30.25f * n2 * (float) Math.pow(x - 0.54545456f, 2.0) + 1.0f - n2;
            EasingFunction three = (x) -> 121.0f * n2 * n2 * (float) Math.pow(x - 0.8181818f, 2.0) + 1.0f - n2 * n2;
            EasingFunction four = (x) -> 484.0f * n2 * n2 * n2 * (float) Math.pow(x - 0.95454544f, 2.0) + 1.0f - n2 * n2 * n2;
            return (t) -> Math.min(Math.min(one.apply(t), two.apply(t)), Math.min(three.apply(t), four.apply(t)));
        }

        public static EasingFunction back(Float n) {
            float n2 = n == null ? 1.70158f : n * 1.70158f;
            return (t) -> t * t * ((n2 + 1.0f) * t - n2);
        }

        public static EasingFunction pow(float n) {
            return (t) -> (float) Math.pow(t, n);
        }

        public static float step(float n) {
            return n < 0.5f ? 0.0f : 1.0f; // Minimal implementation of step, since Vanilla doesn't support generic step easily :P
        }
    }
}
