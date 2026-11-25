package net.dndats.hackersandslashers.client.effects.vfx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zigythebird.playeranim.accessors.IAnimatedPlayer;
import com.zigythebird.playeranim.animation.PlayerAnimManager;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.vfx.model.BedrockGeoModel;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Manages client-side player-attached Blockbench {@code .geo.json} VFX instances,
 * tick updates, and bone-inherited rendering.
 */
public final class PlayerVfxManager {

    private static final Map<UUID, List<ActivePlayerVfx>> ACTIVE_EFFECTS = new ConcurrentHashMap<>();

    private PlayerVfxManager() {
    }

    /**
     * Spawns and attaches a new Blockbench VFX instance (or multi-layer {@code player_vfx} composition)
     * onto the given anchor entity.
     */
    public static void spawn(Entity anchor, JsonObject params) {
        if (anchor == null || params == null) {
            return;
        }
        if (params.has("layers") && params.get("layers").isJsonArray()) {
            JsonArray layers = params.getAsJsonArray("layers");
            for (JsonElement element : layers) {
                if (element != null && element.isJsonObject()) {
                    JsonObject mergedLayer = mergeLayerParams(params, element.getAsJsonObject());
                    spawnSingleLayer(anchor, mergedLayer);
                }
            }
            return;
        }
        spawnSingleLayer(anchor, params);
    }

    private static JsonObject mergeLayerParams(JsonObject parentParams, JsonObject layerParams) {
        JsonObject merged = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : parentParams.entrySet()) {
            String key = entry.getKey();
            if (!"layers".equals(key) && !"setup".equals(key) && !"events".equals(key)) {
                merged.add(key, entry.getValue().deepCopy());
            }
        }
        for (Map.Entry<String, JsonElement> entry : layerParams.entrySet()) {
            merged.add(entry.getKey(), entry.getValue().deepCopy());
        }
        return merged;
    }

    private static void spawnSingleLayer(Entity anchor, JsonObject params) {
        String modelParam = readString(params, "model", null);
        if (modelParam == null || modelParam.isBlank()) {
            HackersAndSlashers.LOGGER.warn("attachPlayerVfx skipped: missing 'model' parameter");
            return;
        }

        String rootBone = readString(params, "rootBone",
                readString(params, "folder", readString(params, "bone", null)));

        BedrockGeoModel model = BedrockVfxRenderHelper.loadOrParseModel(modelParam, rootBone);
        if (model == null) {
            HackersAndSlashers.LOGGER.warn("attachPlayerVfx failed to load model '{}'", modelParam);
            return;
        }

        String textureParam = readString(params, "texture", null);
        if (textureParam == null || textureParam.isBlank()) {
            textureParam = BedrockVfxRenderHelper.deriveSiblingPath(modelParam, ".png");
        }
        ResourceLocation textureLoc = BedrockVfxRenderHelper.resolveTextureLocation(textureParam);
        if (textureLoc == null) {
            HackersAndSlashers.LOGGER.warn("attachPlayerVfx failed to resolve texture '{}'", textureParam);
            return;
        }

        AnimationDefinition animation = null;
        String animationParam = readString(params, "animation", null);
        if (animationParam != null && !animationParam.isBlank()) {
            String animationName = readString(params, "animationName", null);
            animation = BedrockVfxRenderHelper.loadOrParseAnimation(animationParam, animationName);
        }

        int duration = Math.max(1, readInt(params, "duration", readInt(params, "durationTicks", 20)));
        float animSpeed = readFloat(params, "animSpeed", 1.0f);
        boolean firstPerson = readBoolean(params, "firstPerson", false);

        float[] baseScale = readScaleVec(params);
        float[] offset = readVec3(params, "offset");
        float[] rotation = readVec3(params, "rotation");
        VfxRenderParameters renderParameters = VfxRenderParameters.fromContainerJson(params, AnimatableChannelLoader.DEFAULT_STEADY_ID);

        ActivePlayerVfx instance = new ActivePlayerVfx(
                model,
                textureLoc,
                animation,
                animSpeed,
                duration,
                firstPerson,
                baseScale[0], baseScale[1], baseScale[2],
                offset[0], offset[1], offset[2],
                rotation[0], rotation[1], rotation[2],
                renderParameters
        );

        ACTIVE_EFFECTS.computeIfAbsent(anchor.getUUID(), id -> new CopyOnWriteArrayList<>()).add(instance);
    }

    /**
     * Advances active VFX timers once per client tick and removes expired entries.
     */
    public static void tick() {
        if (ACTIVE_EFFECTS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, List<ActivePlayerVfx>>> mapIt = ACTIVE_EFFECTS.entrySet().iterator();
        while (mapIt.hasNext()) {
            Map.Entry<UUID, List<ActivePlayerVfx>> entry = mapIt.next();
            List<ActivePlayerVfx> list = entry.getValue();
            list.removeIf(vfx -> ++vfx.ageTicks >= vfx.durationTicks);
            if (list.isEmpty()) {
                mapIt.remove();
            }
        }
    }

    /**
     * Renders all active VFX attached to the given living entity inside the player model's render layer.
     */
    public static void renderForEntity(
            LivingEntity entity,
            PlayerModel<?> playerModel,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            float partialTicks,
            boolean isFirstPersonPass
    ) {
        List<ActivePlayerVfx> list = ACTIVE_EFFECTS.get(entity.getUUID());
        if (list == null || list.isEmpty()) {
            return;
        }

        for (ActivePlayerVfx vfx : list) {
            if (isFirstPersonPass && !vfx.firstPerson) {
                continue;
            }

            float ageWithPartial = vfx.ageTicks + partialTicks;
            if (ageWithPartial >= vfx.durationTicks) {
                continue;
            }

            float alpha = vfx.renderParameters.computeTickAlpha(ageWithPartial, vfx.durationTicks);
            if (alpha <= 0.005f) {
                continue;
            }

            float lifeProgress = Mth.clamp(ageWithPartial / (float) vfx.durationTicks, 0.0f, 1.0f);
            float scaleMult = vfx.renderParameters.computeModelScale(lifeProgress);

            poseStack.pushPose();

            // Cancel PAL's whole-player "body" bone transform for elements placed outside any player bone (ROOT)
            if (!vfx.model.getAnchor().inheritsPalBody()) {
                undoPalBodyTransform(entity, poseStack);
            } else {
                // Inherit the target vanilla PlayerModel bone transform if attached to a rig bone
                ModelPart attachedBone = vfx.model.getAnchor().resolveModelPart(playerModel);
                if (attachedBone != null) {
                    attachedBone.translateAndRotate(poseStack);
                }
            }

            // Apply user-configured offset (Y negated because PlayerModel +Y points down) and rotation
            if (vfx.offsetX != 0.0f || vfx.offsetY != 0.0f || vfx.offsetZ != 0.0f) {
                poseStack.translate(vfx.offsetX, -vfx.offsetY, vfx.offsetZ);
            }
            if (vfx.rotZ != 0.0f) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(vfx.rotZ));
            }
            if (vfx.rotY != 0.0f) {
                poseStack.mulPose(Axis.YP.rotationDegrees(vfx.rotY));
            }
            if (vfx.rotX != 0.0f) {
                poseStack.mulPose(Axis.XP.rotationDegrees(vfx.rotX));
            }

            float sx = vfx.scaleX * scaleMult;
            float sy = vfx.scaleY * scaleMult;
            float sz = vfx.scaleZ * scaleMult;
            if (sx != 1.0f || sy != 1.0f || sz != 1.0f) {
                poseStack.scale(sx, sy, sz);
            }

            BedrockVfxRenderHelper.renderModel(
                    vfx.model,
                    vfx.texture,
                    vfx.animation,
                    vfx.animSpeed,
                    ageWithPartial,
                    lifeProgress,
                    alpha,
                    vfx.renderParameters,
                    poseStack,
                    bufferSource,
                    packedLight
            );

            poseStack.popPose();
        }
    }

    /**
     * Clears cached models, animations, and bumps the texture sync generation (e.g. on asset sync or reload).
     */
    public static void clearCaches() {
        BedrockVfxRenderHelper.clearCaches();
    }

    private static void undoPalBodyTransform(LivingEntity entity, PoseStack poseStack) {
        if (!(entity instanceof IAnimatedPlayer animatedPlayer)) {
            return;
        }
        PlayerAnimManager manager = animatedPlayer.playerAnimLib$getAnimManager();
        if (manager == null || !manager.isActive()) {
            return;
        }
        PlayerAnimBone body = manager.get3DTransform(new PlayerAnimBone("body"));
        boolean hasTransform = body.getPosX() != 0.0f || body.getPosY() != 0.0f || body.getPosZ() != 0.0f
                || body.getRotX() != 0.0f || body.getRotY() != 0.0f || body.getRotZ() != 0.0f
                || body.getScaleX() != 1.0f || body.getScaleY() != 1.0f || body.getScaleZ() != 1.0f;
        if (!hasTransform) {
            return;
        }

        // Step out of LivingEntityRenderer/PlayerRenderer model frame back to end of setupRotations
        poseStack.translate(0.0f, 1.501f, 0.0f);
        float invPlayerScale = 1.0f / 0.9375f;
        poseStack.scale(-invPlayerScale, -invPlayerScale, invPlayerScale);

        // Invert PAL PlayerRendererMixin.applyBodyTransforms in exact reverse order
        poseStack.translate(0.0, 0.75, 0.0);
        if (body.getRotX() != 0.0f || body.getRotY() != 0.0f || body.getRotZ() != 0.0f) {
            Quaternionf invRot = new Quaternionf()
                    .rotationZYX(body.getRotZ(), -body.getRotY(), -body.getRotX())
                    .invert();
            poseStack.mulPose(invRot);
        }
        poseStack.translate(
                body.getPosX() / 16.0,
                -(body.getPosY() / 16.0 + 0.75),
                -body.getPosZ() / 16.0
        );
        if (body.getScaleX() != 1.0f || body.getScaleY() != 1.0f || body.getScaleZ() != 1.0f) {
            float sx = body.getScaleX() != 0.0f ? 1.0f / body.getScaleX() : 1.0f;
            float sy = body.getScaleY() != 0.0f ? 1.0f / body.getScaleY() : 1.0f;
            float sz = body.getScaleZ() != 0.0f ? 1.0f / body.getScaleZ() : 1.0f;
            poseStack.scale(sx, sy, sz);
        }

        // Re-enter PlayerRenderer model frame without PAL's body bone transform
        poseStack.scale(-0.9375f, -0.9375f, 0.9375f);
        poseStack.translate(0.0f, -1.501f, 0.0f);
    }

    /**
     * Clears all currently playing player VFX instances (e.g. on disconnect).
     */
    public static void clearActive() {
        ACTIVE_EFFECTS.clear();
    }

    private static String readString(JsonObject obj, String key, String fallback) {
        if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
            return obj.get(key).getAsString();
        }
        return fallback;
    }

    private static int readInt(JsonObject obj, String key, int fallback) {
        if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
            return obj.get(key).getAsInt();
        }
        return fallback;
    }

    private static float readFloat(JsonObject obj, String key, float fallback) {
        if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
            return obj.get(key).getAsFloat();
        }
        return fallback;
    }

    private static boolean readBoolean(JsonObject obj, String key, boolean fallback) {
        if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
            return obj.get(key).getAsBoolean();
        }
        return fallback;
    }

    private static float[] readVec3(JsonObject obj, String key) {
        if (obj.has(key) && obj.get(key).isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray(key);
            if (arr.size() >= 3) {
                return new float[]{
                        arr.get(0).getAsFloat(),
                        arr.get(1).getAsFloat(),
                        arr.get(2).getAsFloat()
                };
            }
        }
        return new float[]{0.0f, 0.0f, 0.0f};
    }

    private static float[] readScaleVec(JsonObject obj) {
        if (obj.has("scale")) {
            JsonElement elem = obj.get("scale");
            if (elem.isJsonArray()) {
                JsonArray arr = elem.getAsJsonArray();
                if (arr.size() >= 3) {
                    return new float[]{
                            arr.get(0).getAsFloat(),
                            arr.get(1).getAsFloat(),
                            arr.get(2).getAsFloat()
                    };
                }
            } else if (elem.isJsonPrimitive()) {
                float s = elem.getAsFloat();
                return new float[]{s, s, s};
            }
        }
        return new float[]{1.0f, 1.0f, 1.0f};
    }

    private static final class ActivePlayerVfx {
        final BedrockGeoModel model;
        final ResourceLocation texture;
        final AnimationDefinition animation;
        final float animSpeed;
        final int durationTicks;
        final boolean firstPerson;
        final float scaleX;
        final float scaleY;
        final float scaleZ;
        final float offsetX;
        final float offsetY;
        final float offsetZ;
        final float rotX;
        final float rotY;
        final float rotZ;
        final VfxRenderParameters renderParameters;
        int ageTicks = 0;

        ActivePlayerVfx(
                BedrockGeoModel model,
                ResourceLocation texture,
                AnimationDefinition animation,
                float animSpeed,
                int durationTicks,
                boolean firstPerson,
                float scaleX,
                float scaleY,
                float scaleZ,
                float offsetX,
                float offsetY,
                float offsetZ,
                float rotX,
                float rotY,
                float rotZ,
                VfxRenderParameters renderParameters
        ) {
            this.model = model;
            this.texture = texture;
            this.animation = animation;
            this.animSpeed = animSpeed;
            this.durationTicks = durationTicks;
            this.firstPerson = firstPerson;
            this.scaleX = scaleX;
            this.scaleY = scaleY;
            this.scaleZ = scaleZ;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.offsetZ = offsetZ;
            this.rotX = rotX;
            this.rotY = rotY;
            this.rotZ = rotZ;
            this.renderParameters = renderParameters;
        }
    }
}

