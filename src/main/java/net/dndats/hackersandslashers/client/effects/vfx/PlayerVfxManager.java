package net.dndats.hackersandslashers.client.effects.vfx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zigythebird.playeranim.accessors.IAnimatedPlayer;
import com.zigythebird.playeranim.animation.PlayerAnimManager;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.animations.VanillaAnimationParser;
import net.dndats.hackersandslashers.client.assets.AssetCache;
import net.dndats.hackersandslashers.client.effects.vfx.model.BedrockGeoModel;
import net.dndats.hackersandslashers.client.effects.vfx.model.BedrockGeoModelParser;
import net.dndats.hackersandslashers.client.utils.ClientVfxRenderHelper;
import net.dndats.hackersandslashers.client.utils.DynamicTextureManager;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.dndats.hackersandslashers.utils.helper.ResourceHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;

import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Manages client-side player-attached Blockbench {@code .geo.json} VFX instances,
 * model/animation parsing caches, tick updates, and bone-inherited rendering.
 */
public final class PlayerVfxManager {

    private static final Map<UUID, List<ActivePlayerVfx>> ACTIVE_EFFECTS = new ConcurrentHashMap<>();
    private static final Map<String, BedrockGeoModel> MODEL_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Map<String, AnimationDefinition>> ANIMATION_CACHE = new ConcurrentHashMap<>();
    private static final AtomicLong SYNC_GENERATION = new AtomicLong(0);

    private PlayerVfxManager() {
    }

    /**
     * Spawns and attaches a new Blockbench VFX instance onto the given anchor entity.
     */
    public static void spawn(Entity anchor, JsonObject params) {
        if (anchor == null || params == null) {
            return;
        }
        String modelParam = readString(params, "model", null);
        if (modelParam == null || modelParam.isBlank()) {
            HackersAndSlashers.LOGGER.warn("attachPlayerVfx skipped: missing 'model' parameter");
            return;
        }

        String rootBone = readString(params, "rootBone",
                readString(params, "folder", readString(params, "bone", null)));

        BedrockGeoModel model = loadOrParseModel(modelParam, rootBone);
        if (model == null) {
            HackersAndSlashers.LOGGER.warn("attachPlayerVfx failed to load model '{}'", modelParam);
            return;
        }

        String textureParam = readString(params, "texture", null);
        if (textureParam == null || textureParam.isBlank()) {
            textureParam = deriveSiblingPath(modelParam, ".png");
        }
        ResourceLocation textureLoc = resolveTextureLocation(textureParam);
        if (textureLoc == null) {
            HackersAndSlashers.LOGGER.warn("attachPlayerVfx failed to resolve texture '{}'", textureParam);
            return;
        }

        AnimationDefinition animation = null;
        String animationParam = readString(params, "animation", null);
        if (animationParam != null && !animationParam.isBlank()) {
            String animationName = readString(params, "animationName", null);
            animation = loadOrParseAnimation(animationParam, animationName);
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

            vfx.model.resetToRestPose();
            if (vfx.animation != null) {
                long elapsedMillis = (long) (ageWithPartial * 50.0f);
                vfx.model.applyAnimation(vfx.animation, elapsedMillis, vfx.animSpeed);
            }

            int colorRgb = ClientVfxRenderHelper.sampleColorRgb(vfx.renderParameters, lifeProgress, 0.5f, 0xFFFFFF);
            float r = ((colorRgb >> 16) & 0xFF) / 255.0f;
            float g = ((colorRgb >> 8) & 0xFF) / 255.0f;
            float b = (colorRgb & 0xFF) / 255.0f;
            float sampledAdditive = vfx.renderParameters.sampleAdditive(lifeProgress);
            float sampledGlow = vfx.renderParameters.sampleGlow(lifeProgress);
            int renderLight = ClientVfxRenderHelper.resolvePackedLight(sampledAdditive, sampledGlow, packedLight);

            for (RenderType renderType : ClientVfxRenderHelper.resolveRenderTypes(vfx.texture, vfx.renderParameters, sampledAdditive, sampledGlow)) {
                VertexConsumer consumer = bufferSource.getBuffer(renderType);
                int packedOverlay = ClientVfxRenderHelper.resolvePackedOverlay(renderType, sampledAdditive, sampledGlow);
                vfx.model.render(
                        poseStack,
                        consumer,
                        renderLight,
                        packedOverlay,
                        r,
                        g,
                        b,
                        alpha
                );
            }

            poseStack.popPose();
        }
    }

    /**
     * Clears cached models, animations, and bumps the texture sync generation (e.g. on asset sync or reload).
     */
    public static void clearCaches() {
        MODEL_CACHE.clear();
        ANIMATION_CACHE.clear();
        SYNC_GENERATION.incrementAndGet();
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

    private static BedrockGeoModel loadOrParseModel(String modelPath, String rootBone) {
        String cacheKey = modelPath + "#" + (rootBone != null ? rootBone : "");
        BedrockGeoModel cached = MODEL_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        byte[] bytes = loadModelOrAnimationBytes(modelPath, ".geo.json");
        if (bytes == null) {
            return null;
        }

        String baseName = extractBaseName(modelPath);
        BedrockGeoModel parsed = BedrockGeoModelParser.parse(bytes, baseName, rootBone);
        if (parsed != null) {
            MODEL_CACHE.put(cacheKey, parsed);
        }
        return parsed;
    }

    private static AnimationDefinition loadOrParseAnimation(String animPath, String clipName) {
        Map<String, AnimationDefinition> clips = ANIMATION_CACHE.computeIfAbsent(animPath, path -> {
            byte[] bytes = loadModelOrAnimationBytes(path, ".animation.json");
            if (bytes == null) {
                return Map.of();
            }
            return VanillaAnimationParser.parse(new StringReader(new String(bytes, StandardCharsets.UTF_8)));
        });

        if (clips == null || clips.isEmpty()) {
            return null;
        }
        if (clipName != null && !clipName.isBlank()) {
            AnimationDefinition named = clips.get(clipName);
            if (named != null) {
                return named;
            }
        }
        return clips.values().iterator().next();
    }

    private static byte[] loadModelOrAnimationBytes(String rawPath, String defaultExt) {
        ResourceLocation loc = ResourceHelper.resolvePath(null, rawPath);
        if (loc == null) {
            return null;
        }

        byte[] synced = AssetCache.INSTANCE.getModelData(loc, defaultExt);
        if (synced != null) {
            return synced;
        }

        ResourceLocation withExt = ensureExtension(loc, defaultExt);
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(withExt);
        if (res.isEmpty() && !withExt.equals(loc)) {
            res = Minecraft.getInstance().getResourceManager().getResource(loc);
        }
        if (res.isPresent()) {
            try (InputStream is = res.get().open()) {
                return is.readAllBytes();
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.warn("Failed to read resource {}: {}", withExt, e.getMessage());
            }
        }
        return null;
    }

    private static ResourceLocation resolveTextureLocation(String rawTexturePath) {
        ResourceLocation resolved = ResourceHelper.resolvePath(null, rawTexturePath);
        if (resolved == null) {
            return null;
        }
        ResourceLocation withExt = ensureExtension(resolved, ".png");

        // Register datapack-synced textures directly into TextureManager via DynamicTextureManager
        // because VirtualPackResources isn't re-indexed by ResourceManager on AssetCache sync.
        byte[] syncedBytes = AssetCache.INSTANCE.getTexture(withExt);
        if (syncedBytes != null && syncedBytes.length > 0) {
            String dynKey = "player_vfx_v" + SYNC_GENERATION.get() + "_" + withExt;
            ResourceLocation registered = DynamicTextureManager.registerFromBytes(dynKey, syncedBytes);
            if (registered != null) {
                return registered;
            }
        }

        String path = withExt.getPath();
        if (!path.startsWith("textures/")) {
            ResourceLocation prefixed = ResourceLocation.fromNamespaceAndPath(
                    withExt.getNamespace(), "textures/" + path
            );
            if (Minecraft.getInstance().getResourceManager().getResource(prefixed).isPresent()) {
                return prefixed;
            }
        }
        return withExt;
    }

    private static ResourceLocation ensureExtension(ResourceLocation loc, String extension) {
        if (extension == null || extension.isEmpty() || loc.getPath().endsWith(extension)) {
            return loc;
        }
        return ResourceLocation.fromNamespaceAndPath(loc.getNamespace(), loc.getPath() + extension);
    }

    private static String deriveSiblingPath(String modelPath, String targetExtension) {
        if (modelPath.endsWith(".geo.json")) {
            return modelPath.substring(0, modelPath.length() - ".geo.json".length()) + targetExtension;
        }
        if (modelPath.endsWith(".json")) {
            return modelPath.substring(0, modelPath.length() - ".json".length()) + targetExtension;
        }
        return modelPath + targetExtension;
    }

    private static String extractBaseName(String rawPath) {
        String normalized = rawPath.replace('\\', '/');
        int lastSlash = normalized.lastIndexOf('/');
        String file = lastSlash >= 0 ? normalized.substring(lastSlash + 1) : normalized;
        if (file.endsWith(".geo.json")) {
            return file.substring(0, file.length() - ".geo.json".length());
        }
        if (file.endsWith(".json")) {
            return file.substring(0, file.length() - ".json".length());
        }
        return file;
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

