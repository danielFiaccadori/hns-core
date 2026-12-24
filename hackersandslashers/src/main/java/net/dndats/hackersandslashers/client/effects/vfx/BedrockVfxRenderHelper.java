package net.dndats.hackersandslashers.client.effects.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.animations.VanillaAnimationParser;
import net.dndats.hnscript.client.assets.AssetCache;
import net.dndats.hackersandslashers.client.effects.vfx.model.BedrockGeoModel;
import net.dndats.hackersandslashers.client.effects.vfx.model.BedrockGeoModelParser;
import net.dndats.hackersandslashers.client.utils.ClientVfxRenderHelper;
import net.dndats.hnscript.client.utils.DynamicTextureManager;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.dndats.hnscript.utils.FancyPathParser;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@OnlyIn(Dist.CLIENT)
public final class BedrockVfxRenderHelper {

    private static final Map<String, BedrockGeoModel> MODEL_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Map<String, AnimationDefinition>> ANIMATION_CACHE = new ConcurrentHashMap<>();
    private static final AtomicLong SYNC_GENERATION = new AtomicLong(0);

    private BedrockVfxRenderHelper() {
    }

    public static boolean isGeoModelPath(@Nullable String modelPath) {
        return modelPath != null && modelPath.trim().toLowerCase(Locale.ROOT).endsWith(".geo.json");
    }

    public static void clearCaches() {
        MODEL_CACHE.clear();
        ANIMATION_CACHE.clear();
        SYNC_GENERATION.incrementAndGet();
    }

    @Nullable
    public static BedrockGeoModel loadOrParseModel(String modelPath, @Nullable String rootBone) {
        if (modelPath == null || modelPath.isBlank()) {
            return null;
        }
        String normalizedRoot = rootBone != null ? rootBone : "";
        String cacheKey = modelPath + "#" + normalizedRoot;
        BedrockGeoModel cached = MODEL_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        byte[] bytes = loadModelOrAnimationBytes(modelPath, ".geo.json");
        if (bytes == null) {
            return null;
        }

        String baseName = extractBaseName(modelPath);
        BedrockGeoModel parsed = BedrockGeoModelParser.parse(bytes, baseName, normalizedRoot);
        if (parsed != null) {
            MODEL_CACHE.put(cacheKey, parsed);
        }
        return parsed;
    }

    @Nullable
    public static AnimationDefinition loadOrParseAnimation(String animPath, @Nullable String clipName) {
        if (animPath == null || animPath.isBlank()) {
            return null;
        }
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

    @Nullable
    public static ResourceLocation resolveTextureLocation(String rawTexturePath) {
        if (rawTexturePath == null || rawTexturePath.isBlank()) {
            return null;
        }
        ResourceLocation resolved = FancyPathParser.parseLocation(rawTexturePath);
        if (resolved == null) {
            return null;
        }
        ResourceLocation withExt = ensureExtension(resolved, ".png");

        byte[] syncedBytes = AssetCache.INSTANCE.getTexture(withExt);
        if (syncedBytes != null && syncedBytes.length > 0) {
            String dynKey = "vfx_tex_v" + SYNC_GENERATION.get() + "_" + withExt;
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

    public static String deriveSiblingPath(String modelPath, String targetExtension) {
        if (modelPath.endsWith(".geo.json")) {
            return modelPath.substring(0, modelPath.length() - ".geo.json".length()) + targetExtension;
        }
        if (modelPath.endsWith(".json")) {
            return modelPath.substring(0, modelPath.length() - ".json".length()) + targetExtension;
        }
        return modelPath + targetExtension;
    }

    public static void renderModel(
            BedrockGeoModel model,
            ResourceLocation texture,
            @Nullable AnimationDefinition animation,
            float animSpeed,
            float ageTicks,
            float lifeProgress,
            float alpha,
            VfxRenderParameters renderParams,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        if (model == null || texture == null) {
            return;
        }

        model.resetToRestPose();
        if (animation != null) {
            long elapsedMillis = (long) (ageTicks * 50.0f);
            model.applyAnimation(animation, elapsedMillis, animSpeed);
        }

        int colorRgb = ClientVfxRenderHelper.sampleColorRgb(renderParams, lifeProgress, 0.5f, 0xFFFFFF);
        float r = ((colorRgb >> 16) & 0xFF) / 255.0f;
        float g = ((colorRgb >> 8) & 0xFF) / 255.0f;
        float b = (colorRgb & 0xFF) / 255.0f;
        float sampledAdditive = renderParams.sampleAdditive(lifeProgress);
        float sampledGlow = renderParams.sampleGlow(lifeProgress);
        int renderLight = ClientVfxRenderHelper.resolvePackedLight(sampledAdditive, sampledGlow, packedLight);

        for (RenderType renderType : ClientVfxRenderHelper.resolveRenderTypes(texture, renderParams, sampledAdditive, sampledGlow)) {
            VertexConsumer consumer = bufferSource.getBuffer(renderType);
            int packedOverlay = ClientVfxRenderHelper.resolvePackedOverlay(renderType, sampledAdditive, sampledGlow);
            model.render(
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
    }

    @Nullable
    private static byte[] loadModelOrAnimationBytes(String rawPath, String defaultExt) {
        ResourceLocation loc = FancyPathParser.parseLocation(rawPath);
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

    private static ResourceLocation ensureExtension(ResourceLocation loc, String extension) {
        if (extension == null || extension.isEmpty() || loc.getPath().endsWith(extension)) {
            return loc;
        }
        return ResourceLocation.fromNamespaceAndPath(loc.getNamespace(), loc.getPath() + extension);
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
}

