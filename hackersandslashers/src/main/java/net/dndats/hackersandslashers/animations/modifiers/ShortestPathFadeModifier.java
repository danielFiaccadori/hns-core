package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.FadeType;
import it.unimi.dsi.fastutil.floats.Float2FloatFunction;
import org.jetbrains.annotations.NotNull;

/**
 * Custom {@link AbstractFadeModifier} that interpolates the {@code body} bone along the shortest angular
 * path across 2*PI wrap boundaries. Prevents multi-turn spins or flips (e.g. 397.5 deg -> 0 deg) from
 * rewinding backwards during animation transitions or early cancellations.
 */
public class ShortestPathFadeModifier extends AbstractFadeModifier {

    private static final double TWO_PI = Math.PI * 2.0;

    private final Float2FloatFunction easingTransformer;

    protected ShortestPathFadeModifier(int length, EasingType easingType) {
        super(length);
        EasingType resolved = easingType != null ? easingType : EasingType.LINEAR;
        this.easingTransformer = resolved.buildTransformer(null);
    }

    /**
     * Creates a fade-in transition modifier using shortest-path angular wrapping for the {@code body} bone.
     *
     * @param length     Transition length in ticks.
     * @param easingType Easing curve applied to transition progress.
     * @return Configured {@link ShortestPathFadeModifier} instance.
     */
    public static ShortestPathFadeModifier fadeIn(int length, EasingType easingType) {
        return new ShortestPathFadeModifier(length, easingType);
    }

    @Override
    protected float getAlpha(String boneName, float progress) {
        return this.easingTransformer.get(progress);
    }

    @Override
    protected FadeType getFadeType() {
        return FadeType.FADE_IN;
    }

    @Override
    public @NotNull PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        float progress = calculateProgress(this.tickDelta, bone.getName());
        if (progress > 1.0f) {
            return this.anim != null ? this.anim.get3DTransform(bone) : bone;
        }

        PlayerAnimBone toBone = new PlayerAnimBone(bone.getName());
        toBone.copyOtherBone(bone);
        if (this.anim != null) {
            this.anim.get3DTransform(toBone);
        }

        float alpha = getAlpha(bone.getName(), progress);
        if (this.transitionAnimation != null && this.transitionAnimation.isActive()) {
            this.transitionAnimation.get3DTransform(bone);
        }

        if ("body".equals(bone.getName())) {
            bone.setRotX(alignAngleToShortestPath(bone.getRotX(), toBone.getRotX()));
            bone.setRotY(alignAngleToShortestPath(bone.getRotY(), toBone.getRotY()));
            bone.setRotZ(alignAngleToShortestPath(bone.getRotZ(), toBone.getRotZ()));
        }

        return bone.scale(1.0f - alpha).add(toBone.scale(alpha));
    }

    /**
     * Shifts {@code fromRad} by an integer multiple of {@code 2*PI} so it lies within {@code [-PI, PI]}
     * of {@code toRad}, preserving visual orientation while ensuring shortest-arc interpolation.
     *
     * @param fromRad Source Euler angle in radians.
     * @param toRad   Destination Euler angle in radians.
     * @return Wrapped equivalent of {@code fromRad} closest to {@code toRad}.
     */
    public static float alignAngleToShortestPath(float fromRad, float toRad) {
        double shortestDelta = Math.IEEEremainder(toRad - fromRad, TWO_PI);
        return (float) (toRad - shortestDelta);
    }
}
