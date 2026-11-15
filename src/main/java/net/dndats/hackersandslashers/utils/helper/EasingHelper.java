package net.dndats.hackersandslashers.utils.helper;

import net.minecraft.util.Mth;

import java.util.Locale;

/**
 * Stateless utility providing standard Blockbench/GeckoLib/PAL easing curve evaluation
 * across animation timelines, root motion, and VFX animatable channels.
 */
public final class EasingHelper {

    private EasingHelper() {
    }

    /**
     * Evaluates a named easing curve for a normalized progress factor in [0, 1].
     *
     * @param easingName Easing curve identifier (e.g. {@code "EASE_OUT_QUAD"}, {@code "linear"}).
     * @param t Normalized progress value in [0.0, 1.0].
     * @return Eased scalar factor.
     */
    public static float evaluate(String easingName, float t) {
        float clamped = Mth.clamp(t, 0.0f, 1.0f);
        if (easingName == null || easingName.isEmpty()) {
            return clamped;
        }
        String clean = easingName.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        return switch (clean) {
            case "linear" -> clamped;
            case "step", "hold" -> clamped < 1.0f ? 0.0f : 1.0f;
            case "easeinsine", "insine" -> (float) (1.0 - Math.cos((clamped * Math.PI) / 2.0));
            case "easeoutsine", "outsine" -> (float) Math.sin((clamped * Math.PI) / 2.0);
            case "easeinoutsine", "inoutsine" -> (float) (-(Math.cos(Math.PI * clamped) - 1.0) / 2.0);
            case "easeinquad", "inquad" -> clamped * clamped;
            case "easeoutquad", "outquad" -> 1.0f - (1.0f - clamped) * (1.0f - clamped);
            case "easeinoutquad", "inoutquad" -> clamped < 0.5f
                    ? 2.0f * clamped * clamped
                    : 1.0f - (float) Math.pow(-2.0f * clamped + 2.0f, 2) / 2.0f;
            case "easeincubic", "incubic" -> clamped * clamped * clamped;
            case "easeoutcubic", "outcubic" -> 1.0f - (float) Math.pow(1.0f - clamped, 3);
            case "easeinoutcubic", "inoutcubic" -> clamped < 0.5f
                    ? 4.0f * clamped * clamped * clamped
                    : 1.0f - (float) Math.pow(-2.0f * clamped + 2.0f, 3) / 2.0f;
            case "easeinquart", "inquart" -> clamped * clamped * clamped * clamped;
            case "easeoutquart", "outquart" -> 1.0f - (float) Math.pow(1.0f - clamped, 4);
            case "easeinoutquart", "inoutquart" -> clamped < 0.5f
                    ? 8.0f * clamped * clamped * clamped * clamped
                    : 1.0f - (float) Math.pow(-2.0f * clamped + 2.0f, 4) / 2.0f;
            case "easeinquint", "inquint" -> clamped * clamped * clamped * clamped * clamped;
            case "easeoutquint", "outquint" -> 1.0f - (float) Math.pow(1.0f - clamped, 5);
            case "easeinoutquint", "inoutquint" -> clamped < 0.5f
                    ? 16.0f * clamped * clamped * clamped * clamped * clamped
                    : 1.0f - (float) Math.pow(-2.0f * clamped + 2.0f, 5) / 2.0f;
            case "easeinexpo", "inexpo" -> clamped == 0.0f ? 0.0f : (float) Math.pow(2.0, 10.0 * clamped - 10.0);
            case "easeoutexpo", "outexpo" -> clamped == 1.0f ? 1.0f : 1.0f - (float) Math.pow(2.0, -10.0 * clamped);
            case "easeinoutexpo", "inoutexpo" -> {
                if (clamped == 0.0f) yield 0.0f;
                if (clamped == 1.0f) yield 1.0f;
                yield clamped < 0.5f
                        ? (float) Math.pow(2.0, 20.0 * clamped - 10.0) / 2.0f
                        : (2.0f - (float) Math.pow(2.0, -20.0 * clamped + 10.0)) / 2.0f;
            }
            case "easeincirc", "incirc" -> 1.0f - (float) Math.sqrt(Math.max(0.0f, 1.0f - clamped * clamped));
            case "easeoutcirc", "outcirc" -> (float) Math.sqrt(Math.max(0.0f, 1.0f - (float) Math.pow(clamped - 1.0f, 2)));
            case "easeinoutcirc", "inoutcirc" -> clamped < 0.5f
                    ? (1.0f - (float) Math.sqrt(Math.max(0.0f, 1.0f - (float) Math.pow(2.0f * clamped, 2)))) / 2.0f
                    : ((float) Math.sqrt(Math.max(0.0f, 1.0f - (float) Math.pow(-2.0f * clamped + 2.0f, 2))) + 1.0f) / 2.0f;
            case "easeinback", "inback" -> {
                float c1 = 1.70158f;
                float c3 = c1 + 1.0f;
                yield c3 * clamped * clamped * clamped - c1 * clamped * clamped;
            }
            case "easeoutback", "outback" -> {
                float c1 = 1.70158f;
                float c3 = c1 + 1.0f;
                yield 1.0f + c3 * (float) Math.pow(clamped - 1.0f, 3) + c1 * (float) Math.pow(clamped - 1.0f, 2);
            }
            case "easeinoutback", "inoutback" -> {
                float c1 = 1.70158f;
                float c2 = c1 * 1.525f;
                yield clamped < 0.5f
                        ? ((float) Math.pow(2.0f * clamped, 2) * ((c2 + 1.0f) * 2.0f * clamped - c2)) / 2.0f
                        : ((float) Math.pow(2.0f * clamped - 2.0f, 2) * ((c2 + 1.0f) * (clamped * 2.0f - 2.0f) + c2) + 2.0f) / 2.0f;
            }
            case "easeinelastic", "inelastic" -> {
                if (clamped == 0.0f) yield 0.0f;
                if (clamped == 1.0f) yield 1.0f;
                float c4 = (float) ((2.0 * Math.PI) / 3.0);
                yield -(float) Math.pow(2.0, 10.0 * clamped - 10.0) * (float) Math.sin((clamped * 10.0 - 10.75) * c4);
            }
            case "easeoutelastic", "outelastic" -> {
                if (clamped == 0.0f) yield 0.0f;
                if (clamped == 1.0f) yield 1.0f;
                float c4 = (float) ((2.0 * Math.PI) / 3.0);
                yield (float) Math.pow(2.0, -10.0 * clamped) * (float) Math.sin((clamped * 10.0 - 0.75) * c4) + 1.0f;
            }
            case "easeinoutelastic", "inoutelastic" -> {
                if (clamped == 0.0f) yield 0.0f;
                if (clamped == 1.0f) yield 1.0f;
                float c5 = (float) ((2.0 * Math.PI) / 4.5);
                yield clamped < 0.5f
                        ? -((float) Math.pow(2.0, 20.0 * clamped - 10.0) * (float) Math.sin((20.0 * clamped - 11.125) * c5)) / 2.0f
                        : ((float) Math.pow(2.0, -20.0 * clamped + 10.0) * (float) Math.sin((20.0 * clamped - 11.125) * c5)) / 2.0f + 1.0f;
            }
            case "easeinbounce", "inbounce" -> 1.0f - evaluateBounceOut(1.0f - clamped);
            case "easeoutbounce", "outbounce" -> evaluateBounceOut(clamped);
            case "easeinoutbounce", "inoutbounce" -> clamped < 0.5f
                    ? (1.0f - evaluateBounceOut(1.0f - 2.0f * clamped)) / 2.0f
                    : (1.0f + evaluateBounceOut(2.0f * clamped - 1.0f)) / 2.0f;
            default -> clamped;
        };
    }

    private static float evaluateBounceOut(float x) {
        float n1 = 7.5625f;
        float d1 = 2.75f;
        if (x < 1.0f / d1) {
            return n1 * x * x;
        } else if (x < 2.0f / d1) {
            float shifted = x - 1.5f / d1;
            return n1 * shifted * shifted + 0.75f;
        } else if (x < 2.5f / d1) {
            float shifted = x - 2.25f / d1;
            return n1 * shifted * shifted + 0.9375f;
        } else {
            float shifted = x - 2.625f / d1;
            return n1 * shifted * shifted + 0.984375f;
        }
    }
}

