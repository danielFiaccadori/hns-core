package net.dndats.hackersandslashers.client.animations;

import com.google.gson.Gson;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;
import org.joml.Vector3f;

import java.io.Reader;
import java.util.*;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.lang.reflect.Type;

public class VanillaAnimationParser {

    private static class GeckoKeyframeDeserializer implements JsonDeserializer<GeckoKeyframe> {
        @Override
        public GeckoKeyframe deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
            GeckoKeyframe kf = new GeckoKeyframe();
            if (json.isJsonArray()) {
                kf.vector = context.deserialize(json, float[].class);
            } else if (json.isJsonObject()) {
                JsonObject obj = json.getAsJsonObject();
                if (obj.has("vector")) {
                    kf.vector = context.deserialize(obj.get("vector"), float[].class);
                } else if (obj.has("post")) {
                    // Blockbench sometimes outputs 'post' and 'pre' arrays directly, or objects
                    JsonElement post = obj.get("post");
                    if (post.isJsonArray()) {
                        kf.vector = context.deserialize(post, float[].class);
                    } else if (post.isJsonObject() && post.getAsJsonObject().has("vector")) {
                        kf.vector = context.deserialize(post.getAsJsonObject().get("vector"), float[].class);
                    }
                }
                
                if (obj.has("easing")) {
                    kf.easing = obj.get("easing").getAsString();
                }
            }
            return kf;
        }
    }

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(GeckoKeyframe.class, new GeckoKeyframeDeserializer())
            .create();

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
        sortedFrames.sort(Comparator.comparingDouble(e -> {
            try {
                return Double.parseDouble(e.getKey());
            } catch (NumberFormatException ex) {
                return 0.0;
            }
        }));

        for (Map.Entry<String, GeckoKeyframe> entry : sortedFrames) {
            GeckoKeyframe kf = entry.getValue();
            if (kf == null || kf.vector == null || kf.vector.length < 3) continue;

            float time;
            try {
                time = Float.parseFloat(entry.getKey());
            } catch (NumberFormatException ex) {
                time = 0.0f;
            }
            
            float[] vec = kf.vector;

            Vector3f jomlVec;
            if (isRotation) {
                jomlVec = KeyframeAnimations.degreeVec(vec[0], vec[1], vec[2]);
            } else if (target == AnimationChannel.Targets.POSITION) {
                jomlVec = KeyframeAnimations.posVec(vec[0], vec[1], vec[2]);
            } else {
                jomlVec = KeyframeAnimations.scaleVec(vec[0], vec[1], vec[2]);
            }

            AnimationChannel.Interpolation interp = AnimationEasings.fromString(kf.easing);
            frameList.add(new Keyframe(time, jomlVec, interp));
        }

        return new AnimationChannel(target, frameList.toArray(new Keyframe[0]));
    }

    // --- POJOs to map GeckoLib / Bedrock JSON format ---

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
        public String easing;
    }
}
