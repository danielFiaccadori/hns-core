package net.dndats.hackersandslashers.client.animations;

import com.google.gson.Gson;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;
import org.joml.Vector3f;

import java.io.Reader;
import java.util.*;

public class VanillaAnimationParser {

    private static final Gson GSON = new Gson();

    public static Map<String, AnimationDefinition> parse(Reader reader) {
        GeckoAnimationFile file = GSON.fromJson(reader, GeckoAnimationFile.class);
        Map<String, AnimationDefinition> result = new HashMap<>();

        if (file.animations == null) return result;

        for (Map.Entry<String, GeckoAnimation> animEntry : file.animations.entrySet()) {
            String animName = animEntry.getKey();
            GeckoAnimation geckoAnim = animEntry.getValue();

            AnimationDefinition.Builder builder = AnimationDefinition.Builder.withLength(geckoAnim.animation_length);

            if (geckoAnim.bones != null) {
                for (Map.Entry<String, GeckoBone> boneEntry : geckoAnim.bones.entrySet()) {
                    String boneName = boneEntry.getKey();
                    GeckoBone bone = boneEntry.getValue();

                    if (bone.rotation != null) {
                        builder.addAnimation(boneName, createChannel(AnimationChannel.Targets.ROTATION, bone.rotation, true));
                    }
                    if (bone.position != null) {
                        builder.addAnimation(boneName, createChannel(AnimationChannel.Targets.POSITION, bone.position, false));
                    }
                    if (bone.scale != null) {
                        builder.addAnimation(boneName, createChannel(AnimationChannel.Targets.SCALE, bone.scale, false));
                    }
                }
            }
            result.put(animName, builder.build());
        }
        return result;
    }

    private static AnimationChannel createChannel(AnimationChannel.Target target, Map<String, GeckoKeyframe> keyframes, boolean isRotation) {
        List<Keyframe> frameList = new ArrayList<>();

        // Ordernar os keyframes cronologicamente pelo tempo (chave do JSON)
        List<Map.Entry<String, GeckoKeyframe>> sortedFrames = new ArrayList<>(keyframes.entrySet());
        sortedFrames.sort(Comparator.comparingDouble(e -> Double.parseDouble(e.getKey())));

        for (Map.Entry<String, GeckoKeyframe> entry : sortedFrames) {
            float time = Float.parseFloat(entry.getKey());
            float[] vec = entry.getValue().vector;

            Vector3f jomlVec;
            if (isRotation) {
                jomlVec = KeyframeAnimations.degreeVec(vec[0], vec[1], vec[2]);
            } else if (target == AnimationChannel.Targets.POSITION) {
                jomlVec = KeyframeAnimations.posVec(vec[0], vec[1], vec[2]);
            } else {
                jomlVec = KeyframeAnimations.scaleVec(vec[0], vec[1], vec[2]);
            }

            // Para essa PoC, estamos setando tudo como LINEAR. 
            // O ideal no futuro é checar se o JSON declara "catmullrom" ou "step".
            frameList.add(new Keyframe(time, jomlVec, AnimationChannel.Interpolations.LINEAR));
        }

        return new AnimationChannel(target, frameList.toArray(new Keyframe[0]));
    }

    // --- POJOs (Plain Old Java Objects) para mapear o formato do JSON GeckoLib / Bedrock ---

    private static class GeckoAnimationFile {
        public String format_version;
        public Map<String, GeckoAnimation> animations;
    }

    private static class GeckoAnimation {
        public float animation_length;
        public Map<String, GeckoBone> bones;
    }

    private static class GeckoBone {
        public Map<String, GeckoKeyframe> rotation;
        public Map<String, GeckoKeyframe> position;
        public Map<String, GeckoKeyframe> scale;
    }

    private static class GeckoKeyframe {
        public float[] vector;
    }
}
