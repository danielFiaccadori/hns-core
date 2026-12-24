package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.FadeType;
import it.unimi.dsi.fastutil.floats.Float2FloatFunction;
import org.jetbrains.annotations.NotNull;

public class ShortestPathFadeModifier extends AbstractFadeModifier {

    private static final double TWO_PI = Math.PI * 2.0;

    private final Float2FloatFunction easingTransformer;

    protected ShortestPathFadeModifier(int length, EasingType easingType) {
        super(length);
        EasingType resolved = easingType != null ? easingType : EasingType.LINEAR;
        this.easingTransformer = resolved.buildTransformer(null);
    }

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

    public static float alignAngleToShortestPath(float fromRad, float toRad) {
        double shortestDelta = Math.IEEEremainder(toRad - fromRad, TWO_PI);
        return (float) (toRad - shortestDelta);
    }
}
