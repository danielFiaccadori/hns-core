package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.HitStopManager;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.dndats.hackersandslashers.client.utils.DistortionDirectMeshHelper;
import net.dndats.hackersandslashers.client.utils.DistortionFrameBufferHelper;
import net.dndats.hackersandslashers.client.utils.ShockwaveDistortionHelper;
import net.dndats.hackersandslashers.client.utils.TrailRenderingHelper;
import net.dndats.hackersandslashers.common.setup.ModDataPackRegistries;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.scripting.loaders.TrailDefinitionLoader;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.enums.TrailUvMode;
import net.dndats.hackersandslashers.scripting.script_classes.TrailColor;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.dndats.hackersandslashers.scripting.script_classes.TrailSparkConfig;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponTrailOverride;
import net.dndats.hackersandslashers.utils.helper.CollisionCapsuleMathHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponHitboxData;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Central client-side trail and VFX rendering system.
 * Manages melee weapon trails, projectile ribbons, parry flashes,
 * screen-aligned impact billboards, and terrain surface slicing trails.
 * 
 * Some utilities from this class have been moved to:
 * @link TrailRenderingHelper.java
 * 
 * Also, you can find the trail points at:
 * @link TrailPoint.java
 */

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class TrailSystem {

    private static final Map<String, List<TrailInstance>> entityTrails = new ConcurrentHashMap<>();
    
    private static long lastRenderTime = 0;

    private static int currentRenderFrame = 0;
    
    public static int getCurrentRenderFrame() {
        return currentRenderFrame;
    }
    
    private static final Map<String, Integer> lastRecordFrame = new ConcurrentHashMap<>();
    private static final PoseStack.Pose CAMERA_SPACE_POSE = new PoseStack().last();
    private static final Matrix4f IDENTITY_MATRIX = CAMERA_SPACE_POSE.pose();

    public static final ResourceLocation TRAIL_TEXTURE = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/trail_base.png");
    private static final Set<ResourceLocation> loggedCorruptedTrails = new HashSet<>();
    public static final Map<ResourceLocation, TrailDefinition> CLIENT_TRAILS = new ConcurrentHashMap<>();

    public static TrailDefinition getTrailDefinition(ResourceLocation id) {
        if (id == null) return null;

        TrailDefinition synced = CLIENT_TRAILS.get(id);
        if (synced != null) {
            return synced;
        }

        TrailDefinition loaderDef = TrailDefinitionLoader.INSTANCE.getTrail(id);
        if (loaderDef != null) {
            return loaderDef;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null) {
            var serverReg = mc.getSingleplayerServer().registryAccess().registry(ModDataPackRegistries.TRAIL_DEFINITION_REGISTRY);
            if (serverReg.isPresent()) {
                TrailDefinition def = serverReg.get().get(id);
                if (def != null) return def;
            }
        }

        if (mc.level != null) {
            var registry = mc.level.registryAccess().registry(ModDataPackRegistries.TRAIL_DEFINITION_REGISTRY);
            if (registry.isPresent()) {
                TrailDefinition def = registry.get().get(id);
                if (def == null && !loggedCorruptedTrails.contains(id)) {
                    loggedCorruptedTrails.add(id);
                    HackersAndSlashers.LOGGER.error("TRAIL SYSTEM: Registry is present, but trail {} is NULL! Known keys: {}", id, registry.get().keySet());
                }
                return def;
            } else {
                HackersAndSlashers.LOGGER.error("TRAIL SYSTEM: Registry {} is NOT PRESENT on the client!", ModDataPackRegistries.TRAIL_DEFINITION_REGISTRY);
            }
        }
        return null;
    }

    private static final List<ImpactParticleInstance> impactParticles = new CopyOnWriteArrayList<>();
    private static final List<SparkInstance> sparkInstances = new CopyOnWriteArrayList<>();


    public record LayerState(
            ResourceLocation texture,
            String blendMode,
            TrailColor color,
            String easeMode,
            float durationMultiplier,
            float opacity,
            float scaleMultiplierX,
            float scaleMultiplierZ,
            TrailLayer.TrailParticleConfig particles,
            TrailLayer.TrailAnimationConfig animation,
            float airResistance,
            TrailSparkConfig sparks,
            TrailLayer.TrailDistortionConfig distortion
    ) {
        public LayerState(ResourceLocation texture, String blendMode, TrailColor color, String easeMode, float durationMultiplier, float opacity, float scaleMultiplierX, float scaleMultiplierZ, TrailLayer.TrailParticleConfig particles, TrailLayer.TrailAnimationConfig animation, float airResistance, TrailSparkConfig sparks) {
            this(texture, blendMode, color, easeMode, durationMultiplier, opacity, scaleMultiplierX, scaleMultiplierZ, particles, animation, airResistance, sparks, null);
        }

        public LayerState(ResourceLocation texture, String blendMode, TrailColor color, String easeMode, float durationMultiplier, float opacity, float scaleMultiplierX, float scaleMultiplierZ, TrailLayer.TrailParticleConfig particles, TrailLayer.TrailAnimationConfig animation, float airResistance) {
            this(texture, blendMode, color, easeMode, durationMultiplier, opacity, scaleMultiplierX, scaleMultiplierZ, particles, animation, airResistance, null, null);
        }

        public LayerState(ResourceLocation texture, String blendMode, TrailColor color, String easeMode, float durationMultiplier, float opacity, float scaleMultiplier, TrailLayer.TrailParticleConfig particles) {
            this(texture, blendMode, color, easeMode, durationMultiplier, opacity, scaleMultiplier, scaleMultiplier, particles, null, 0.0f, null, null);
        }

        public LayerState(ResourceLocation texture, String blendMode, TrailColor color, String easeMode, float durationMultiplier, float opacity, float scaleMultiplier, TrailLayer.TrailParticleConfig particles, TrailLayer.TrailAnimationConfig animation) {
            this(texture, blendMode, color, easeMode, durationMultiplier, opacity, scaleMultiplier, scaleMultiplier, particles, animation, 0.0f, null, null);
        }

        public LayerState(ResourceLocation texture, String blendMode, TrailColor color, String easeMode, float durationMultiplier, float opacity, float scaleMultiplier, TrailLayer.TrailParticleConfig particles, TrailLayer.TrailAnimationConfig animation, float airResistance) {
            this(texture, blendMode, color, easeMode, durationMultiplier, opacity, scaleMultiplier, scaleMultiplier, particles, animation, airResistance, null, null);
        }

        public LayerState(ResourceLocation texture, String blendMode, TrailColor color, String easeMode, float durationMultiplier, float opacity, float scaleMultiplierX, float scaleMultiplierZ, TrailLayer.TrailParticleConfig particles) {
            this(texture, blendMode, color, easeMode, durationMultiplier, opacity, scaleMultiplierX, scaleMultiplierZ, particles, null, 0.0f, null, null);
        }

        public LayerState(ResourceLocation texture, String blendMode, TrailColor color, String easeMode, float durationMultiplier, float opacity, float scaleMultiplierX, float scaleMultiplierZ, TrailLayer.TrailParticleConfig particles, TrailLayer.TrailAnimationConfig animation) {
            this(texture, blendMode, color, easeMode, durationMultiplier, opacity, scaleMultiplierX, scaleMultiplierZ, particles, animation, 0.0f, null, null);
        }

        public float scaleMultiplier() {
            return scaleMultiplierX;
        }

        public boolean hasDistortion() {
            return distortion != null;
        }
    }

    /**
     * Samples a color from a gradient list at the specified coordinate g (0.0 to 1.0) with uniform distribution.
     *
     * @param colors The evaluated color list.
     * @param g The gradient coordinate along the rotation angle (clamped 0.0 to 1.0).
     * @param weaponColor Fallback color.
     * @return The interpolated ARGB color integer.
     */
    public static int sampleColor(List<Integer> colors, float g, int weaponColor) {
        return sampleColor(colors, g, weaponColor, null);
    }

    /**
     * Samples a color from a gradient list at the specified coordinate g (0.0 to 1.0).
     * If positions/stops are provided, interpolates according to their distribution;
     * otherwise distributes the colors uniformly across [0.0, 1.0].
     *
     * @param colors The evaluated color list.
     * @param g The gradient coordinate along the rotation angle (clamped 0.0 to 1.0).
     * @param weaponColor Fallback color.
     * @param positions Optional explicit stops for each color, matching colors.size().
     * @return The interpolated ARGB color integer.
     */
    public static int sampleColor(List<Integer> colors, float g, int weaponColor, List<Float> positions) {
        if (colors == null || colors.isEmpty()) {
            return weaponColor;
        }
        if (colors.size() == 1) {
            int c = colors.get(0);
            return c == -1 ? weaponColor : c;
        }

        float clampedG = Mth.clamp(g, 0.0f, 1.0f);

        if (positions != null && positions.size() == colors.size()) {
            if (clampedG <= positions.get(0)) {
                int c = colors.get(0);
                return c == -1 ? weaponColor : c;
            }
            if (clampedG >= positions.get(positions.size() - 1)) {
                int c = colors.get(colors.size() - 1);
                return c == -1 ? weaponColor : c;
            }

            for (int i = 0; i < positions.size() - 1; i++) {
                float p1 = positions.get(i);
                float p2 = positions.get(i + 1);
                if (clampedG >= p1 && clampedG <= p2) {
                    float range = p2 - p1;
                    float t = range > 0.00001f ? (clampedG - p1) / range : 0.0f;
                    int c1 = colors.get(i);
                    if (c1 == -1) c1 = weaponColor;
                    int c2 = colors.get(i + 1);
                    if (c2 == -1) c2 = weaponColor;
                    return interpolateColor(c1, c2, t);
                }
            }
        }

        int numSegments = colors.size() - 1;
        float scaledG = clampedG * numSegments;
        int idx1 = (int) scaledG;
        int idx2 = Math.min(idx1 + 1, colors.size() - 1);
        float t = scaledG - idx1;

        int c1 = colors.get(idx1);
        if (c1 == -1) c1 = weaponColor;
        int c2 = colors.get(idx2);
        if (c2 == -1) c2 = weaponColor;

        return interpolateColor(c1, c2, t);
    }

    /**
     * Samples an animated gradient color with support for multi-stop gradients and keyframe transitions.
     *
     * @param root The root gradient definition.
     * @param agePercent Normalized age progression from 0.0 to 1.0.
     * @param gradientCoord Gradient coordinate along rotation vector from 0.0 to 1.0.
     * @param weaponColor Weapon tint color fallback.
     * @return The interpolated ARGB color integer.
     */
    public static int sampleAnimatedColor(TrailColor root, float agePercent, float gradientCoord, int weaponColor) {
        return sampleAnimatedColor(root, agePercent, gradientCoord, weaponColor, null, 0.5f);
    }

    public static int sampleAnimatedColor(TrailColor root, float agePercent, float gradientCoord, int weaponColor, WeaponAnalyzerCache.BladeColorProfile colorProfile) {
        return sampleAnimatedColor(root, agePercent, gradientCoord, weaponColor, colorProfile, 0.5f);
    }

    /**
     * Samples an animated gradient color with support for multi-stop gradients, weapon color profiles,
     * position along blade width (bladeV), and HSL color modifiers.
     *
     * @param root The root gradient definition.
     * @param agePercent Normalized age progression from 0.0 to 1.0.
     * @param gradientCoord Gradient coordinate along rotation vector from 0.0 to 1.0.
     * @param weaponColor Weapon tint color fallback.
     * @param colorProfile Auto-detected weapon blade color gradient profile.
     * @param bladeV Ribbon V coordinate across blade width (1.0 = base, 0.0 = tip).
     * @return The interpolated ARGB color integer.
     */
    public static int sampleAnimatedColor(TrailColor root, float agePercent, float gradientCoord, int weaponColor, WeaponAnalyzerCache.BladeColorProfile colorProfile, float bladeV) {
        if (root == null) {
            float bladePos = Mth.clamp(1.0f - bladeV, 0.0f, 1.0f);
            if (colorProfile != null && colorProfile.colors != null && !colorProfile.colors.isEmpty()) {
                return sampleColor(colorProfile.colors, bladePos, weaponColor, colorProfile.positions);
            }
            return weaponColor;
        }
        if (root.getNext() == null) {
            return sampleEvaluatedColor(root, gradientCoord, weaponColor, colorProfile, bladeV);
        }

        TrailColor prev = root;
        TrailColor next = root.getNext();

        while (next != null && (next.getTime() == null || next.getTime() < agePercent)) {
            prev = next;
            next = next.getNext();
        }

        if (next == null || prev.getTime() == null || next.getTime() == null) {
            return sampleEvaluatedColor(prev, gradientCoord, weaponColor, colorProfile, bladeV);
        }

        if (agePercent <= prev.getTime()) {
            return sampleEvaluatedColor(prev, gradientCoord, weaponColor, colorProfile, bladeV);
        }

        float range = next.getTime() - prev.getTime();
        float t = (range > 0) ? (agePercent - prev.getTime()) / range : 1.0f;

        int colorPrev = sampleEvaluatedColor(prev, gradientCoord, weaponColor, colorProfile, bladeV);
        int colorNext = sampleEvaluatedColor(next, gradientCoord, weaponColor, colorProfile, bladeV);

        return interpolateColor(colorPrev, colorNext, t);
    }

    private static int sampleEvaluatedColor(TrailColor node, float gradientCoord, int weaponColor, WeaponAnalyzerCache.BladeColorProfile colorProfile, float bladeV) {
        float bladePos = Mth.clamp(1.0f - bladeV, 0.0f, 1.0f);
        int bladeColor = (colorProfile != null && colorProfile.colors != null && !colorProfile.colors.isEmpty())
                ? sampleColor(colorProfile.colors, bladePos, weaponColor, colorProfile.positions)
                : weaponColor;

        if (node == null) {
            return bladeColor;
        }

        List<Integer> rawColors = node.getColors();
        boolean isDynamicBase = rawColors == null || rawColors.isEmpty() || (rawColors.size() == 1 && rawColors.get(0) == -1);

        if (node.getColorModifier() != null && node.getColorModifier().modifiers != null && !node.getColorModifier().modifiers.isEmpty()) {
            float[] mod = sampleModifier(node.getColorModifier(), node.getPositions(), gradientCoord);
            int baseTarget = isDynamicBase ? bladeColor : sampleColor(node.getColors(), gradientCoord, weaponColor, node.getPositions());
            return applyColorModifier(baseTarget, node.getColorModifier().type, mod);
        }

        if (isDynamicBase) {
            return bladeColor;
        }

        return sampleColor(node.getEvaluatedColors(weaponColor), gradientCoord, weaponColor, node.getPositions());
    }

    public static float[] sampleModifier(TrailColor.ColorModifier colorModifier, List<Float> positions, float g) {
        if (colorModifier == null || colorModifier.modifiers == null || colorModifier.modifiers.isEmpty()) {
            return new float[]{1.0f, 1.0f, 1.0f};
        }
        List<float[]> mods = colorModifier.modifiers;
        if (mods.size() == 1) {
            return mods.get(0);
        }

        float clampedG = Mth.clamp(g, 0.0f, 1.0f);
        if (positions != null && positions.size() == mods.size()) {
            if (clampedG <= positions.get(0)) {
                return mods.get(0);
            }
            if (clampedG >= positions.get(positions.size() - 1)) {
                return mods.get(positions.size() - 1);
            }
            for (int i = 0; i < positions.size() - 1; i++) {
                float p1 = positions.get(i);
                float p2 = positions.get(i + 1);
                if (clampedG >= p1 && clampedG <= p2) {
                    float range = p2 - p1;
                    float t = range > 0.00001f ? (clampedG - p1) / range : 0.0f;
                    return interpolateModifier(mods.get(i), mods.get(i + 1), t);
                }
            }
        }

        int numSegments = mods.size() - 1;
        float scaledG = clampedG * numSegments;
        int idx1 = (int) scaledG;
        int idx2 = Math.min(idx1 + 1, mods.size() - 1);
        float t = scaledG - idx1;
        return interpolateModifier(mods.get(idx1), mods.get(idx2), t);
    }

    private static float[] interpolateModifier(float[] m1, float[] m2, float t) {
        float h = m1[0] + (m2[0] - m1[0]) * t;
        float s = m1[1] + (m2[1] - m1[1]) * t;
        float l = m1[2] + (m2[2] - m1[2]) * t;
        return new float[]{h, s, l};
    }

    public static int applyColorModifier(int baseRgb, String type, float[] mod) {
        if ("HSL".equalsIgnoreCase(type)) {
            float[] hsl = TrailColor.rgbToHsl(baseRgb);
            float h = (hsl[0] * mod[0]) % 1.0f;
            if (h < 0.0f) h += 1.0f;
            float s = Math.clamp(hsl[1] * mod[1], 0.0f, 1.0f);
            float l = Math.clamp(hsl[2] * mod[2], 0.0f, 1.0f);
            int alpha = (baseRgb >> 24) & 0xFF;
            if (alpha == 0) alpha = 255;
            return (alpha << 24) | (TrailColor.hslToRgb(h, s, l) & 0x00FFFFFF);
        } else {
            float r = ((baseRgb >> 16) & 0xFF) / 255.0f;
            float g = ((baseRgb >> 8) & 0xFF) / 255.0f;
            float b = (baseRgb & 0xFF) / 255.0f;
            int ir = Math.clamp((int)(r * mod[0] * 255.0f), 0, 255);
            int ig = Math.clamp((int)(g * mod[1] * 255.0f), 0, 255);
            int ib = Math.clamp((int)(b * mod[2] * 255.0f), 0, 255);
            int alpha = (baseRgb >> 24) & 0xFF;
            if (alpha == 0) alpha = 255;
            return (alpha << 24) | (ir << 16) | (ig << 8) | ib;
        }
    }

    private static int interpolateColor(int c1, int c2, float t) {
        int a1 = (c1 >> 24) & 0xFF;
        int r1 = (c1 >> 16) & 0xFF;
        int g1 = (c1 >> 8) & 0xFF;
        int b1 = c1 & 0xFF;

        int a2 = (c2 >> 24) & 0xFF;
        int r2 = (c2 >> 16) & 0xFF;
        int g2 = (c2 >> 8) & 0xFF;
        int b2 = c2 & 0xFF;

        int a = (int) (a1 + (a2 - a1) * t);
        int r = (int) (r1 + (r2 - r1) * t);
        int g = (int) (g1 + (g2 - g1) * t);
        int b = (int) (b1 + (b2 - b1) * t);

        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static float calculateGradientCoord(float u, float v, float rotationDeg) {
        float uCentered = u - 0.5f;
        float vCentered = v - 0.5f;
        float angleRad = (float) Math.toRadians(rotationDeg);
        float cosA = (float) Math.cos(angleRad);
        float sinA = (float) Math.sin(angleRad);
        float g = uCentered * cosA - vCentered * sinA + 0.5f;
        return Mth.clamp(g, 0.0f, 1.0f);
    }

    public static class TrailInstance {
        public final Deque<TrailPoint> points = new ArrayDeque<>();
        public final int color; // The base weapon color used for logic
        public final WeaponAnalyzerCache.BladeColorProfile colorProfile;
        public final boolean isMirrored;
        public final boolean isLeftHand;
        public long startTime;
        public final long lifetime;
        public final List<LayerState> layers;
        public final List<LayerState> thicknessLayers;
        public final WeaponTrailOverride trailOverride;
        public final Float thickness;
        public final HitType hitType;
        public final TrailUvMode uvMode;
        public float expectedArcLength;
        public float totalAccumulatedDistance = 0.0f;
        public boolean sealed = false; // When true, no new points are accepted (trail just fades out)
        public boolean isMotionTrail = false; // Whether this trail is a non-attack dynamic motion/spin trail
        public boolean isCameraSpace = false; // When true, trail is rendered directly in Camera/View Space (screen-locked)

        public TrailInstance(int color, boolean isMirrored, boolean isLeftHand, long startTime, long lifetime, List<LayerState> layers, List<LayerState> thicknessLayers, WeaponTrailOverride trailOverride, Float thickness, HitType hitType, TrailUvMode uvMode, float expectedArcLength, boolean isMotionTrail, WeaponAnalyzerCache.BladeColorProfile colorProfile) {
            this.color = color;
            this.colorProfile = colorProfile != null ? colorProfile : WeaponAnalyzerCache.BladeColorProfile.single(color);
            this.isMirrored = isMirrored;
            this.isLeftHand = isLeftHand;
            this.startTime = startTime;
            this.lifetime = lifetime;
            this.layers = layers;
            this.thicknessLayers = thicknessLayers;
            this.trailOverride = trailOverride;
            this.thickness = thickness;
            this.hitType = hitType != null ? hitType : HitType.SLASH;
            this.uvMode = uvMode != null ? uvMode : TrailUvMode.ARC_PROGRESS;
            this.expectedArcLength = expectedArcLength > 0.001f ? expectedArcLength : 3.0f;
            this.isMotionTrail = isMotionTrail;
        }

        public TrailInstance(int color, boolean isMirrored, boolean isLeftHand, long startTime, long lifetime, List<LayerState> layers, List<LayerState> thicknessLayers, WeaponTrailOverride trailOverride, Float thickness, HitType hitType, TrailUvMode uvMode, float expectedArcLength) {
            this(color, isMirrored, isLeftHand, startTime, lifetime, layers, thicknessLayers, trailOverride, thickness, hitType, uvMode, expectedArcLength, false, null);
        }

        public TrailInstance(int color, boolean isMirrored, boolean isLeftHand, long startTime, long lifetime, List<LayerState> layers, List<LayerState> thicknessLayers, WeaponTrailOverride trailOverride, Float thickness, HitType hitType, TrailUvMode uvMode, float expectedArcLength, boolean isMotionTrail) {
            this(color, isMirrored, isLeftHand, startTime, lifetime, layers, thicknessLayers, trailOverride, thickness, hitType, uvMode, expectedArcLength, isMotionTrail, null);
        }

        public TrailInstance(int color, boolean isMirrored, boolean isLeftHand, long startTime, long lifetime, List<LayerState> layers, List<LayerState> thicknessLayers, WeaponTrailOverride trailOverride, Float thickness, HitType hitType) {
            this(color, isMirrored, isLeftHand, startTime, lifetime, layers, thicknessLayers, trailOverride, thickness, hitType, TrailUvMode.ARC_PROGRESS, 3.0f, false, null);
        }

        public TrailInstance(int color, boolean isMirrored, boolean isLeftHand, long startTime, long lifetime, List<LayerState> layers, List<LayerState> thicknessLayers, WeaponTrailOverride trailOverride, Float thickness) {
            this(color, isMirrored, isLeftHand, startTime, lifetime, layers, thicknessLayers, trailOverride, thickness, HitType.SLASH, TrailUvMode.ARC_PROGRESS, 3.0f, false, null);
        }
    }

    public static TrailInstance cloneLastTrail(int entityId, boolean isLeftHand) {
        String key = entityId + "_" + isLeftHand;
        List<TrailInstance> instances = entityTrails.get(key);
        if (instances == null || instances.isEmpty()) return null;
        
        for (int i = instances.size() - 1; i >= 0; i--) {
            TrailInstance inst = instances.get(i);
            if (inst.isLeftHand == isLeftHand) {
                TrailInstance clone = new TrailInstance(inst.color, inst.isMirrored, inst.isLeftHand, inst.startTime, inst.lifetime, new ArrayList<>(inst.layers), inst.thicknessLayers != null ? new ArrayList<>(inst.thicknessLayers) : new ArrayList<>(), inst.trailOverride, inst.thickness, inst.hitType, inst.uvMode, inst.expectedArcLength, inst.isMotionTrail, inst.colorProfile);
                clone.isCameraSpace = inst.isCameraSpace;
                clone.totalAccumulatedDistance = inst.totalAccumulatedDistance;
                for (TrailPoint p : inst.points) {
                    clone.points.addLast(new TrailPoint(new Vector3f(p.base()), new Vector3f(p.tip()), p.timestamp(), p.entityOrigin() != null ? new Vector3f(p.entityOrigin()) : null, p.entityYaw(), p.arcDistance(), p.alpha()));
                }
                return clone;
            }
        }
        return null;
    }

    public static class ImpactParticleInstance {
        public final Vector3f pos;
        public final Vector3f moveDir;
        public final float size;
        public final long startTime;
        public final LayerState layer;
        public final boolean isMirrored;
        public final boolean isLeftHand;
        public final ResourceLocation texture;
        public final int color;
        public final boolean screenAligned;

        public ImpactParticleInstance(Vector3f pos, Vector3f moveDir, float size, long startTime, LayerState layer, boolean isMirrored, boolean isLeftHand, ResourceLocation texture, int color) {
            this(pos, moveDir, size, startTime, layer, isMirrored, isLeftHand, texture, color, false);
        }

        public ImpactParticleInstance(Vector3f pos, Vector3f moveDir, float size, long startTime, LayerState layer, boolean isMirrored, boolean isLeftHand, ResourceLocation texture, int color, boolean screenAligned) {
            this.pos = pos;
            this.moveDir = moveDir;
            this.size = size;
            this.startTime = startTime;
            this.layer = layer;
            this.isMirrored = isMirrored;
            this.isLeftHand = isLeftHand;
            this.texture = texture;
            this.color = color;
            this.screenAligned = screenAligned;
        }
    }

    public static class SparkInstance {
        public final Vector3f pos;
        public final Vector3f vel;
        public final float initialLength;
        public final float width;
        public final float baseSkew;
        public final float topSkew;
        public final long startTime;
        public final long lifetime;
        public final float gravity;
        public final float damping;
        public final ResourceLocation texture;
        public final String blendMode;
        public final TrailColor color;
        public final int weaponColor;
        public final String easeMode;
        public long lastTime;

        public SparkInstance(
                Vector3f pos,
                Vector3f vel,
                float initialLength,
                float width,
                float baseSkew,
                float topSkew,
                long startTime,
                long lifetime,
                float gravity,
                float damping,
                ResourceLocation texture,
                String blendMode,
                TrailColor color,
                int weaponColor,
                String easeMode
        ) {
            this.pos = pos;
            this.vel = vel;
            this.initialLength = initialLength;
            this.width = width;
            this.baseSkew = baseSkew;
            this.topSkew = topSkew;
            this.startTime = startTime;
            this.lifetime = lifetime;
            this.gravity = gravity;
            this.damping = damping;
            this.texture = texture;
            this.blendMode = blendMode;
            this.color = color;
            this.weaponColor = weaponColor;
            this.easeMode = easeMode;
            this.lastTime = startTime;
        }
    }

    public static class ThrustTrailInstance {
        public final Vector3f base;
        public final Vector3f tip;
        public float radius;
        public final long startTime;
        public final long lifetime;
        public final List<LayerState> layers;
        public final int weaponColor;
        public final WeaponAnalyzerCache.BladeColorProfile colorProfile;
        public final boolean isLeftHand;
        public final WeaponTrailOverride trailOverride;
        public final int entityId;

        public ThrustTrailInstance(Vector3f base, Vector3f tip, float radius, long startTime, long lifetime, List<LayerState> layers, int weaponColor, boolean isLeftHand, WeaponTrailOverride trailOverride, int entityId, WeaponAnalyzerCache.BladeColorProfile colorProfile) {
            this.base = base;
            this.tip = tip;
            this.radius = radius;
            this.startTime = startTime;
            this.lifetime = lifetime;
            this.layers = layers;
            this.weaponColor = weaponColor;
            this.colorProfile = colorProfile != null ? colorProfile : WeaponAnalyzerCache.BladeColorProfile.single(weaponColor);
            this.isLeftHand = isLeftHand;
            this.trailOverride = trailOverride;
            this.entityId = entityId;
            this.isAttached = true;
        }

        public ThrustTrailInstance(Vector3f base, Vector3f tip, float radius, long startTime, long lifetime, List<LayerState> layers, int weaponColor, boolean isLeftHand, WeaponTrailOverride trailOverride, int entityId) {
            this(base, tip, radius, startTime, lifetime, layers, weaponColor, isLeftHand, trailOverride, entityId, null);
        }

        public boolean isAttached;
    }

    private static final List<ThrustTrailInstance> thrustTrails = new CopyOnWriteArrayList<>();

    public static void spawnThrustTrail(LivingEntity player, ItemStack attackItem, Vector3f base, Vector3f tip, float capsuleRadius, boolean isLeftHand, WeaponTrailOverride trailOverride) {
        if (trailOverride == null || trailOverride.base_trail == null) return;
        TrailDefinition def = getTrailDefinition(trailOverride.base_trail);
        if (def == null || def.getLayers() == null || def.getLayers().isEmpty()) return;

        int entityId = player != null ? player.getId() : -1;
        long now = Util.getMillis();

        for (ThrustTrailInstance existing : thrustTrails) {
            if (existing.entityId == entityId && (now - existing.startTime) < 250) {
                return;
            }
        }

        List<LayerState> layerStates = new ArrayList<>();
        int variantIndex = player != null ? player.getRandom().nextInt(10000) : (int) (Math.random() * 10000);

        for (TrailLayer baseLayer : def.getLayers()) {
            TrailLayer layer = baseLayer.resolveVariant(player, attackItem);
            if (layer == null) continue;

            ResourceLocation tex = TrailRenderingHelper.resolveSynchronizedTexture(layer.getTextures(), variantIndex, TRAIL_TEXTURE);

            TrailColor layerColor = layer.getColor();
            if (trailOverride.color != null) layerColor = trailOverride.color;

            float duration = layer.getDurationMultiplier();
            if (trailOverride.duration != null) duration *= trailOverride.duration;

            float layerScaleX = layer.getScaleMultiplierX();
            float layerScaleZ = layer.getScaleMultiplierZ();
            if (trailOverride.scale != null) {
                layerScaleX = trailOverride.scale;
                layerScaleZ = trailOverride.scale;
            }

            float opacity = layer.getOpacity();

            if (trailOverride.layerOverrides != null && trailOverride.layerOverrides.containsKey(layer.getId())) {
                var lOverride = trailOverride.layerOverrides.get(layer.getId());
                if (lOverride.duration != null) duration *= lOverride.duration;
                if (lOverride.color != null) layerColor = lOverride.color;
                if (lOverride.scale != null) {
                    layerScaleX = lOverride.scale;
                    layerScaleZ = lOverride.scale;
                }
                if (lOverride.opacity != null) opacity = lOverride.opacity;
            }

            if (opacity <= 0.01f) continue;

            LayerState state = new LayerState(tex, layer.getBlendMode(), layerColor, layer.getEaseMode(), duration, opacity, layerScaleX, layerScaleZ, layer.getParticles(), layer.getAnimation(), layer.getAirResistance());
            layerStates.add(state);
        }

        if (layerStates.isEmpty()) return;

        int weaponColor = 0xFFFFFF;
        WeaponAnalyzerCache.BladeColorProfile colorProfile = null;
        if (attackItem != null && !attackItem.isEmpty()) {
            WeaponAnalyzerCache.WeaponAnalysis analysis = WeaponAnalyzerCache.getAnalysis(attackItem);
            weaponColor = analysis.color;
            colorProfile = analysis.colorProfile;
        }
        long lifetime = 300L;
        if (trailOverride.duration != null && trailOverride.duration > 0) {
            lifetime = (long) (lifetime * trailOverride.duration);
        }

        thrustTrails.add(new ThrustTrailInstance(new Vector3f(base), new Vector3f(tip), capsuleRadius, now, lifetime, layerStates, weaponColor, isLeftHand, trailOverride, entityId, colorProfile));
    }

    public static void updateThrustTrail(int entityId, Vector3f newBase, Vector3f newTip, float newRadius, boolean isLeftHand) {
        for (ThrustTrailInstance inst : thrustTrails) {
            if (inst.entityId == entityId && inst.isLeftHand == isLeftHand && inst.isAttached) {
                inst.base.set(newBase);
                inst.tip.set(newTip);
                inst.radius = newRadius;
            }
        }
    }

    public static void detachThrustTrails(int entityId) {
        for (ThrustTrailInstance inst : thrustTrails) {
            if (inst.entityId == entityId) {
                inst.isAttached = false;
            }
        }
    }

    /**
     * Retrieves the most recent active thrust trail instance for the given entity.
     *
     * @param entityId The ID of the attacking entity.
     * @param isLeftHand Whether the offhand weapon was used.
     * @return The active {@link ThrustTrailInstance}, or null if none is active.
     */
    public static ThrustTrailInstance getActiveThrustTrail(int entityId, boolean isLeftHand) {
        long now = Util.getMillis();
        for (int i = thrustTrails.size() - 1; i >= 0; i--) {
            ThrustTrailInstance inst = thrustTrails.get(i);
            if (inst.entityId == entityId && inst.isLeftHand == isLeftHand && (now - inst.startTime) < (inst.lifetime * 2L)) {
                return inst;
            }
        }
        return null;
    }

    public static void spawnImpactParticle(LivingEntity player, ItemStack attackItem, Vector3f exactHitPos, Vector3f moveDir, float weaponLength, int weaponColor, boolean isMirrored, boolean isLeftHand, WeaponTrailOverride trailOverride) {
        if (trailOverride == null || trailOverride.base_trail == null) return;
        TrailDefinition def = getTrailDefinition(trailOverride.base_trail);
        if (def != null && !def.getImpactParticles().isEmpty()) {
            int variantIndex = player != null ? player.getRandom().nextInt(10000) : (int) (Math.random() * 10000);
            for (TrailLayer baseLayer : def.getImpactParticles()) {
                TrailLayer impactLayer = baseLayer.resolveVariant(player, attackItem);
                if (impactLayer == null) continue;

                ResourceLocation tex = TrailRenderingHelper.resolveSynchronizedTexture(impactLayer.getTextures(), variantIndex, TRAIL_TEXTURE);

                TrailColor layerColor = impactLayer.getColor();
                if (trailOverride.color != null) layerColor = trailOverride.color;

                float duration = impactLayer.getDurationMultiplier();
                if (trailOverride.duration != null) duration *= trailOverride.duration;

                float layerScaleX = impactLayer.getScaleMultiplierX();
                float layerScaleZ = impactLayer.getScaleMultiplierZ();
                if (trailOverride.scale != null) {
                    layerScaleX *= trailOverride.scale;
                    layerScaleZ *= trailOverride.scale;
                }

                float opacity = impactLayer.getOpacity();

                if (trailOverride.layerOverrides != null && trailOverride.layerOverrides.containsKey(impactLayer.getId())) {
                    var lOverride = trailOverride.layerOverrides.get(impactLayer.getId());
                    if (lOverride.duration != null) duration *= lOverride.duration;
                    if (lOverride.color != null) layerColor = lOverride.color;
                    if (lOverride.scale != null) {
                        layerScaleX *= lOverride.scale;
                        layerScaleZ *= lOverride.scale;
                    }
                    if (lOverride.opacity != null) opacity = lOverride.opacity;
                }

                LayerState state = new LayerState(tex, impactLayer.getBlendMode(), layerColor, impactLayer.getEaseMode(), duration, opacity, layerScaleX, layerScaleZ, impactLayer.getParticles(), impactLayer.getAnimation(), impactLayer.getAirResistance(), impactLayer.getSparks());
                impactParticles.add(new ImpactParticleInstance(exactHitPos, moveDir, weaponLength, Util.getMillis(), state, isMirrored, isLeftHand, tex, weaponColor));

                if (impactLayer.getSparks() != null) {
                    spawnSparks(impactLayer.getSparks(), player, exactHitPos, moveDir, weaponColor);
                }

                if (impactLayer.getParticles() != null) {
                    int particlesToSpawn = (int) impactLayer.getParticles().density;
                    float remainderChance = impactLayer.getParticles().density - particlesToSpawn;
                    if (player != null && player.getRandom().nextFloat() < remainderChance) {
                        particlesToSpawn++;
                    }
                    if (particlesToSpawn > 0) {
                        LayerState pState = new LayerState(impactLayer.getParticles().texture, impactLayer.getParticles().blendMode, impactLayer.getParticles().color, impactLayer.getParticles().easeMode, impactLayer.getParticles().durationMultiplier, impactLayer.getParticles().opacity, impactLayer.getParticles().scaleMultiplier, null, impactLayer.getParticles().getAnimation());
                        long now = Util.getMillis();
                        for (int i = 0; i < particlesToSpawn; i++) {
                            Vector3f dir = new Vector3f((player != null ? player.getRandom().nextFloat() : (float) Math.random()) - 0.5f,
                                    (player != null ? player.getRandom().nextFloat() : (float) Math.random()) - 0.5f,
                                    (player != null ? player.getRandom().nextFloat() : (float) Math.random()) - 0.5f).normalize().mul(0.1f);
                            impactParticles.add(new ImpactParticleInstance(exactHitPos, dir, weaponLength * 0.5f, now, pState, isMirrored, isLeftHand, pState.texture(), weaponColor));
                        }
                    }
                }
            }
        }
    }

    /**
     * Spawns a parry impact particle at the designated contact position on the weapon.
     *
     * @param player The entity executing the parry.
     * @param weapon The weapon used to parry.
     * @param exactHitPos The 3D world position of the impact.
     * @param moveDir The direction vector of the parry or view.
     * @param size Base particle size scale.
     * @param weaponColor Color tint extracted from weapon texture.
     * @param isMirrored Whether the particle should be horizontally flipped.
     * @param isLeftHand Whether the offhand weapon was used.
     * @param trailOverride Active weapon trail override descriptor.
     */
    public static void spawnParryParticle(LivingEntity player, ItemStack weapon, Vector3f exactHitPos, Vector3f moveDir, float size, int weaponColor, boolean isMirrored, boolean isLeftHand, WeaponTrailOverride trailOverride) {
        if (trailOverride == null || trailOverride.base_trail == null) return;
        TrailDefinition def = getTrailDefinition(trailOverride.base_trail);
        if (def == null || def.getParryParticles().isEmpty()) {
            def = getTrailDefinition(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "trail_parry"));
            if (def == null || def.getParryParticles().isEmpty()) {
                def = getTrailDefinition(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "trail_slash"));
            }
        }
        if (def != null && !def.getParryParticles().isEmpty()) {
            int variantIndex = player != null ? player.getRandom().nextInt(10000) : (int) (Math.random() * 10000);
            for (TrailLayer baseLayer : def.getParryParticles()) {
                TrailLayer parryLayer = baseLayer.resolveVariant(player, weapon);
                if (parryLayer == null) continue;

                ResourceLocation tex = TrailRenderingHelper.resolveSynchronizedTexture(parryLayer.getTextures(), variantIndex, TRAIL_TEXTURE);

                TrailColor layerColor = parryLayer.getColor();
                if (trailOverride.color != null) layerColor = trailOverride.color;

                float duration = parryLayer.getDurationMultiplier();
                if (trailOverride.duration != null) duration *= trailOverride.duration;

                float layerScaleX = parryLayer.getScaleMultiplierX();
                float layerScaleZ = parryLayer.getScaleMultiplierZ();
                if (trailOverride.scale != null) {
                    layerScaleX *= trailOverride.scale;
                    layerScaleZ *= trailOverride.scale;
                }

                float opacity = parryLayer.getOpacity();

                if (trailOverride.layerOverrides != null && trailOverride.layerOverrides.containsKey(parryLayer.getId())) {
                    var lOverride = trailOverride.layerOverrides.get(parryLayer.getId());
                    if (lOverride.duration != null) duration *= lOverride.duration;
                    if (lOverride.color != null) layerColor = lOverride.color;
                    if (lOverride.scale != null) {
                        layerScaleX *= lOverride.scale;
                        layerScaleZ *= lOverride.scale;
                    }
                    if (lOverride.opacity != null) opacity = lOverride.opacity;
                }

                LayerState state = new LayerState(tex, parryLayer.getBlendMode(), layerColor, parryLayer.getEaseMode(), duration, opacity, layerScaleX, layerScaleZ, parryLayer.getParticles(), parryLayer.getAnimation(), parryLayer.getAirResistance(), parryLayer.getSparks());
                impactParticles.add(new ImpactParticleInstance(exactHitPos, moveDir, size, Util.getMillis(), state, isMirrored, isLeftHand, tex, weaponColor, true));

                if (parryLayer.getSparks() != null) {
                    spawnSparks(parryLayer.getSparks(), player, exactHitPos, moveDir, weaponColor);
                }

                if (parryLayer.getParticles() != null) {
                    int particlesToSpawn = (int) parryLayer.getParticles().density;
                    float remainderChance = parryLayer.getParticles().density - particlesToSpawn;
                    if (player != null && player.getRandom().nextFloat() < remainderChance) {
                        particlesToSpawn++;
                    }
                    if (particlesToSpawn > 0) {
                        LayerState pState = new LayerState(parryLayer.getParticles().texture, parryLayer.getParticles().blendMode, parryLayer.getParticles().color, parryLayer.getParticles().easeMode, parryLayer.getParticles().durationMultiplier, parryLayer.getParticles().opacity, parryLayer.getParticles().scaleMultiplier, null, parryLayer.getParticles().getAnimation());
                        long now = Util.getMillis();
                        for (int i = 0; i < particlesToSpawn; i++) {
                            Vector3f dir = new Vector3f((player != null ? player.getRandom().nextFloat() : (float) Math.random()) - 0.5f,
                                    (player != null ? player.getRandom().nextFloat() : (float) Math.random()) - 0.5f,
                                    (player != null ? player.getRandom().nextFloat() : (float) Math.random()) - 0.5f).normalize().mul(0.1f);
                            impactParticles.add(new ImpactParticleInstance(exactHitPos, dir, size * 0.5f, now, pState, isMirrored, isLeftHand, pState.texture(), weaponColor));
                        }
                    }
                }
            }
        }
    }

    /**
     * Spawns physics-based directional sparks at the specified position.
     *
     * @param config The spark emitter configuration.
     * @param entity The living entity source, or null.
     * @param origin World position where sparks spawn.
     * @param baseDir Base eject direction vector.
     * @param weaponColor Weapon RGB color for tinting.
     */
    public static void spawnSparks(TrailSparkConfig config, LivingEntity entity, Vector3f origin, Vector3f baseDir, int weaponColor) {
        if (config == null || config.count <= 0) return;
        RandomSource rnd = entity != null ? entity.getRandom() : RandomSource.create();
        long now = Util.getMillis();

        for (int i = 0; i < config.count; i++) {
            Vector3f dir;
            if (baseDir != null && baseDir.lengthSquared() > 0.0001f) {
                dir = new Vector3f(baseDir).normalize();
                float rx = (rnd.nextFloat() - 0.5f) * config.spread * 2.0f;
                float ry = (rnd.nextFloat() - 0.5f) * config.spread * 2.0f;
                float rz = (rnd.nextFloat() - 0.5f) * config.spread * 2.0f;
                dir.add(rx, ry, rz);
                if (dir.lengthSquared() < 0.0001f) {
                    dir.set(0, 1, 0);
                } else {
                    dir.normalize();
                }
            } else {
                float rx = rnd.nextFloat() - 0.5f;
                float ry = rnd.nextFloat() - 0.5f;
                float rz = rnd.nextFloat() - 0.5f;
                dir = new Vector3f(rx, ry, rz);
                if (dir.lengthSquared() < 0.0001f) {
                    dir.set(0, 1, 0);
                } else {
                    dir.normalize();
                }
            }

            float speed = config.speed * (0.7f + rnd.nextFloat() * 0.6f);
            Vector3f vel = new Vector3f(dir).mul(speed);

            float len = config.minLength + rnd.nextFloat() * Math.max(0.001f, config.maxLength - config.minLength);
            float wid = config.minWidth + rnd.nextFloat() * Math.max(0.001f, config.maxWidth - config.minWidth);
            long life = config.minLifetimeMs + (long) (rnd.nextFloat() * Math.max(1, config.maxLifetimeMs - config.minLifetimeMs));

            float baseSkew = (rnd.nextFloat() - 0.5f) * 0.5f;
            float topSkew = (rnd.nextFloat() - 0.5f) * 0.5f;

            sparkInstances.add(new SparkInstance(
                    new Vector3f(origin),
                    vel,
                    len,
                    wid,
                    baseSkew,
                    topSkew,
                    now,
                    life,
                    config.gravity,
                    config.damping,
                    config.texture,
                    config.blendMode,
                    config.color,
                    weaponColor,
                    config.easeMode
            ));
        }
    }

    // --- Surface Trail Particle ---

    public static class SurfaceTrailSegment {
        public final Vector3f p1;
        public final Vector3f p2;
        public final Vector3f faceNormal;
        public final float v1;
        public final float v2;
        public final int color;

        public SurfaceTrailSegment(Vector3f p1, Vector3f p2, Vector3f faceNormal, float v1, float v2, int color) {
            this.p1 = p1;
            this.p2 = p2;
            this.faceNormal = faceNormal;
            this.v1 = v1;
            this.v2 = v2;
            this.color = color;
        }
        
        // Constructor without V mapping (used by BladeTracker, TrailSystem assigns V)
        public SurfaceTrailSegment(Vector3f p1, Vector3f p2, Vector3f faceNormal, int color) {
            this(p1, p2, faceNormal, 0, 0, color);
        }
    }

    public static class SurfaceTrailInstance {
        public final List<SurfaceTrailSegment> segments = new CopyOnWriteArrayList<>();
        public final float sliceThickness;
        public long sealTime = -1; // -1 means active (being drawn). > 0 means it's fading out.
        public final LayerState layer;
        public final ResourceLocation texture;
        public final int color;
        public float currentV = 0.0f;

        public SurfaceTrailInstance(float sliceThickness, LayerState layer, ResourceLocation texture, int color) {
            this.sliceThickness = sliceThickness;
            this.layer = layer;
            this.texture = texture;
            this.color = color;
        }
    }

    private static final List<SurfaceTrailInstance> surfaceTrailInstances = new CopyOnWriteArrayList<>();
    private static final List<SurfaceTrailInstance> activeSurfaceTrails = new CopyOnWriteArrayList<>();

    /**
     * Appends segments to the current surface trail.
     * If there is no active trail, a new one is created.
     */
    public static void appendSurfaceTrailSegments(LivingEntity player, ItemStack attackItem, List<SurfaceTrailSegment> newSegments, float sliceThickness, WeaponTrailOverride trailOverride) {
        if (trailOverride == null || trailOverride.base_trail == null || newSegments.isEmpty()) return;

        if (activeSurfaceTrails.isEmpty() || activeSurfaceTrails.get(0).sealTime != -1) {
            activeSurfaceTrails.clear();
            TrailDefinition def = getTrailDefinition(trailOverride.base_trail);
            if (def == null || def.getTerrainSliceParticles().isEmpty()) return;

            int variantIndex = player != null ? player.getRandom().nextInt(10000) : (int) (Math.random() * 10000);
            for (TrailLayer baseSliceLayer : def.getTerrainSliceParticles()) {
                TrailLayer sliceLayer = baseSliceLayer.resolveVariant(player, attackItem);
                if (sliceLayer == null) continue;

                // Apply overrides
                float duration = sliceLayer.getDurationMultiplier();
                if (trailOverride.duration != null) duration *= trailOverride.duration;

                TrailColor layerColor = sliceLayer.getColor();
                if (trailOverride.color != null) layerColor = trailOverride.color;

                float scale = sliceLayer.getScaleMultiplier();
                if (trailOverride.scale != null) scale *= trailOverride.scale;

                float opacity = sliceLayer.getOpacity();

                if (trailOverride.layerOverrides != null && trailOverride.layerOverrides.containsKey(sliceLayer.getId())) {
                    var lOverride = trailOverride.layerOverrides.get(sliceLayer.getId());
                    if (lOverride.duration != null) duration *= lOverride.duration;
                    if (lOverride.color != null) layerColor = lOverride.color;
                    if (lOverride.scale != null) scale *= lOverride.scale;
                    if (lOverride.opacity != null) opacity = lOverride.opacity;
                }

                if (opacity <= 0.01f) continue;

                ResourceLocation tex = TrailRenderingHelper.resolveSynchronizedTexture(sliceLayer.getTextures(), variantIndex, TRAIL_TEXTURE);

                // Default to -1 if no color specified (meaning it will use block color)
                int baseColor = -1;
                if (layerColor != null && layerColor.getColors() != null && !layerColor.getColors().isEmpty() && layerColor.getColors().get(0) != -1) {
                    baseColor = layerColor.getColors().get(0);
                }

                LayerState state = new LayerState(tex, sliceLayer.getBlendMode(), layerColor != null ? layerColor : new TrailColor(List.of(0x000000), 0f, null, null, null), sliceLayer.getEaseMode(), duration, sliceLayer.getOpacity(), scale, sliceLayer.getParticles(), sliceLayer.getAnimation(), sliceLayer.getAirResistance());

                SurfaceTrailInstance trail = new SurfaceTrailInstance(sliceThickness, state, tex, baseColor);
                activeSurfaceTrails.add(trail);
                surfaceTrailInstances.add(trail);
            }
        }

        if (activeSurfaceTrails.isEmpty()) return;

        // Add segments and compute V mapping based on physical length
        for (SurfaceTrailSegment seg : newSegments) {
            float len = new Vector3f(seg.p2).sub(seg.p1).length();
            if (len < 0.001f) continue;

            for (SurfaceTrailInstance activeTrail : activeSurfaceTrails) {
                if (activeTrail.layer.particles() != null) {
                    float density = activeTrail.layer.particles().density;
                    int particlesToSpawn = (int) (len * density);
                    float remainderChance = (len * density) - particlesToSpawn;
                    if (player != null && player.getRandom().nextFloat() < remainderChance) {
                        particlesToSpawn++;
                    }

                    if (particlesToSpawn > 0) {
                        LayerState pState = new LayerState(activeTrail.layer.particles().texture, activeTrail.layer.particles().blendMode, activeTrail.layer.particles().color, activeTrail.layer.particles().easeMode, activeTrail.layer.particles().durationMultiplier, activeTrail.layer.particles().opacity, activeTrail.layer.particles().scaleMultiplier, null);
                        long now = Util.getMillis();
                        for (int i = 0; i < particlesToSpawn; i++) {
                            float t = (player != null) ? player.getRandom().nextFloat() : (float) Math.random();
                            Vector3f particlePos = new Vector3f(seg.p1).lerp(seg.p2, t);

                            Vector3f dir = new Vector3f((player != null ? player.getRandom().nextFloat() : (float) Math.random()) - 0.5f,
                                    (player != null ? player.getRandom().nextFloat() : (float) Math.random()) - 0.5f,
                                    (player != null ? player.getRandom().nextFloat() : (float) Math.random()) - 0.5f).normalize().mul(0.1f);

                            impactParticles.add(new ImpactParticleInstance(particlePos, dir, 1.0f, now, pState, false, false, pState.texture(), activeTrail.color));
                        }
                    }
                }

                float vStart = activeTrail.currentV;
                float vEnd = activeTrail.currentV + len; // Assuming 1 block length = 1 texture repeat

                activeTrail.segments.add(new SurfaceTrailSegment(seg.p1, seg.p2, seg.faceNormal, vStart, vEnd, seg.color));
                activeTrail.currentV = vEnd;
            }
        }
    }

    /**
     * Seals the active surface trail so it starts fading out all at once.
     */
    public static void sealSurfaceTrail() {
        for (SurfaceTrailInstance trail : activeSurfaceTrails) {
            if (trail.sealTime == -1) {
                trail.sealTime = Util.getMillis();
            }
        }
        activeSurfaceTrails.clear();
    }

    /**
     * Clears the current surface trail immediately without fading.
     */
    public static void clearSurfaceTrail() {
        surfaceTrailInstances.removeAll(activeSurfaceTrails);
        activeSurfaceTrails.clear();
    }

    /**
     * Seals all active trail instances for a given entity.
     * Sealed trails continue to render and fade out, but no new points are added.
     * This ensures each attack window produces its own independent trail.
     */
    public static void sealCurrentTrails(int entityId) {
        for (var entry : entityTrails.entrySet()) {
            if (entry.getKey().startsWith(entityId + "_")) {
                for (TrailInstance inst : entry.getValue()) {
                    inst.sealed = true;
                }
            }
        }
    }

    /**
     * Seals all active trails for a specific entity hand, allowing existing ribbon segments
     * to naturally fade out without receiving further points.
     *
     * @param entityId ID of the entity.
     * @param isLeftHand Whether the hand is offhand.
     */
    public static void sealCurrentTrails(int entityId, boolean isLeftHand) {
        String key = entityId + "_" + isLeftHand;
        List<TrailInstance> list = entityTrails.get(key);
        if (list != null) {
            for (TrailInstance inst : list) {
                inst.sealed = true;
            }
        }
    }

    /**
     * Builds layer states for a given trail definition and override.
     *
     * @param def The trail definition.
     * @param trailOverride The weapon trail override.
     * @param living The living entity wielding the weapon.
     * @param attackItem The weapon item stack.
     * @param isLeftHand Whether the offhand weapon was used.
     * @param isThickness Whether to extract thickness layers instead of main ribbon layers.
     * @return List of constructed layer states.
     */
    public static List<LayerState> buildLayerStates(
            TrailDefinition def,
            WeaponTrailOverride trailOverride,
            LivingEntity living,
            ItemStack attackItem,
            boolean isLeftHand,
            boolean isThickness
    ) {
        List<LayerState> states = new ArrayList<>();
        if (def == null || trailOverride == null) return states;

        List<TrailLayer> layers = isThickness ? def.getThicknessLayers() : def.getLayers();
        if (layers == null || layers.isEmpty()) return states;

        boolean isLocalFp = (living != null && living == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson());
        int variantIndex = living != null ? living.getRandom().nextInt(10000) : (int) (Math.random() * 10000);
        for (TrailLayer baseLayer : layers) {
            ItemStack resolvedItem = attackItem;
            if (resolvedItem == null && living != null) {
                boolean isMainHand = (living.getMainArm() == HumanoidArm.LEFT) == isLeftHand;
                resolvedItem = isMainHand ? living.getMainHandItem() : living.getOffhandItem();
            }

            TrailLayer layer = baseLayer.resolveVariant(living, resolvedItem, isLocalFp);
            if (layer == null) continue;

            ResourceLocation tex = TrailRenderingHelper.resolveSynchronizedTexture(layer.getTextures(), variantIndex, TRAIL_TEXTURE);

            TrailColor layerColor = layer.getColor();
            if (trailOverride.color != null) layerColor = trailOverride.color;

            float duration = layer.getDurationMultiplier();
            if (trailOverride.duration != null) duration *= trailOverride.duration;

            float layerScale = layer.getScaleMultiplier();
            if (trailOverride.scale != null) layerScale = trailOverride.scale;

            float opacity = layer.getOpacity();

            if (trailOverride.layerOverrides != null && trailOverride.layerOverrides.containsKey(layer.getId())) {
                var lOverride = trailOverride.layerOverrides.get(layer.getId());
                if (lOverride.duration != null) duration *= lOverride.duration;
                if (lOverride.color != null) layerColor = lOverride.color;
                if (lOverride.scale != null) layerScale = lOverride.scale;
                if (lOverride.opacity != null) opacity = lOverride.opacity;
            }

            if (opacity <= 0.01f) continue;

            LayerState state = new LayerState(tex, layer.getBlendMode(), layerColor, layer.getEaseMode(), duration, opacity, layerScale, layerScale, layer.getParticles(), layer.getAnimation(), layer.getAirResistance(), layer.getSparks(), layer.getDistortion());
            states.add(0, state);
        }
        return states;
    }

    /**
     * Spawns a high-speed combat flurry trail arc for an afterimage ghost.
     * Starts from the ghost's spatial state and genuine weapon geometry, applying
     * a subtle cosmetic angular and positional variance to prevent z-fighting while
     * perfectly tracking the natural movement of the weapon.
     *
     * @param player The attacking player.
     * @param ghostPos The world-space origin of the ghost afterimage.
     * @param ghostYaw The horizontal yaw rotation of the ghost.
     * @param ghostPitch The vertical pitch rotation of the ghost.
     * @param weapon The weapon item stack.
     * @param isLeftHand Whether the attack was performed with the offhand.
     * @param ghostIndex The sequential index of this flurry ghost (0, 1, 2) to vary angles.
     * @param intensity The flurry intensity (0.0 to 1.0).
     * @return The generated TrailInstance, or null if requirements are not met.
     */
    public static TrailInstance spawnFlurryTrailArc(
            Player player,
            Vec3 ghostPos,
            float ghostYaw,
            float ghostPitch,
            ItemStack weapon,
            boolean isLeftHand,
            int ghostIndex,
            float intensity
    ) {
        if (player == null || weapon == null || weapon.isEmpty()) {
            return null;
        }

        WeaponTrailOverride trailOverride = BladeTracker.getCachedTrailParticle();
        if (trailOverride == null) {
            var override = ItemHelper.resolveScriptStats(weapon);
            if (override != null && override.moveset != null) {
                var currentStep = PlayerHelper.lastComboStep(player);
                if (currentStep != null) {
                    trailOverride = currentStep.trailParticle;
                }
            }
        }
        if (trailOverride == null || trailOverride.base_trail == null) {
            return null;
        }

        TrailDefinition def = getTrailDefinition(trailOverride.base_trail);
        if (def == null) {
            return null;
        }

        List<LayerState> layerStates = buildLayerStates(def, trailOverride, player, weapon, isLeftHand, false);
        List<LayerState> thicknessLayerStates = buildLayerStates(def, trailOverride, player, weapon, isLeftHand, true);
        if (layerStates.isEmpty()) {
            return null;
        }

        var analysis = WeaponAnalyzerCache.getAnalysis(weapon);
        int weaponColor = analysis.color;
        float weaponLength = analysis.modelLength * analysis.modelScale;
        if (weaponLength <= 0.2f) weaponLength = 1.0f;

        var scriptOverride = ItemHelper.resolveScriptStats(weapon);
        WeaponHitboxData hitboxData = (scriptOverride != null) ? scriptOverride.hitboxData : null;
        Float thickness = hitboxData != null ? hitboxData.getTrailThickness() : null;

        HitType hitType = BladeTracker.getCurrentAttackShape();
        if (hitType == null || hitType == HitType.NONE) hitType = HitType.SLASH;

        long now = Util.getMillis();
        long lifetimeMs = (long) (320L + (intensity * 80L));

        float baseDist = 0.35f;
        float tipDist = baseDist + weaponLength;
        TrailUvMode uvMode = def.getUvMode() != null ? def.getUvMode() : TrailUvMode.ARC_PROGRESS;

        TrailInstance trailInstance = new TrailInstance(
                weaponColor,
                false,
                isLeftHand,
                now,
                lifetimeMs,
                layerStates,
                thicknessLayerStates,
                trailOverride,
                thickness,
                hitType,
                uvMode,
                3.0f
        );

        Vector3f pivot = new Vector3f((float) ghostPos.x, (float) ghostPos.y + player.getEyeHeight() * 0.70f, (float) ghostPos.z);
        Vector3f entityOrigin = new Vector3f((float) ghostPos.x, (float) ghostPos.y, (float) ghostPos.z);

        float yawRad = (float) Math.toRadians(ghostYaw);
        float pitchRad = (float) Math.toRadians(ghostPitch);

        Vector3f forward = new Vector3f(
                -Mth.sin(yawRad) * Mth.cos(pitchRad),
                -Mth.sin(pitchRad),
                Mth.cos(yawRad) * Mth.cos(pitchRad)
        ).normalize();

        Vector3f right = new Vector3f(forward).cross(new Vector3f(0, 1, 0)).normalize();
        if (right.lengthSquared() < 0.001f) {
            right.set(1, 0, 0);
        }
        Vector3f localUp = new Vector3f(right).cross(forward).normalize();

        BladeTracker.SwingDirection dir = BladeTracker.getCurrentSwingDirection();
        boolean mirror = (dir == BladeTracker.SwingDirection.LEFT);
        if (isLeftHand) {
            mirror = !mirror;
        }

        // Natural slash diagonal slant (12 degrees) plus subtle cosmetic pattern offset to prevent z-fighting
        float baseTilt = 12.0f;
        float tiltOffset;
        switch (ghostIndex % 3) {
            case 0 -> tiltOffset = 3.5f;
            case 1 -> tiltOffset = -3.5f;
            default -> tiltOffset = 1.0f;
        }
        float tiltDeg = baseTilt + tiltOffset;
        float tiltRad = (float) Math.toRadians(tiltDeg);

        Vector3f sweepX = new Vector3f(right).mul(Mth.cos(tiltRad)).add(new Vector3f(localUp).mul(Mth.sin(tiltRad)));
        Vector3f sweepY = new Vector3f(localUp).mul(Mth.cos(tiltRad)).sub(new Vector3f(right).mul(Mth.sin(tiltRad)));

        float arcAngleRad = (float) Math.toRadians(120.0f);
        int pointCount = 16;

        Vector3f[] bases = new Vector3f[pointCount];
        Vector3f[] tips = new Vector3f[pointCount];
        float[] dists = new float[pointCount];
        float totalDist = 0.0f;

        for (int i = 0; i < pointCount; i++) {
            float t = (float) i / (pointCount - 1);
            float angle = (t - 0.5f) * arcAngleRad * (mirror ? -1.0f : 1.0f);

            Vector3f rayDir = new Vector3f(forward).mul(Mth.cos(angle))
                    .add(new Vector3f(sweepX).mul(Mth.sin(angle)))
                    .add(new Vector3f(sweepY).mul((t - 0.5f) * 0.25f))
                    .normalize();

            bases[i] = new Vector3f(pivot).add(new Vector3f(rayDir).mul(baseDist));
            tips[i] = new Vector3f(pivot).add(new Vector3f(rayDir).mul(tipDist));

            if (i > 0) {
                totalDist += tips[i - 1].distance(tips[i]);
            }
            dists[i] = totalDist;
        }

        // Insert points into deque so newest/leading edge is at index 0
        for (int i = 0; i < pointCount; i++) {
            trailInstance.points.addFirst(new TrailPoint(bases[i], tips[i], now, entityOrigin, ghostYaw, dists[i]));
        }

        trailInstance.totalAccumulatedDistance = totalDist;
        trailInstance.expectedArcLength = Math.max(3.0f, totalDist);

        String key = player.getId() + "_flurry_" + System.nanoTime();
        entityTrails.computeIfAbsent(key, k -> new ArrayList<>()).add(trailInstance);

        return trailInstance;
    }

    /**
     * Backward-compatible overload defaulting to current player spatial state.
     */
    public static TrailInstance spawnFlurryTrailArc(Player player, ItemStack weapon, boolean isLeftHand, int ghostIndex, float intensity) {
        return spawnFlurryTrailArc(player, player.position(), player.getYRot(), player.getXRot(), weapon, isLeftHand, ghostIndex, intensity);
    }

    /**
     * Records a weapon trail segment between the blade base and tip in world space.
     * Positions are tracked relative to the entity origin so that dashing, walking,
     * or camera movements interpolate smoothly without jitter in both 1st and 3rd person.
     *
     * @param entityId ID of the entity swinging the weapon.
     * @param baseWorldPos Blade base position in world space.
     * @param tipWorldPos Blade tip position in world space.
     * @param weaponColor Hexadecimal tint color for the weapon trail.
     * @param isMirrored Whether the animation or texture orientation is mirrored.
     * @param isLeftHand Whether the weapon is held in the offhand.
     * @param lifetimeMs Trail lifespan duration in milliseconds.
     * @param trailOverride Visual configuration and particle override.
     * @param thickness Ribbon thickness in blocks, or null for default 2D flat ribbon.
     */
    public static void recordPoint(int entityId, Vector3f baseWorldPos, Vector3f tipWorldPos, int weaponColor, boolean isMirrored, boolean isLeftHand, long lifetimeMs, WeaponTrailOverride trailOverride, Float thickness) {
        recordPoint(entityId, baseWorldPos, tipWorldPos, weaponColor, isMirrored, isLeftHand, lifetimeMs, trailOverride, thickness, HitType.SLASH);
    }

    /**
     * Records a weapon trail segment between the blade base and tip in world space.
     * Positions are tracked relative to the entity origin so that dashing, walking,
     * or camera movements interpolate smoothly without jitter in both 1st and 3rd person.
     *
     * @param entityId ID of the entity swinging the weapon.
     * @param baseWorldPos Blade base position in world space.
     * @param tipWorldPos Blade tip position in world space.
     * @param weaponColor Hexadecimal tint color for the weapon trail.
     * @param isMirrored Whether the animation or texture orientation is mirrored.
     * @param isLeftHand Whether the weapon is held in the offhand.
     * @param lifetimeMs Trail lifespan duration in milliseconds.
     * @param trailOverride Visual configuration and particle override.
     * @param thickness Ribbon thickness in blocks, or null for default 2D flat ribbon.
     * @param hitType The attack classification (SLASH enables horizontal sweep expansion on yaw turn; others lock yaw).
     */
    public static void recordPoint(int entityId, Vector3f baseWorldPos, Vector3f tipWorldPos, int weaponColor, boolean isMirrored, boolean isLeftHand, long lifetimeMs, WeaponTrailOverride trailOverride, Float thickness, HitType hitType) {
        recordPoint(entityId, baseWorldPos, tipWorldPos, weaponColor, isMirrored, isLeftHand, lifetimeMs, trailOverride, thickness, hitType, false);
    }

    /**
     * Records a weapon trail segment between the blade base and tip, with optional camera-space locking.
     */
    public static void recordPoint(int entityId, Vector3f baseWorldPos, Vector3f tipWorldPos, int weaponColor, boolean isMirrored, boolean isLeftHand, long lifetimeMs, WeaponTrailOverride trailOverride, Float thickness, HitType hitType, boolean isCameraSpace) {
        recordPoint(entityId, baseWorldPos, tipWorldPos, weaponColor, isMirrored, isLeftHand, lifetimeMs, trailOverride, thickness, hitType, isCameraSpace, null);
    }

    /**
     * Records a weapon trail segment between the blade base and tip, with color profile and optional camera-space locking.
     */
    public static void recordPoint(int entityId, Vector3f baseWorldPos, Vector3f tipWorldPos, int weaponColor, boolean isMirrored, boolean isLeftHand, long lifetimeMs, WeaponTrailOverride trailOverride, Float thickness, HitType hitType, boolean isCameraSpace, WeaponAnalyzerCache.BladeColorProfile colorProfile) {
        recordGenericPoint(entityId, baseWorldPos, tipWorldPos, weaponColor, isMirrored, isLeftHand, lifetimeMs, trailOverride, thickness, hitType, null, 0.0f, -1.0f, null, null, 1.0f, false, isCameraSpace, colorProfile);
    }

    /**
     * Records a weapon trail segment between the blade base and tip in world space with explicit entity transform.
     * Positions are tracked relative to the entity origin so that dashing, walking,
     * or camera movements interpolate smoothly without jitter in both 1st and 3rd person.
     *
     * @param entityId ID of the entity swinging the weapon.
     * @param baseWorldPos Blade base position in world space.
     * @param tipWorldPos Blade tip position in world space.
     * @param weaponColor Hexadecimal tint color for the weapon trail.
     * @param isMirrored Whether the animation or texture orientation is mirrored.
     * @param isLeftHand Whether the weapon is held in the offhand.
     * @param lifetimeMs Trail lifespan duration in milliseconds.
     * @param trailOverride Visual configuration and particle override.
     * @param thickness Ribbon thickness in blocks, or null for default 2D flat ribbon.
     * @param hitType The attack classification (SLASH enables horizontal sweep expansion on yaw turn; others lock yaw).
     * @param customOrigin Explicit entity world-space origin (e.g. for virtual flurry afterimage clones), or null to lookup.
     * @param customYaw Explicit entity yaw in degrees, or 0.0f to lookup.
     * @param customEyeHeight Explicit entity eye height for the rotation pivot, or -1.0f to lookup.
     */
    public static void recordPoint(
            int entityId,
            Vector3f baseWorldPos,
            Vector3f tipWorldPos,
            int weaponColor,
            boolean isMirrored,
            boolean isLeftHand,
            long lifetimeMs,
            WeaponTrailOverride trailOverride,
            Float thickness,
            HitType hitType,
            Vector3f customOrigin,
            float customYaw,
            float customEyeHeight
    ) {
        recordGenericPoint(
                entityId,
                baseWorldPos,
                tipWorldPos,
                weaponColor,
                isMirrored,
                isLeftHand,
                lifetimeMs,
                trailOverride,
                thickness,
                hitType,
                customOrigin,
                customYaw,
                customEyeHeight,
                null,
                null,
                1.0f
        );
    }

    /**
     * Records a generic weapon trail segment with customizable rotation pivot,
     * adaptive spin/linear interpolation blending, and dynamic point opacity.
     *
     * @param entityId ID of the entity swinging or flourishing the weapon.
     * @param baseWorldPos Blade base position in world space.
     * @param tipWorldPos Blade tip position in world space.
     * @param weaponColor Hexadecimal tint color for the weapon trail.
     * @param isMirrored Whether the animation or texture orientation is mirrored.
     * @param isLeftHand Whether the weapon is held in the offhand.
     * @param lifetimeMs Trail lifespan duration in milliseconds.
     * @param trailOverride Visual configuration and particle override.
     * @param thickness Ribbon thickness in blocks, or null for default 2D flat ribbon.
     * @param hitType The attack classification (SLASH enables horizontal sweep expansion on yaw turn; others lock yaw).
     * @param customOrigin Explicit entity world-space origin, or null to lookup.
     * @param customYaw Explicit entity yaw in degrees, or 0.0f to lookup.
     * @param customEyeHeight Explicit entity eye height for the rotation pivot, or -1.0f to lookup.
     * @param customPivot Explicit rotation pivot in entity-relative space, or null to use eye/center.
     * @param spinBlend Blend ratio between LERP (0.0) and SLERP (1.0), or null for standard 1.0 SLERP.
     * @param pointAlpha Opacity multiplier [0.0, 1.0] for velocity-driven motion trails.
     */
    public static void recordGenericPoint(
            int entityId,
            Vector3f baseWorldPos,
            Vector3f tipWorldPos,
            int weaponColor,
            boolean isMirrored,
            boolean isLeftHand,
            long lifetimeMs,
            WeaponTrailOverride trailOverride,
            Float thickness,
            HitType hitType,
            Vector3f customOrigin,
            float customYaw,
            float customEyeHeight,
            Vector3f customPivot,
            Float spinBlend,
            float pointAlpha
    ) {
        recordGenericPoint(entityId, baseWorldPos, tipWorldPos, weaponColor, isMirrored, isLeftHand, lifetimeMs, trailOverride, thickness, hitType, customOrigin, customYaw, customEyeHeight, customPivot, spinBlend, pointAlpha, false);
    }

    /**
     * Records a generic weapon trail segment with customizable rotation pivot,
     * adaptive spin/linear interpolation blending, dynamic point opacity, and motion trail separation.
     *
     * @param entityId ID of the entity swinging or flourishing the weapon.
     * @param baseWorldPos Blade base position in world space.
     * @param tipWorldPos Blade tip position in world space.
     * @param weaponColor Hexadecimal tint color for the weapon trail.
     * @param isMirrored Whether the animation or texture orientation is mirrored.
     * @param isLeftHand Whether the weapon is held in the offhand.
     * @param lifetimeMs Trail lifespan duration in milliseconds.
     * @param trailOverride Visual configuration and particle override.
     * @param thickness Ribbon thickness in blocks, or null for default 2D flat ribbon.
     * @param hitType The attack classification (SLASH enables horizontal sweep expansion on yaw turn; others lock yaw).
     * @param customOrigin Explicit entity world-space origin, or null to lookup.
     * @param customYaw Explicit entity yaw in degrees, or 0.0f to lookup.
     * @param customEyeHeight Explicit entity eye height for the rotation pivot, or -1.0f to lookup.
     * @param customPivot Explicit rotation pivot in entity-relative space, or null to use eye/center.
     * @param spinBlend Blend ratio between LERP (0.0) and SLERP (1.0), or null for standard 1.0 SLERP.
     * @param pointAlpha Opacity multiplier [0.0, 1.0] for velocity-driven motion trails.
     * @param isMotionTrail True if this trail represents a non-attack dynamic flourish/spin motion trail.
     */
    public static void recordGenericPoint(
            int entityId,
            Vector3f baseWorldPos,
            Vector3f tipWorldPos,
            int weaponColor,
            boolean isMirrored,
            boolean isLeftHand,
            long lifetimeMs,
            WeaponTrailOverride trailOverride,
            Float thickness,
            HitType hitType,
            Vector3f customOrigin,
            float customYaw,
            float customEyeHeight,
            Vector3f customPivot,
            Float spinBlend,
            float pointAlpha,
            boolean isMotionTrail
    ) {
        recordGenericPoint(entityId, baseWorldPos, tipWorldPos, weaponColor, isMirrored, isLeftHand, lifetimeMs, trailOverride, thickness, hitType, customOrigin, customYaw, customEyeHeight, customPivot, spinBlend, pointAlpha, isMotionTrail, false);
    }

    /**
     * Records a generic weapon trail segment with customizable rotation pivot,
     * adaptive spin/linear interpolation blending, dynamic point opacity, motion trail separation,
     * and optional camera-space locking.
     */
    public static void recordGenericPoint(
            int entityId,
            Vector3f baseWorldPos,
            Vector3f tipWorldPos,
            int weaponColor,
            boolean isMirrored,
            boolean isLeftHand,
            long lifetimeMs,
            WeaponTrailOverride trailOverride,
            Float thickness,
            HitType hitType,
            Vector3f customOrigin,
            float customYaw,
            float customEyeHeight,
            Vector3f customPivot,
            Float spinBlend,
            float pointAlpha,
            boolean isMotionTrail,
            boolean isCameraSpace
    ) {
        recordGenericPoint(entityId, baseWorldPos, tipWorldPos, weaponColor, isMirrored, isLeftHand, lifetimeMs, trailOverride, thickness, hitType, customOrigin, customYaw, customEyeHeight, customPivot, spinBlend, pointAlpha, isMotionTrail, isCameraSpace, null);
    }

    /**
     * Records a generic weapon trail segment with customizable rotation pivot,
     * adaptive spin/linear interpolation blending, dynamic point opacity, motion trail separation,
     * color profile, and optional camera-space locking.
     */
    public static void recordGenericPoint(
            int entityId,
            Vector3f baseWorldPos,
            Vector3f tipWorldPos,
            int weaponColor,
            boolean isMirrored,
            boolean isLeftHand,
            long lifetimeMs,
            WeaponTrailOverride trailOverride,
            Float thickness,
            HitType hitType,
            Vector3f customOrigin,
            float customYaw,
            float customEyeHeight,
            Vector3f customPivot,
            Float spinBlend,
            float pointAlpha,
            boolean isMotionTrail,
            boolean isCameraSpace,
            WeaponAnalyzerCache.BladeColorProfile colorProfile
    ) {
        String key = entityId + "_" + isLeftHand;
        int lastFrame = lastRecordFrame.getOrDefault(key, -1);
        if (lastFrame == currentRenderFrame) {
            return;
        }
        lastRecordFrame.put(key, currentRenderFrame);

        HitType resolvedHitType = hitType != null ? hitType : HitType.SLASH;

        // Defensive copies — prevents external mutation from corrupting stored trail points
        Vector3f baseCopy = new Vector3f(baseWorldPos);
        Vector3f tipCopy = new Vector3f(tipWorldPos);

        float scale = 1.0f;
        Minecraft mc = Minecraft.getInstance();
        LivingEntity living = null;
        if (trailOverride == null || trailOverride.base_trail == null) return;
        Vector3f entityOrigin = customOrigin != null ? new Vector3f(customOrigin) : new Vector3f(baseCopy);
        float entityYaw = customYaw;
        if (mc.level != null && entityId >= 0) {
            Entity entity = mc.level.getEntity(entityId);
            if (entity != null) {
                float partialTick = mc.getTimer() != null ? mc.getTimer().getGameTimeDeltaPartialTick(true) : 1.0f;
                entityOrigin = isCameraSpace ? new Vector3f(0.0f, 0.0f, 0.0f) : TrailRenderingHelper.getSmoothEntityPosition(entity, partialTick);
                entityYaw = isCameraSpace ? 0.0f : TrailRenderingHelper.getSmoothEntityYaw(entity, partialTick);
            }
            if (entity instanceof LivingEntity le) {
                living = le;
                scale = (float) living.getAttributeValue(Attributes.SCALE);
            }
        }
        if (isCameraSpace) {
            entityOrigin = new Vector3f(0.0f, 0.0f, 0.0f);
            entityYaw = 0.0f;
        }

        float scaledMinDistSqr = (0.05f * scale) * (0.05f * scale);
        float scaledMaxJumpSqr = (6.0f * scale) * (6.0f * scale);

        List<TrailInstance> instances = entityTrails.computeIfAbsent(key, k -> new ArrayList<>());
        long now = Util.getMillis();

        TrailInstance currentInstance = null;
        for (int i = instances.size() - 1; i >= 0; i--) {
            TrailInstance inst = instances.get(i);
            if (inst.isLeftHand == isLeftHand && !inst.sealed) {
                currentInstance = inst;
                break;
            }
        }

        // Only invalidate on actual weapon/trail change — NOT on lifetime or mirror flip.
        // Lifetime controls per-point fade in the renderer, not instance validity.
        // Mirror can flip in the first frames (SwingDirection ANY → actual) causing false restarts.
        if (currentInstance != null && (currentInstance.color != weaponColor ||
                currentInstance.hitType != resolvedHitType ||
                currentInstance.isMotionTrail != isMotionTrail ||
                currentInstance.isCameraSpace != isCameraSpace ||
                !Objects.equals(currentInstance.trailOverride, trailOverride))) {
            currentInstance = null;
        }

        boolean shouldStartNewTrail = false;

        if (living != null && living.isInWater()) {
            float length = baseCopy.distance(tipCopy);
            int bubbles = Math.max(2, (int) (length * 8));
            for (int i = 0; i <= bubbles; i++) {
                float t = i / (float)bubbles;
                Vector3f pos = new Vector3f(baseCopy).lerp(tipCopy, t);
                
                // Optional: add a bit of random offset
                float rx = (living.getRandom().nextFloat() - 0.5f) * 0.1f;
                float ry = (living.getRandom().nextFloat() - 0.5f) * 0.1f;
                float rz = (living.getRandom().nextFloat() - 0.5f) * 0.1f;
                
                mc.level.addParticle(ParticleTypes.BUBBLE, pos.x() + rx, pos.y() + ry, pos.z() + rz, 0, 0, 0);
            }
            // Skip recording trail mesh
            return;
        }

        if (currentInstance == null) {
            shouldStartNewTrail = true;
        } else {
            // isMirrored is cosmetic only — do not restart trail on mirror flip
            if (currentInstance.isLeftHand != isLeftHand) shouldStartNewTrail = true;
            if (currentInstance.color != weaponColor) shouldStartNewTrail = true;
            if (currentInstance.points.isEmpty()) shouldStartNewTrail = true;

            if (!currentInstance.points.isEmpty() && !currentInstance.isCameraSpace) {
                TrailPoint firstPt = currentInstance.points.getFirst();
                Vector3f lastOrigin = firstPt.entityOrigin() != null ? firstPt.entityOrigin() : entityOrigin;
                float originJumpDist = lastOrigin.distanceSquared(entityOrigin);

                // If entity itself teleported > 16 blocks (e.g. ender pearl, waypoint, command), restart trail
                if (originJumpDist > 256.0f) {
                    shouldStartNewTrail = true;
                } else {
                    Vector3f lastRelTip = new Vector3f(firstPt.tip()).sub(lastOrigin);
                    Vector3f currentRelTip = new Vector3f(tipCopy).sub(entityOrigin);
                    float jumpDist = lastRelTip.distanceSquared(currentRelTip);
                    // Grace period: skip teleport detection in the first 80ms to avoid false positives
                    // from the weapon snapping from idle pose to attack pose on the first frame.
                    boolean isYoungTrail = (now - currentInstance.startTime) < 80;
                    if (!isYoungTrail && jumpDist > scaledMaxJumpSqr) shouldStartNewTrail = true;
                }
            }
        }

        if (shouldStartNewTrail) {
            if (trailOverride == null || trailOverride.base_trail == null) {
                return;
            }

            TrailDefinition def = getTrailDefinition(trailOverride.base_trail);
            if (def == null) {
                if (!loggedCorruptedTrails.contains(trailOverride.base_trail)) {
                    HackersAndSlashers.LOGGER.error("Weapon tried to spawn a corrupted/missing trail: " + trailOverride.base_trail);
                    loggedCorruptedTrails.add(trailOverride.base_trail);
                }
                return;
            }

            List<LayerState> layerStates = buildLayerStates(def, trailOverride, living, null, isLeftHand, false);
            List<LayerState> thicknessLayerStates = buildLayerStates(def, trailOverride, living, null, isLeftHand, true);

            float bladeLength = baseCopy.distance(tipCopy);
            float reach = bladeLength + 0.6f;
            float defaultArcLength = (resolvedHitType == HitType.SLASH) ? (reach * 2.1f) : 3.0f;
            TrailUvMode uvMode = def != null ? def.getUvMode() : TrailUvMode.ARC_PROGRESS;
            Float customRefLength = def != null ? def.getReferenceLength() : null;
            float initialExpectedArc = customRefLength != null ? customRefLength : Math.max(2.5f, defaultArcLength);

            currentInstance = new TrailInstance(weaponColor, isMirrored, isLeftHand, now, lifetimeMs, layerStates, thicknessLayerStates, trailOverride, thickness, resolvedHitType, uvMode, initialExpectedArc, isMotionTrail, colorProfile);
            currentInstance.isCameraSpace = isCameraSpace;
            instances.addLast(currentInstance);
        }

        Deque<TrailPoint> points = currentInstance.points;
        if (points.isEmpty()) {
            currentInstance.totalAccumulatedDistance = 0.0f;
            points.addFirst(new TrailPoint(baseCopy, tipCopy, now, entityOrigin, entityYaw, 0.0f, pointAlpha));
        } else {
            TrailPoint last = points.getFirst();
            Vector3f lastOrigin = last.entityOrigin() != null ? last.entityOrigin() : entityOrigin;
            Vector3f lastRelTip = new Vector3f(last.tip()).sub(lastOrigin);
            Vector3f currentRelTip = new Vector3f(tipCopy).sub(entityOrigin);
            float distSqr = lastRelTip.distanceSquared(currentRelTip);

            if (distSqr > scaledMinDistSqr) {
                float distance = (float) Math.sqrt(distSqr);
                
                Vector3f relPivot;
                if (customPivot != null) {
                    relPivot = customPivot;
                } else if (isCameraSpace || (mc.player != null && entityId == mc.player.getId() && mc.options.getCameraType().isFirstPerson())) {
                    relPivot = new Vector3f(0.0f, -0.2f, 0.0f);
                } else {
                    float eyeHeight = customEyeHeight > 0.0f ? customEyeHeight : (living != null ? living.getEyeHeight() : 1.6f);
                    relPivot = new Vector3f(0.0f, eyeHeight - 0.2f, 0.0f);
                }

                float effectiveSpin = (spinBlend != null) ? Mth.clamp(spinBlend, 0.0f, 1.0f) : 1.0f;
                
                Vector3f lastRelBase = new Vector3f(last.base()).sub(lastOrigin);
                Vector3f currentRelBase = new Vector3f(baseCopy).sub(entityOrigin);

                if (currentInstance.layers != null) {
                    for (LayerState layer : currentInstance.layers) {
                        if (layer.particles() != null) {
                            float density = layer.particles().density;
                            int particlesToSpawn = (int) (distance * density);
                            float remainderChance = (distance * density) - particlesToSpawn;
                            if (living != null && living.getRandom().nextFloat() < remainderChance) {
                                particlesToSpawn++;
                            }
                            
                            if (particlesToSpawn > 0) {
                                LayerState pState = new LayerState(layer.particles().texture, layer.particles().blendMode, layer.particles().color, layer.particles().easeMode, layer.particles().durationMultiplier, layer.particles().opacity, layer.particles().scaleMultiplier, null);
                                for (int i = 0; i < particlesToSpawn; i++) {
                                    float t = (living != null) ? living.getRandom().nextFloat() : (float) Math.random();
                                    Vector3f baseLerp = new Vector3f(lastRelBase).lerp(currentRelBase, t);
                                    Vector3f baseSlerp = CollisionCapsuleMathHelper.slerp(lastRelBase, currentRelBase, relPivot, t);
                                    Vector3f baseP = new Vector3f(baseLerp).lerp(baseSlerp, effectiveSpin);

                                    Vector3f tipLerp = new Vector3f(lastRelTip).lerp(currentRelTip, t);
                                    Vector3f tipSlerp = CollisionCapsuleMathHelper.slerp(lastRelTip, currentRelTip, relPivot, t);
                                    Vector3f tipP = new Vector3f(tipLerp).lerp(tipSlerp, effectiveSpin);

                                    Vector3f ptOrigin = new Vector3f(lastOrigin).lerp(entityOrigin, t);
                                    baseP.add(ptOrigin);
                                    tipP.add(ptOrigin);
                                    
                                    float bladeT = (living != null) ? living.getRandom().nextFloat() : (float) Math.random();
                                    Vector3f particlePos = new Vector3f(baseP).lerp(tipP, bladeT);
                                    
                                    Vector3f dir = new Vector3f((living != null ? living.getRandom().nextFloat() : (float)Math.random()) - 0.5f, 
                                                                (living != null ? living.getRandom().nextFloat() : (float)Math.random()) - 0.5f, 
                                                                (living != null ? living.getRandom().nextFloat() : (float)Math.random()) - 0.5f).normalize().mul(0.1f);
                                    
                                    float length = baseCopy.distance(tipCopy);
                                    impactParticles.add(new ImpactParticleInstance(particlePos, dir, length * 1.5f, now, pState, isMirrored, isLeftHand, pState.texture(), weaponColor));
                                }
                            }
                        }
                    }
                }

                int steps = Math.max(1, (int) (distance / 0.08f));
                float startDist = currentInstance.totalAccumulatedDistance;
                float endDist = startDist + distance;

                if (steps > 1) {
                    for (int i = 1; i < steps; i++) {
                        float t = i / (float)steps;
                        Vector3f baseLerp = new Vector3f(lastRelBase).lerp(currentRelBase, t);
                        Vector3f baseSlerp = CollisionCapsuleMathHelper.slerp(lastRelBase, currentRelBase, relPivot, t);
                        Vector3f relBaseInterp = new Vector3f(baseLerp).lerp(baseSlerp, effectiveSpin);

                        Vector3f tipLerp = new Vector3f(lastRelTip).lerp(currentRelTip, t);
                        Vector3f tipSlerp = CollisionCapsuleMathHelper.slerp(lastRelTip, currentRelTip, relPivot, t);
                        Vector3f relTipInterp = new Vector3f(tipLerp).lerp(tipSlerp, effectiveSpin);

                        Vector3f interpOrigin = new Vector3f(lastOrigin).lerp(entityOrigin, t);
                        Vector3f baseInterp = new Vector3f(interpOrigin).add(relBaseInterp);
                        Vector3f tipInterp = new Vector3f(interpOrigin).add(relTipInterp);
                        float interpYaw = Mth.rotLerp(t, last.entityYaw(), entityYaw);
                        float ptDist = Mth.lerp(t, startDist, endDist);
                        float interpAlpha = Mth.lerp(t, last.alpha(), pointAlpha);
                        points.addFirst(new TrailPoint(baseInterp, tipInterp, now, interpOrigin, interpYaw, ptDist, interpAlpha));
                    }
                }
                points.addFirst(new TrailPoint(baseCopy, tipCopy, now, entityOrigin, entityYaw, endDist, pointAlpha));
                currentInstance.totalAccumulatedDistance = endDist;
            }
        }

        if (points.size() > 1000) points.removeLast();
    }

    private static boolean hasActiveDistortionEffects() {
        for (List<TrailInstance> list : entityTrails.values()) {
            for (TrailInstance instance : list) {
                if (instance.layers != null) {
                    for (LayerState layer : instance.layers) {
                        if (layer.hasDistortion() || "distortion".equalsIgnoreCase(layer.blendMode()) || "refraction".equalsIgnoreCase(layer.blendMode())) {
                            return true;
                        }
                    }
                }
            }
        }
        for (ImpactParticleInstance p : impactParticles) {
            if (p.layer != null && (p.layer.hasDistortion() || "distortion".equalsIgnoreCase(p.layer.blendMode()) || "refraction".equalsIgnoreCase(p.layer.blendMode()))) {
                return true;
            }
        }
        for (SurfaceTrailInstance s : surfaceTrailInstances) {
            if (s.layer != null && (s.layer.hasDistortion() || "distortion".equalsIgnoreCase(s.layer.blendMode()) || "refraction".equalsIgnoreCase(s.layer.blendMode()))) {
                return true;
            }
        }
        for (ThrustTrailInstance t : thrustTrails) {
            if (t.layers != null) {
                for (LayerState layer : t.layers) {
                    if (layer.hasDistortion() || "distortion".equalsIgnoreCase(layer.blendMode()) || "refraction".equalsIgnoreCase(layer.blendMode())) {
                        return true;
                    }
                }
            }
        }
        if (ShockwaveDistortionHelper.hasActiveDistortion()) {
            return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            currentRenderFrame++;
            if (currentRenderFrame % 2000 == 0) lastRecordFrame.clear();
            DistortionDirectMeshHelper.clear();
            DistortionDirectMeshHelper.setFrameModelView(event.getModelViewMatrix());
        }

        boolean shadersActive = DistortionFrameBufferHelper.isExternalShaderPackActive();

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            if (shadersActive && DistortionDirectMeshHelper.hasQueuedQuads()) {
                DistortionDirectMeshHelper.renderAll();
            }
            return;
        }

        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

        DistortionDirectMeshHelper.setFrameModelView(event.getModelViewMatrix());

        Minecraft mc = Minecraft.getInstance();
        if (!shadersActive && hasActiveDistortionEffects()) {
            DistortionFrameBufferHelper.captureScreen(mc.getMainRenderTarget());
        }

        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();

        poseStack.pushPose();

        Set<RenderType> usedRenderTypes = new LinkedHashSet<>();
        
        long now = Util.getMillis();
        if (lastRenderTime == 0) lastRenderTime = now;
        long deltaMs = now - lastRenderTime;
        lastRenderTime = now;

        var entityIterator = entityTrails.entrySet().iterator();
        while (entityIterator.hasNext()) {
            var entry = entityIterator.next();
            String key = entry.getKey();
            int entityId = -1;
            try {
                entityId = Integer.parseInt(key.split("_")[0]);
            } catch (Exception ignored) {}

            Entity trackingEntity = (mc.level != null && entityId != -1) ? mc.level.getEntity(entityId) : null;
            float pt = event.getPartialTick().getGameTimeDeltaPartialTick(true);
            Vector3f currentEntityOrigin = trackingEntity != null ? TrailRenderingHelper.getSmoothEntityPosition(trackingEntity, pt) : null;
            float currentEntityYaw = trackingEntity != null ? TrailRenderingHelper.getSmoothEntityYaw(trackingEntity, pt) : 0.0f;
            
            List<TrailInstance> instances = entry.getValue();

            // For virtual entities (e.g. flurry ghosts), resolve origin and yaw from the latest recorded point
            if (currentEntityOrigin == null && instances != null && !instances.isEmpty()) {
                for (TrailInstance inst : instances) {
                    if (!inst.points.isEmpty() && inst.points.getFirst().entityOrigin() != null) {
                        currentEntityOrigin = inst.points.getFirst().entityOrigin();
                        currentEntityYaw = inst.points.getFirst().entityYaw();
                        break;
                    }
                }
            }

            boolean isLocalPlayerFp = (mc.player != null && entityId == mc.player.getId() && mc.options.getCameraType().isFirstPerson());
            Matrix4f savedProjection = null;

            if (isLocalPlayerFp) {
                for (RenderType rt : usedRenderTypes) {
                    bufferSource.endBatch(rt);
                }
                usedRenderTypes.clear();

                savedProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
                double fpFov = ClientConfig.FIRST_PERSON_ANIMATION_FOV.get();
                mc.gameRenderer.resetProjectionMatrix(mc.gameRenderer.getProjectionMatrix(fpFov));
            }

            boolean freezeEntityTrails = false;
            if (entityId != -1 && Minecraft.getInstance().player != null && entityId == Minecraft.getInstance().player.getId()) {
                if (HitStopManager.getRemainingTicks() > 0) {
                    freezeEntityTrails = true;
                }
            }

            for (int k = instances.size() - 1; k >= 0; k--) {
                TrailInstance instance = instances.get(k);

                if (freezeEntityTrails) {
                    instance.startTime += deltaMs;
                    Deque<TrailPoint> newPoints = new ArrayDeque<>();
                    for (TrailPoint p : instance.points) {
                        newPoints.addLast(new TrailPoint(p.base(), p.tip(), p.timestamp() + deltaMs, p.entityOrigin(), p.entityYaw(), p.arcDistance(), p.alpha()));
                    }
                    instance.points.clear();
                    instance.points.addAll(newPoints);
                }

                Deque<TrailPoint> points = instance.points;

                long dynamicLifetime = instance.lifetime;
                long maxLifetime = dynamicLifetime;
                for (LayerState layer : instance.layers) {
                    long layerLifetime = (long)(dynamicLifetime * layer.durationMultiplier());
                    if (layerLifetime > maxLifetime) {
                        maxLifetime = layerLifetime;
                    }
                }
                
                long finalMaxLifetime = maxLifetime;
                
                points.removeIf(p -> (now - p.timestamp()) > finalMaxLifetime);

                if (points.isEmpty()) {
                    instances.remove(k);
                    continue;
                }

                // Need at least 2 real points (virtual endpoints bring it to 4 for Catmull-Rom)
                if (points.size() < 2) continue;

                var rawPoints = new ArrayList<>(points);
                List<TrailPoint> smoothedRawPoints = TrailRenderingHelper.smoothTrailPoints(rawPoints, 2);

                // Build the extended point list with virtual control points at both ends.
                // Catmull-Rom interpolates between p1→p2, using p0 and p3 only as control points.
                // Without virtual endpoints, the FIRST and LAST real points are never rendered,
                // causing the trail to start/end AWAY from the weapon instead of AT the weapon.
                var pointList = new ArrayList<TrailPoint>();

                // Virtual leading point: extrapolate from the first two smoothed points in player-relative space
                TrailPoint first = smoothedRawPoints.get(0);
                if (smoothedRawPoints.size() >= 2) {
                    TrailPoint second = smoothedRawPoints.get(1);
                    Vector3f firstOrigin = first.entityOrigin() != null ? first.entityOrigin() : new Vector3f();
                    Vector3f secondOrigin = second.entityOrigin() != null ? second.entityOrigin() : firstOrigin;
                    Vector3f firstRelBase = new Vector3f(first.base()).sub(firstOrigin);
                    Vector3f secondRelBase = new Vector3f(second.base()).sub(secondOrigin);
                    Vector3f firstRelTip = new Vector3f(first.tip()).sub(firstOrigin);
                    Vector3f secondRelTip = new Vector3f(second.tip()).sub(secondOrigin);

                    Vector3f vRelBase = new Vector3f(firstRelBase).add(new Vector3f(firstRelBase).sub(secondRelBase));
                    Vector3f vRelTip = new Vector3f(firstRelTip).add(new Vector3f(firstRelTip).sub(secondRelTip));
                    Vector3f vBase = new Vector3f(firstOrigin).add(vRelBase);
                    Vector3f vTip = new Vector3f(firstOrigin).add(vRelTip);
                    float vLeadDist = first.arcDistance() + (first.arcDistance() - second.arcDistance());

                    pointList.add(new TrailPoint(vBase, vTip, first.timestamp(), firstOrigin, first.entityYaw(), vLeadDist, first.alpha()));
                } else {
                    pointList.add(first);
                }

                // All smoothed points
                pointList.addAll(smoothedRawPoints);

                // Virtual trailing point: extrapolate from the last two smoothed points in player-relative space
                int lastIdx = smoothedRawPoints.size() - 1;
                TrailPoint last = smoothedRawPoints.get(lastIdx);
                if (smoothedRawPoints.size() >= 2) {
                    TrailPoint secondLast = smoothedRawPoints.get(lastIdx - 1);
                    Vector3f lastOrigin = last.entityOrigin() != null ? last.entityOrigin() : new Vector3f();
                    Vector3f secondLastOrigin = secondLast.entityOrigin() != null ? secondLast.entityOrigin() : lastOrigin;
                    Vector3f lastRelBase = new Vector3f(last.base()).sub(lastOrigin);
                    Vector3f secondLastRelBase = new Vector3f(secondLast.base()).sub(secondLastOrigin);
                    Vector3f lastRelTip = new Vector3f(last.tip()).sub(lastOrigin);
                    Vector3f secondLastRelTip = new Vector3f(secondLast.tip()).sub(secondLastOrigin);

                    Vector3f vRelBase = new Vector3f(lastRelBase).add(new Vector3f(lastRelBase).sub(secondLastRelBase));
                    Vector3f vRelTip = new Vector3f(lastRelTip).add(new Vector3f(lastRelTip).sub(secondLastRelTip));
                    Vector3f vBase = new Vector3f(lastOrigin).add(vRelBase);
                    Vector3f vTip = new Vector3f(lastOrigin).add(vRelTip);
                    float vTailDist = last.arcDistance() - (secondLast.arcDistance() - last.arcDistance());
                    pointList.add(new TrailPoint(vBase, vTip, last.timestamp(), lastOrigin, last.entityYaw(), vTailDist, last.alpha()));
                } else {
                    pointList.add(last);
                }

                boolean followYaw = instance.isMotionTrail || (instance.hitType != HitType.SLASH);
                int subdivisions = 8;
                int firstDistortionLayer = TrailRenderingHelper.findFirstDistortionLayerIndex(instance.layers);

                float bladeDist = rawPoints.get(0).arcDistance();
                float refLength = Math.max(instance.expectedArcLength, instance.totalAccumulatedDistance);
                if (refLength < 0.001f) refLength = 0.001f;

                PoseStack.Pose renderPoseEntry = instance.isCameraSpace ? CAMERA_SPACE_POSE : poseStack.last();
                Matrix4f renderPose = renderPoseEntry.pose();
                float cOffX = instance.isCameraSpace ? 0.0f : (float) cameraPos.x;
                float cOffY = instance.isCameraSpace ? 0.0f : (float) cameraPos.y;
                float cOffZ = instance.isCameraSpace ? 0.0f : (float) cameraPos.z;

                for (int i = 0; i < pointList.size() - 3; i++) {
                    TrailPoint p0 = pointList.get(i);
                    TrailPoint p1 = pointList.get(i + 1);
                    TrailPoint p2 = pointList.get(i + 2);
                    TrailPoint p3 = pointList.get(i + 3);

                    float age1 = now - p1.timestamp();
                    float age2 = now - p2.timestamp();
                    float arcDist1 = p1.arcDistance();
                    float arcDist2 = p2.arcDistance();

                    for (int j = 0; j < subdivisions; j++) {
                        float t = (float) j / subdivisions;
                        float tNext = (float) (j + 1) / subdivisions;

                        Vector3f globalBase1 = safeCatmullRom(p0.base(), p1.base(), p2.base(), p3.base(), t);
                        Vector3f globalTip1 = safeCatmullRom(p0.tip(), p1.tip(), p2.tip(), p3.tip(), t);

                        Vector3f globalBase2 = safeCatmullRom(p0.base(), p1.base(), p2.base(), p3.base(), tNext);
                        Vector3f globalTip2 = safeCatmullRom(p0.tip(), p1.tip(), p2.tip(), p3.tip(), tNext);

                        Vector3f origin1 = p1.entityOrigin();
                        Vector3f origin2 = p2.entityOrigin();
                        Vector3f interpOrigin1 = (origin1 != null && origin2 != null) ? new Vector3f(origin1).lerp(origin2, t) : origin1;
                        float interpYaw1 = (origin1 != null && origin2 != null) ? Mth.rotLerp(t, p1.entityYaw(), p2.entityYaw()) : (origin1 != null ? p1.entityYaw() : 0.0f);

                        Vector3f interpOrigin2 = (origin1 != null && origin2 != null) ? new Vector3f(origin1).lerp(origin2, tNext) : origin1;
                        float interpYaw2 = (origin1 != null && origin2 != null) ? Mth.rotLerp(tNext, p1.entityYaw(), p2.entityYaw()) : (origin1 != null ? p1.entityYaw() : 0.0f);

                        float currentAge1 = Mth.lerp(t, age1, age2);
                        float currentAge2 = Mth.lerp(tNext, age1, age2);

                        float currentArcDist1 = Mth.lerp(t, arcDist1, arcDist2);
                        float currentArcDist2 = Mth.lerp(tNext, arcDist1, arcDist2);

                        float u1 = TrailRenderingHelper.calculateTrailU(currentArcDist1, bladeDist, refLength, instance.uvMode);
                        float u2 = TrailRenderingHelper.calculateTrailU(currentArcDist2, bladeDist, refLength, instance.uvMode);

                        float vBase = 1.0f;
                        float vTip  = 0.0f;

                        for (int layerIdx = 0; layerIdx < instance.layers.size(); layerIdx++) {
                            LayerState layer = instance.layers.get(layerIdx);
                            // With shaders, distortion, core_glow, and every layer declared after distortion are drawn at AFTER_LEVEL
                            boolean recordDirect = shadersActive
                                    && (layer.hasDistortion()
                                    || ModRenderTypes.isDistortionBlendMode(layer.blendMode())
                                    || ModRenderTypes.isCoreGlowBlendMode(layer.blendMode())
                                    || layerIdx > firstDistortionLayer);
                            float rot = layer.color().getGradientRotation();
                            List<Integer> colors = layer.color().getColors();
                            boolean isAutoColor = layer.color().getColorModifier() == null && (colors == null || colors.isEmpty() || (colors.size() == 1 && colors.get(0) == -1));
                            if (isAutoColor && rot == 0.0f) {
                                rot = 90.0f;
                            }
                            
                            float g1_base = calculateGradientCoord(u1, vBase, rot);
                            float g1_tip = calculateGradientCoord(u1, vTip, rot);
                            float g2_base = calculateGradientCoord(u2, vBase, rot);
                            float g2_tip = calculateGradientCoord(u2, vTip, rot);
                            
                            float currentLayerLifetime = dynamicLifetime * layer.durationMultiplier();
                            float agePercent1 = Math.clamp(currentAge1 / currentLayerLifetime, 0.0f, 1.0f);
                            float agePercent2 = Math.clamp(currentAge2 / currentLayerLifetime, 0.0f, 1.0f);

                            int c1_base = sampleAnimatedColor(layer.color(), agePercent1, g1_base, instance.color, instance.colorProfile, vBase);
                            float r1_base = ((c1_base >> 16) & 0xFF) / 255.0f;
                            float g_c1_base = ((c1_base >> 8) & 0xFF) / 255.0f;
                            float b1_base = (c1_base & 0xFF) / 255.0f;

                            int c1_tip = sampleAnimatedColor(layer.color(), agePercent1, g1_tip, instance.color, instance.colorProfile, vTip);
                            float r1_tip = ((c1_tip >> 16) & 0xFF) / 255.0f;
                            float g_c1_tip = ((c1_tip >> 8) & 0xFF) / 255.0f;
                            float b1_tip = (c1_tip & 0xFF) / 255.0f;

                            int c2_base = sampleAnimatedColor(layer.color(), agePercent2, g2_base, instance.color, instance.colorProfile, vBase);
                            float r2_base = ((c2_base >> 16) & 0xFF) / 255.0f;
                            float g_c2_base = ((c2_base >> 8) & 0xFF) / 255.0f;
                            float b2_base = (c2_base & 0xFF) / 255.0f;

                            int c2_tip = sampleAnimatedColor(layer.color(), agePercent2, g2_tip, instance.color, instance.colorProfile, vTip);
                            float r2_tip = ((c2_tip >> 16) & 0xFF) / 255.0f;
                            float g_c2_tip = ((c2_tip >> 8) & 0xFF) / 255.0f;
                            float b2_tip = (c2_tip & 0xFF) / 255.0f;
                            
                            float layerLifetime = dynamicLifetime * layer.durationMultiplier();
                            
                            Vector3f base1;
                            Vector3f tip1;
                            Vector3f base2;
                            Vector3f tip2;

                            if (instance.isCameraSpace) {
                                base1 = new Vector3f(globalBase1);
                                tip1 = new Vector3f(globalTip1);
                                base2 = new Vector3f(globalBase2);
                                tip2 = new Vector3f(globalTip2);
                            } else {
                                base1 = TrailRenderingHelper.applyAirResistance(globalBase1, interpOrigin1, interpYaw1, currentEntityOrigin, currentEntityYaw, layer.airResistance(), followYaw);
                                tip1 = TrailRenderingHelper.applyAirResistance(globalTip1, interpOrigin1, interpYaw1, currentEntityOrigin, currentEntityYaw, layer.airResistance(), followYaw);
                                base2 = TrailRenderingHelper.applyAirResistance(globalBase2, interpOrigin2, interpYaw2, currentEntityOrigin, currentEntityYaw, layer.airResistance(), followYaw);
                                tip2 = TrailRenderingHelper.applyAirResistance(globalTip2, interpOrigin2, interpYaw2, currentEntityOrigin, currentEntityYaw, layer.airResistance(), followYaw);
                            }
                            
                            if ("shrink_and_fade".equals(layer.easeMode()) || "fadeAndShrink".equals(layer.easeMode())) {
                                float taper1 = Math.clamp(currentAge1 / layerLifetime, 0.0f, 1.0f);
                                Vector3f center1 = new Vector3f(base1).add(tip1).mul(0.5f);
                                base1.lerp(center1, taper1 * 0.9f);
                                tip1.lerp(center1, taper1 * 0.9f);

                                float taper2 = Math.clamp(currentAge2 / layerLifetime, 0.0f, 1.0f);
                                Vector3f center2 = new Vector3f(base2).add(tip2).mul(0.5f);
                                base2.lerp(center2, taper2 * 0.9f);
                                tip2.lerp(center2, taper2 * 0.9f);
                            } else if ("fadeAndGrow".equals(layer.easeMode())) {
                                float taper1 = Math.clamp(currentAge1 / layerLifetime, 0.0f, 1.0f);
                                Vector3f center1 = new Vector3f(base1).add(tip1).mul(0.5f);
                                base1.lerp(center1, -taper1 * 0.5f);
                                tip1.lerp(center1, -taper1 * 0.5f);

                                float taper2 = Math.clamp(currentAge2 / layerLifetime, 0.0f, 1.0f);
                                Vector3f center2 = new Vector3f(base2).add(tip2).mul(0.5f);
                                base2.lerp(center2, -taper2 * 0.5f);
                                tip2.lerp(center2, -taper2 * 0.5f);
                            }
                            
                            float pointAlpha1 = Mth.lerp(t, p1.alpha(), p2.alpha());
                            float pointAlpha2 = Mth.lerp(tNext, p1.alpha(), p2.alpha());

                            float alpha1 = (1.0f - Math.clamp(currentAge1 / layerLifetime, 0.0f, 1.0f)) * pointAlpha1;
                            float alpha2 = (1.0f - Math.clamp(currentAge2 / layerLifetime, 0.0f, 1.0f)) * pointAlpha2;
                            
                            alpha1 = alpha1 * alpha1;
                            alpha2 = alpha2 * alpha2;
                            
                            if (!layer.hasDistortion() && !"distortion".equalsIgnoreCase(layer.blendMode()) && !"refraction".equalsIgnoreCase(layer.blendMode())) {
                                alpha1 *= layer.opacity();
                                alpha2 *= layer.opacity();
                            }

                            if (alpha1 <= 0 && alpha2 <= 0) continue;

                            float thickness = instance.thickness != null ? instance.thickness : 0.0f;
                            List<RenderType> renderTypes = ModRenderTypes.getTrailRenderTypes(layer.texture(), layer.blendMode(), layer.opacity(), layer.distortion());
                            for (RenderType renderType : renderTypes) {
                                VertexConsumer consumer;
                                if (recordDirect) {
                                    consumer = DistortionDirectMeshHelper.createRecordingConsumer(layer.texture(), layer.opacity(), layer.blendMode(), layer.distortion(), instance.isCameraSpace);
                                } else {
                                    usedRenderTypes.add(renderType);
                                    consumer = bufferSource.getBuffer(renderType);
                                }

                                if (thickness > 0.01f) {
                                    Vector3f dir1 = new Vector3f(tip1).sub(base1);
                                    if (dir1.lengthSquared() > 0.0001f) dir1.normalize(); else dir1.set(0,1,0);
                                    Vector3f vel1 = new Vector3f(globalBase2).sub(globalBase1);
                                    if (vel1.lengthSquared() > 0.0001f) vel1.normalize(); else vel1.set(1,0,0);
                                    Vector3f n1 = new Vector3f(dir1).cross(vel1);
                                    if (n1.lengthSquared() > 0.0001f) n1.normalize(); else n1.set(0,0,1);
                                    n1.mul(thickness * 0.5f);
                                    
                                    Vector3f dir2 = new Vector3f(tip2).sub(base2);
                                    if (dir2.lengthSquared() > 0.0001f) dir2.normalize(); else dir2.set(0,1,0);
                                    Vector3f n2 = new Vector3f(dir2).cross(vel1);
                                    if (n2.lengthSquared() > 0.0001f) n2.normalize(); else n2.set(0,0,1);
                                    n2.mul(thickness * 0.5f);

                                    consumer.addVertex(renderPose, base1.x + n1.x - cOffX, base1.y + n1.y - cOffY, base1.z + n1.z - cOffZ)
                                            .setColor(r1_base, g_c1_base, b1_base, alpha1).setUv(u1, vBase).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                    consumer.addVertex(renderPose, tip1.x + n1.x - cOffX, tip1.y + n1.y - cOffY, tip1.z + n1.z - cOffZ)
                                            .setColor(r1_tip, g_c1_tip, b1_tip, alpha1).setUv(u1, vTip).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                    consumer.addVertex(renderPose, tip2.x + n2.x - cOffX, tip2.y + n2.y - cOffY, tip2.z + n2.z - cOffZ)
                                            .setColor(r2_tip, g_c2_tip, b2_tip, alpha2).setUv(u2, vTip).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                    consumer.addVertex(renderPose, base2.x + n2.x - cOffX, base2.y + n2.y - cOffY, base2.z + n2.z - cOffZ)
                                            .setColor(r2_base, g_c2_base, b2_base, alpha2).setUv(u2, vBase).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);

                                    consumer.addVertex(renderPose, base1.x - n1.x - cOffX, base1.y - n1.y - cOffY, base1.z - n1.z - cOffZ)
                                            .setColor(r1_base, g_c1_base, b1_base, alpha1).setUv(u1, vBase).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                    consumer.addVertex(renderPose, tip1.x - n1.x - cOffX, tip1.y - n1.y - cOffY, tip1.z - n1.z - cOffZ)
                                            .setColor(r1_tip, g_c1_tip, b1_tip, alpha1).setUv(u1, vTip).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                    consumer.addVertex(renderPose, tip2.x - n2.x - cOffX, tip2.y - n2.y - cOffY, tip2.z - n2.z - cOffZ)
                                            .setColor(r2_tip, g_c2_tip, b2_tip, alpha2).setUv(u2, vTip).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                    consumer.addVertex(renderPose, base2.x - n2.x - cOffX, base2.y - n2.y - cOffY, base2.z - n2.z - cOffZ)
                                            .setColor(r2_base, g_c2_base, b2_base, alpha2).setUv(u2, vBase).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                            
                                    if (instance.thicknessLayers == null || instance.thicknessLayers.isEmpty()) {
                                        ResourceLocation fallbackTex = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/trail_thickness_fallback.png");
                                        RenderType edgeRenderType = ModRenderTypes.getTrailRenderType(fallbackTex, layer.blendMode(), layer.opacity(), layer.distortion());
                                        VertexConsumer edgeConsumer;
                                        if (recordDirect) {
                                            edgeConsumer = DistortionDirectMeshHelper.createRecordingConsumer(fallbackTex, layer.opacity(), layer.blendMode(), layer.distortion(), instance.isCameraSpace);
                                        } else {
                                            usedRenderTypes.add(edgeRenderType);
                                            edgeConsumer = bufferSource.getBuffer(edgeRenderType);
                                        }
                                        
                                        edgeConsumer.addVertex(renderPose, tip1.x + n1.x - cOffX, tip1.y + n1.y - cOffY, tip1.z + n1.z - cOffZ)
                                                .setColor(r1_tip, g_c1_tip, b1_tip, alpha1).setUv(u1, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                        edgeConsumer.addVertex(renderPose, tip1.x - n1.x - cOffX, tip1.y - n1.y - cOffY, tip1.z - n1.z - cOffZ)
                                                .setColor(r1_tip, g_c1_tip, b1_tip, alpha1).setUv(u1, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                        edgeConsumer.addVertex(renderPose, tip2.x - n2.x - cOffX, tip2.y - n2.y - cOffY, tip2.z - n2.z - cOffZ)
                                                .setColor(r2_tip, g_c2_tip, b2_tip, alpha2).setUv(u2, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                        edgeConsumer.addVertex(renderPose, tip2.x + n2.x - cOffX, tip2.y + n2.y - cOffY, tip2.z + n2.z - cOffZ)
                                                .setColor(r2_tip, g_c2_tip, b2_tip, alpha2).setUv(u2, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                    }
                                } else {
                                    float b1x = base1.x - cOffX; float b1y = base1.y - cOffY; float b1z = base1.z - cOffZ;
                                    float tp1x = tip1.x - cOffX; float tp1y = tip1.y - cOffY; float tp1z = tip1.z - cOffZ;
        
                                    float b2x = base2.x - cOffX; float b2y = base2.y - cOffY; float b2z = base2.z - cOffZ;
                                    float tp2x = tip2.x - cOffX; float tp2y = tip2.y - cOffY; float tp2z = tip2.z - cOffZ;
                                    
                                    consumer.addVertex(renderPose, b1x, b1y, b1z)
                                            .setColor(r1_base, g_c1_base, b1_base, alpha1)
                                            .setUv(u1, vBase)
                                            .setOverlay(OverlayTexture.NO_OVERLAY)
                                            .setLight(15728880)
                                            .setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
        
                                    consumer.addVertex(renderPose, tp1x, tp1y, tp1z)
                                            .setColor(r1_tip, g_c1_tip, b1_tip, alpha1)
                                            .setUv(u1, vTip)
                                            .setOverlay(OverlayTexture.NO_OVERLAY)
                                            .setLight(15728880)
                                            .setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
        
                                    consumer.addVertex(renderPose, tp2x, tp2y, tp2z)
                                            .setColor(r2_tip, g_c2_tip, b2_tip, alpha2)
                                            .setUv(u2, vTip)
                                            .setOverlay(OverlayTexture.NO_OVERLAY)
                                            .setLight(15728880)
                                            .setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
        
                                    consumer.addVertex(renderPose, b2x, b2y, b2z)
                                            .setColor(r2_base, g_c2_base, b2_base, alpha2)
                                            .setUv(u2, vBase)
                                            .setOverlay(OverlayTexture.NO_OVERLAY)
                                            .setLight(15728880)
                                            .setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                }
                            }
                        }

                        float thickness = instance.thickness != null ? instance.thickness : 0.0f;
                        if (thickness > 0.01f && instance.thicknessLayers != null && !instance.thicknessLayers.isEmpty()) {
                            for (LayerState layer : instance.thicknessLayers) {
                                float rot = layer.color().getGradientRotation();
                                List<Integer> colors = layer.color().getColors();
                                boolean isAutoColor = layer.color().getColorModifier() == null && (colors == null || colors.isEmpty() || (colors.size() == 1 && colors.get(0) == -1));
                                if (isAutoColor && rot == 0.0f) {
                                    rot = 90.0f;
                                }
                                
                                float g1_tip = calculateGradientCoord(u1, vTip, rot);
                                float g2_tip = calculateGradientCoord(u2, vTip, rot);
                                
                                float currentLayerLifetime = dynamicLifetime * layer.durationMultiplier();
                                float agePercent1 = Math.clamp(currentAge1 / currentLayerLifetime, 0.0f, 1.0f);
                                float agePercent2 = Math.clamp(currentAge2 / currentLayerLifetime, 0.0f, 1.0f);

                                int c1_tip = sampleAnimatedColor(layer.color(), agePercent1, g1_tip, instance.color, instance.colorProfile, vTip);
                                float r1_tip = ((c1_tip >> 16) & 0xFF) / 255.0f;
                                float g_c1_tip = ((c1_tip >> 8) & 0xFF) / 255.0f;
                                float b1_tip = (c1_tip & 0xFF) / 255.0f;

                                int c2_tip = sampleAnimatedColor(layer.color(), agePercent2, g2_tip, instance.color, instance.colorProfile, vTip);
                                float r2_tip = ((c2_tip >> 16) & 0xFF) / 255.0f;
                                float g_c2_tip = ((c2_tip >> 8) & 0xFF) / 255.0f;
                                float b2_tip = (c2_tip & 0xFF) / 255.0f;
                                
                                float layerLifetime = dynamicLifetime * layer.durationMultiplier();
                                
                                Vector3f base1;
                                Vector3f tip1;
                                Vector3f base2;
                                Vector3f tip2;

                                if (instance.isCameraSpace) {
                                    base1 = new Vector3f(globalBase1);
                                    tip1 = new Vector3f(globalTip1);
                                    base2 = new Vector3f(globalBase2);
                                    tip2 = new Vector3f(globalTip2);
                                } else {
                                    base1 = TrailRenderingHelper.applyAirResistance(globalBase1, interpOrigin1, interpYaw1, currentEntityOrigin, currentEntityYaw, layer.airResistance(), followYaw);
                                    tip1 = TrailRenderingHelper.applyAirResistance(globalTip1, interpOrigin1, interpYaw1, currentEntityOrigin, currentEntityYaw, layer.airResistance(), followYaw);
                                    base2 = TrailRenderingHelper.applyAirResistance(globalBase2, interpOrigin2, interpYaw2, currentEntityOrigin, currentEntityYaw, layer.airResistance(), followYaw);
                                    tip2 = TrailRenderingHelper.applyAirResistance(globalTip2, interpOrigin2, interpYaw2, currentEntityOrigin, currentEntityYaw, layer.airResistance(), followYaw);
                                }
                                
                                if ("shrink_and_fade".equals(layer.easeMode()) || "fadeAndShrink".equals(layer.easeMode())) {
                                    float taper1 = Math.clamp(currentAge1 / layerLifetime, 0.0f, 1.0f);
                                    Vector3f center1 = new Vector3f(base1).add(tip1).mul(0.5f);
                                    base1.lerp(center1, taper1 * 0.9f);
                                    tip1.lerp(center1, taper1 * 0.9f);

                                    float taper2 = Math.clamp(currentAge2 / layerLifetime, 0.0f, 1.0f);
                                    Vector3f center2 = new Vector3f(base2).add(tip2).mul(0.5f);
                                    base2.lerp(center2, taper2 * 0.9f);
                                    tip2.lerp(center2, taper2 * 0.9f);
                                } else if ("fadeAndGrow".equals(layer.easeMode())) {
                                    float taper1 = Math.clamp(currentAge1 / layerLifetime, 0.0f, 1.0f);
                                    Vector3f center1 = new Vector3f(base1).add(tip1).mul(0.5f);
                                    base1.lerp(center1, -taper1 * 0.5f);
                                    tip1.lerp(center1, -taper1 * 0.5f);

                                    float taper2 = Math.clamp(currentAge2 / layerLifetime, 0.0f, 1.0f);
                                    Vector3f center2 = new Vector3f(base2).add(tip2).mul(0.5f);
                                    base2.lerp(center2, -taper2 * 0.5f);
                                    tip2.lerp(center2, -taper2 * 0.5f);
                                }
                                
                                float alpha1 = 1.0f - Math.clamp(currentAge1 / layerLifetime, 0.0f, 1.0f);
                                float alpha2 = 1.0f - Math.clamp(currentAge2 / layerLifetime, 0.0f, 1.0f);
                                alpha1 = alpha1 * alpha1;
                                alpha2 = alpha2 * alpha2;
                                if (!layer.hasDistortion() && !"distortion".equalsIgnoreCase(layer.blendMode()) && !"refraction".equalsIgnoreCase(layer.blendMode())) {
                                    alpha1 *= layer.opacity();
                                    alpha2 *= layer.opacity();
                                }

                                if (alpha1 <= 0 && alpha2 <= 0) continue;

                                List<RenderType> renderTypes = ModRenderTypes.getTrailRenderTypes(layer.texture(), layer.blendMode(), layer.opacity(), layer.distortion());
                                for (RenderType renderType : renderTypes) {
                                    VertexConsumer consumer;
                                    if (shadersActive && (layer.hasDistortion() || ModRenderTypes.isDistortionBlendMode(layer.blendMode()))) {
                                        consumer = DistortionDirectMeshHelper.createRecordingConsumer(layer.texture(), layer.opacity(), layer.blendMode(), layer.distortion(), instance.isCameraSpace);
                                    } else {
                                        usedRenderTypes.add(renderType);
                                        consumer = bufferSource.getBuffer(renderType);
                                    }

                                    Vector3f dir1 = new Vector3f(tip1).sub(base1);
                                    if (dir1.lengthSquared() > 0.0001f) dir1.normalize(); else dir1.set(0,1,0);
                                    Vector3f vel1 = new Vector3f(globalBase2).sub(globalBase1);
                                    if (vel1.lengthSquared() > 0.0001f) vel1.normalize(); else vel1.set(1,0,0);
                                    Vector3f n1 = new Vector3f(dir1).cross(vel1);
                                    if (n1.lengthSquared() > 0.0001f) n1.normalize(); else n1.set(0,0,1);
                                    n1.mul(thickness * 0.5f);
                                    
                                    Vector3f dir2 = new Vector3f(tip2).sub(base2);
                                    if (dir2.lengthSquared() > 0.0001f) dir2.normalize(); else dir2.set(0,1,0);
                                    Vector3f n2 = new Vector3f(dir2).cross(vel1);
                                    if (n2.lengthSquared() > 0.0001f) n2.normalize(); else n2.set(0,0,1);
                                    n2.mul(thickness * 0.5f);

                                    consumer.addVertex(renderPose, tip1.x + n1.x - cOffX, tip1.y + n1.y - cOffY, tip1.z + n1.z - cOffZ)
                                            .setColor(r1_tip, g_c1_tip, b1_tip, alpha1).setUv(u1, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                    consumer.addVertex(renderPose, tip1.x - n1.x - cOffX, tip1.y - n1.y - cOffY, tip1.z - n1.z - cOffZ)
                                            .setColor(r1_tip, g_c1_tip, b1_tip, alpha1).setUv(u1, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                    consumer.addVertex(renderPose, tip2.x - n2.x - cOffX, tip2.y - n2.y - cOffY, tip2.z - n2.z - cOffZ)
                                            .setColor(r2_tip, g_c2_tip, b2_tip, alpha2).setUv(u2, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                    consumer.addVertex(renderPose, tip2.x + n2.x - cOffX, tip2.y + n2.y - cOffY, tip2.z + n2.z - cOffZ)
                                            .setColor(r2_tip, g_c2_tip, b2_tip, alpha2).setUv(u2, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(renderPoseEntry, 0.0f, 1.0f, 0.0f);
                                }
                            }
                        }
                    }
                }
            }

            if (isLocalPlayerFp) {
                for (RenderType rt : usedRenderTypes) {
                    bufferSource.endBatch(rt);
                }
                usedRenderTypes.clear();

                if (savedProjection != null) {
                    mc.gameRenderer.resetProjectionMatrix(savedProjection);
                }
            }

            // If the entity has no active trails left, remove it from the main map
            if (instances.isEmpty()) {
                entityIterator.remove();
            }
        }
        impactParticles.removeIf(p -> (now - p.startTime) > 500 * p.layer.durationMultiplier());

        for (ImpactParticleInstance particle : impactParticles) {
            long lifetime = (long)(500 * particle.layer.durationMultiplier());
            float age = now - particle.startTime;
            
            float progress = Math.clamp(age / (float)lifetime, 0.0f, 1.0f);
            float alpha = 1.0f;
            
            if ("fade".equals(particle.layer.easeMode())) {
                alpha = 1.0f - (progress * progress); // Stays opaque longer, then fades
            } else if ("shrink_and_fade".equals(particle.layer.easeMode()) || "fadeAndShrink".equals(particle.layer.easeMode()) || "fadeAndGrow".equals(particle.layer.easeMode())) {
                alpha = 1.0f - (progress * progress);
            } else {
                alpha = 1.0f - progress;
            }
            if (!particle.layer.hasDistortion() && !"distortion".equalsIgnoreCase(particle.layer.blendMode()) && !"refraction".equalsIgnoreCase(particle.layer.blendMode())) {
                alpha *= particle.layer.opacity();
            }
            if (alpha <= 0) continue;

            boolean flip = particle.isMirrored;
            if (particle.isLeftHand) flip = !flip;

            TrailRenderingHelper.SpriteSheetUV uv = TrailRenderingHelper.calculateSpriteSheetUV(progress, particle.layer.animation(), flip);
            float u0 = uv.u0();
            float u1 = uv.u1();
            float v0 = uv.v0();
            float v1 = uv.v1();

            float rot = particle.layer.color() != null ? particle.layer.color().getGradientRotation() : 0.0f;
            List<Integer> colors = particle.layer.color() != null ? particle.layer.color().getColors() : null;
            
            // Note: Since this is an impact particle, u0/u1 and v0/v1 correspond directly to the quad's corners.
            float g_p1 = calculateGradientCoord(u0, v1, rot);
            float g_p2 = calculateGradientCoord(u1, v1, rot);
            float g_p3 = calculateGradientCoord(u1, v0, rot);
            float g_p4 = calculateGradientCoord(u0, v0, rot);

            int weaponColor = particle.color;
            
            float clampedProgress = Math.clamp(progress, 0.0f, 1.0f);

            int c1 = sampleAnimatedColor(particle.layer.color(), clampedProgress, g_p1, weaponColor);
            float r1 = ((c1 >> 16) & 0xFF) / 255.0f;
            float g1 = ((c1 >> 8) & 0xFF) / 255.0f;
            float b1 = (c1 & 0xFF) / 255.0f;

            int c2 = sampleAnimatedColor(particle.layer.color(), clampedProgress, g_p2, weaponColor);
            float r2 = ((c2 >> 16) & 0xFF) / 255.0f;
            float g2 = ((c2 >> 8) & 0xFF) / 255.0f;
            float b2 = (c2 & 0xFF) / 255.0f;

            int c3 = sampleAnimatedColor(particle.layer.color(), clampedProgress, g_p3, weaponColor);
            float r3 = ((c3 >> 16) & 0xFF) / 255.0f;
            float g3 = ((c3 >> 8) & 0xFF) / 255.0f;
            float b3 = (c3 & 0xFF) / 255.0f;

            int c4 = sampleAnimatedColor(particle.layer.color(), clampedProgress, g_p4, weaponColor);
            float r4 = ((c4 >> 16) & 0xFF) / 255.0f;
            float g4 = ((c4 >> 8) & 0xFF) / 255.0f;
            float b4 = (c4 & 0xFF) / 255.0f;

            float sizeX = particle.size * 0.5f * particle.layer.scaleMultiplierX();
            float sizeY = particle.size * 0.5f * particle.layer.scaleMultiplierZ();
            if ("shrink_and_fade".equals(particle.layer.easeMode())) {
                sizeX *= (1.0f - progress * 0.5f);
                sizeY *= (1.0f - progress * 0.5f);
            } else if ("fadeAndShrink".equals(particle.layer.easeMode())) {
                sizeX *= (1.0f - progress);
                sizeY *= (1.0f - progress);
            } else if ("fadeAndGrow".equals(particle.layer.easeMode())) {
                sizeX *= (0.5f + progress * 1.5f);
                sizeY *= (0.5f + progress * 1.5f);
            }

            Vector3f viewDir = new Vector3f(particle.pos).sub(new Vector3f((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z));
            if (viewDir.lengthSquared() < 0.0001f) {
                viewDir.set(0, 0, 1);
            } else {
                viewDir.normalize();
            }

            Vector3f right;
            Vector3f up;

            if (particle.screenAligned) {
                Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
                right = new Vector3f(camera.getLeftVector()).mul(-1.0f);
                up = new Vector3f(camera.getUpVector());
            } else {
                Vector3f rawMoveDir = new Vector3f(particle.moveDir);
                if (rawMoveDir.lengthSquared() < 0.0001f) {
                    rawMoveDir.set(1, 0, 0);
                } else {
                    rawMoveDir.normalize();
                }

                Vector3f planeDir = new Vector3f(rawMoveDir).sub(new Vector3f(viewDir).mul(rawMoveDir.dot(viewDir)));

                if (planeDir.lengthSquared() > 0.05f) {
                    right = planeDir.normalize();
                    up = new Vector3f(viewDir).cross(right).normalize();
                } else {
                    Vector3f worldUp = new Vector3f(0, 1, 0);
                    up = new Vector3f(worldUp).sub(new Vector3f(viewDir).mul(worldUp.dot(viewDir)));
                    if (up.lengthSquared() < 0.0001f) {
                        up.set(0, 0, 1);
                    } else {
                        up.normalize();
                    }
                    right = new Vector3f(up).cross(viewDir).normalize();
                }
            }

            Vector3f p1 = new Vector3f(particle.pos).add(new Vector3f(right).mul(-sizeX)).add(new Vector3f(up).mul(-sizeY));
            Vector3f p2 = new Vector3f(particle.pos).add(new Vector3f(right).mul(sizeX)).add(new Vector3f(up).mul(-sizeY));
            Vector3f p3 = new Vector3f(particle.pos).add(new Vector3f(right).mul(sizeX)).add(new Vector3f(up).mul(sizeY));
            Vector3f p4 = new Vector3f(particle.pos).add(new Vector3f(right).mul(-sizeX)).add(new Vector3f(up).mul(sizeY));

            List<RenderType> renderTypes = ModRenderTypes.getTrailRenderTypes(particle.texture, particle.layer.blendMode(), particle.layer.opacity(), particle.layer.distortion());
            for (RenderType renderType : renderTypes) {
                VertexConsumer consumer;
                if (shadersActive && (particle.layer.hasDistortion() || ModRenderTypes.isDistortionBlendMode(particle.layer.blendMode()))) {
                    consumer = DistortionDirectMeshHelper.createRecordingConsumer(particle.texture, particle.layer.opacity(), particle.layer.blendMode(), particle.layer.distortion());
                } else {
                    usedRenderTypes.add(renderType);
                    consumer = bufferSource.getBuffer(renderType);
                }

                consumer.addVertex(poseStack.last().pose(), p1.x - (float)cameraPos.x, p1.y - (float)cameraPos.y, p1.z - (float)cameraPos.z)
                        .setColor(r1, g1, b1, alpha).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
                consumer.addVertex(poseStack.last().pose(), p2.x - (float)cameraPos.x, p2.y - (float)cameraPos.y, p2.z - (float)cameraPos.z)
                        .setColor(r2, g2, b2, alpha).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
                consumer.addVertex(poseStack.last().pose(), p3.x - (float)cameraPos.x, p3.y - (float)cameraPos.y, p3.z - (float)cameraPos.z)
                        .setColor(r3, g3, b3, alpha).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
                consumer.addVertex(poseStack.last().pose(), p4.x - (float)cameraPos.x, p4.y - (float)cameraPos.y, p4.z - (float)cameraPos.z)
                        .setColor(r4, g4, b4, alpha).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
            }
        }

        // --- Sparks ---
        sparkInstances.removeIf(s -> (now - s.startTime) > s.lifetime);

        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Quaternionf billboardRotation = new Quaternionf(camera.rotation());

        for (SparkInstance spark : sparkInstances) {
            float dt = Math.clamp((now - spark.lastTime) / 50.0f, 0.0f, 2.0f);
            spark.lastTime = now;

            spark.pos.add(new Vector3f(spark.vel).mul(dt));
            spark.vel.y -= spark.gravity * dt;
            spark.vel.mul((float) Math.pow(spark.damping, dt));

            float progress = Math.clamp((now - spark.startTime) / (float) spark.lifetime, 0.0f, 1.0f);

            float lengthScale;
            if ("linear".equals(spark.easeMode)) {
                lengthScale = 1.0f - progress;
            } else if ("fadeAndGrow".equals(spark.easeMode)) {
                lengthScale = 0.5f + progress * 1.5f;
            } else {
                lengthScale = 1.0f - (progress * progress);
            }

            float currentLength = spark.initialLength * lengthScale;
            float currentWidth = spark.width;

            float halfWidth = currentWidth / 2.0f;
            float halfLength = currentLength / 2.0f;

            Quaternionf rot = new Quaternionf(billboardRotation);
            Vector3f velDir = new Vector3f(spark.vel);
            if (velDir.lengthSquared() > 0.00001f) {
                Quaternionf inverseCamRotation = new Quaternionf(rot).invert();
                velDir.rotate(inverseCamRotation);
                float angle = (float) Mth.atan2(velDir.y, velDir.x);
                rot.rotateZ(angle - (float) (Math.PI / 2.0));
            }

            Vector3f[] vertices = new Vector3f[]{
                    new Vector3f(-halfWidth + (halfWidth * spark.baseSkew), -halfLength, 0.0f),
                    new Vector3f( halfWidth + (halfWidth * spark.baseSkew), -halfLength, 0.0f),
                    new Vector3f( halfWidth + (halfWidth * spark.topSkew),   halfLength, 0.0f),
                    new Vector3f(-halfWidth + (halfWidth * spark.topSkew),   halfLength, 0.0f)
            };

            for (Vector3f vertex : vertices) {
                vertex.rotate(rot);
            }

            float alpha;
            if ("linear".equals(spark.easeMode)) {
                alpha = 1.0f - progress;
            } else {
                alpha = 1.0f - (progress * progress);
            }
            if (alpha <= 0.001f) continue;

            int sampledColor = sampleAnimatedColor(spark.color, progress, 0.5f, spark.weaponColor);
            float r = ((sampledColor >> 16) & 0xFF) / 255.0f;
            float g = ((sampledColor >> 8) & 0xFF) / 255.0f;
            float b = (sampledColor & 0xFF) / 255.0f;

            List<RenderType> renderTypes = ModRenderTypes.getTrailRenderTypes(spark.texture, spark.blendMode, 1.0f);
            for (RenderType renderType : renderTypes) {
                VertexConsumer consumer;
                if (shadersActive && ModRenderTypes.isDistortionBlendMode(spark.blendMode)) {
                    consumer = DistortionDirectMeshHelper.createRecordingConsumer(spark.texture, 1.0f);
                } else {
                    usedRenderTypes.add(renderType);
                    consumer = bufferSource.getBuffer(renderType);
                }

                consumer.addVertex(poseStack.last().pose(), spark.pos.x + vertices[0].x - (float)cameraPos.x, spark.pos.y + vertices[0].y - (float)cameraPos.y, spark.pos.z + vertices[0].z - (float)cameraPos.z)
                        .setColor(r, g, b, alpha).setUv(0.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
                consumer.addVertex(poseStack.last().pose(), spark.pos.x + vertices[1].x - (float)cameraPos.x, spark.pos.y + vertices[1].y - (float)cameraPos.y, spark.pos.z + vertices[1].z - (float)cameraPos.z)
                        .setColor(r, g, b, alpha).setUv(1.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
                consumer.addVertex(poseStack.last().pose(), spark.pos.x + vertices[2].x - (float)cameraPos.x, spark.pos.y + vertices[2].y - (float)cameraPos.y, spark.pos.z + vertices[2].z - (float)cameraPos.z)
                        .setColor(r, g, b, alpha).setUv(1.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
                consumer.addVertex(poseStack.last().pose(), spark.pos.x + vertices[3].x - (float)cameraPos.x, spark.pos.y + vertices[3].y - (float)cameraPos.y, spark.pos.z + vertices[3].z - (float)cameraPos.z)
                        .setColor(r, g, b, alpha).setUv(0.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
            }
        }

        // --- Surface Trail Particles ---
        surfaceTrailInstances.removeIf(p -> p.sealTime != -1 && (now - p.sealTime) > 500 * p.layer.durationMultiplier());

        for (SurfaceTrailInstance particle : surfaceTrailInstances) {
            long lifetime = (long)(500 * particle.layer.durationMultiplier());
            float progress = 0.0f;
            
            if (particle.sealTime != -1) {
                float age = now - particle.sealTime;
                progress = Math.clamp(age / (float)lifetime, 0.0f, 1.0f);
            }

            float alpha = 1.0f;
            if (particle.sealTime != -1) {
                if ("fade".equals(particle.layer.easeMode())) {
                    alpha = 1.0f - (progress * progress);
                } else if ("shrink_and_fade".equals(particle.layer.easeMode()) || "fadeAndShrink".equals(particle.layer.easeMode()) || "fadeAndGrow".equals(particle.layer.easeMode())) {
                    alpha = 1.0f - (progress * progress);
                } else {
                    alpha = 1.0f - progress;
                }
            }
            if (!particle.layer.hasDistortion() && !"distortion".equalsIgnoreCase(particle.layer.blendMode()) && !"refraction".equalsIgnoreCase(particle.layer.blendMode())) {
                alpha *= particle.layer.opacity();
            }
            if (alpha <= 0) continue;

            List<RenderType> renderTypes = ModRenderTypes.getTrailRenderTypes(particle.texture, particle.layer.blendMode(), particle.layer.opacity(), particle.layer.distortion());
            for (RenderType renderType : renderTypes) {
                VertexConsumer consumer;
                if (shadersActive && (particle.layer.hasDistortion() || ModRenderTypes.isDistortionBlendMode(particle.layer.blendMode()))) {
                    consumer = DistortionDirectMeshHelper.createRecordingConsumer(particle.texture, particle.layer.opacity(), particle.layer.blendMode(), particle.layer.distortion());
                } else {
                    usedRenderTypes.add(renderType);
                    consumer = bufferSource.getBuffer(renderType);
                }

                for (SurfaceTrailSegment seg : particle.segments) {
                    int c = particle.color != -1 ? particle.color : seg.color;
                    float cr = ((c >> 16) & 0xFF) / 255.0f;
                    float cg = ((c >> 8) & 0xFF) / 255.0f;
                    float cb = (c & 0xFF) / 255.0f;
                    Vector3f cutDir = new Vector3f(seg.p2).sub(seg.p1);
                    float length = cutDir.length();
                    if (length < 0.0001f) continue;
                    cutDir.normalize();

                    float halfLength = length * 0.5f;
                    float halfThickness = particle.sliceThickness * 0.5f * particle.layer.scaleMultiplier();

                    if (particle.sealTime != -1) {
                        if ("fadeAndShrink".equals(particle.layer.easeMode())) {
                            halfThickness *= (1.0f - progress);
                        } else if ("fadeAndGrow".equals(particle.layer.easeMode())) {
                            halfThickness *= (0.5f + progress * 1.5f);
                        }
                    }

                    Vector3f normal = new Vector3f(seg.faceNormal);
                    Vector3f perpDir = new Vector3f(normal).cross(cutDir);
                    if (perpDir.lengthSquared() < 0.0001f) {
                        perpDir.set(0, 1, 0);
                    } else {
                        perpDir.normalize();
                    }

                    Vector3f offset = new Vector3f(normal).mul(0.01f);
                    Vector3f center = new Vector3f(seg.p1).add(seg.p2).mul(0.5f).add(offset);

                    Vector3f p1 = new Vector3f(center).add(new Vector3f(cutDir).mul(-halfLength)).add(new Vector3f(perpDir).mul(-halfThickness));
                    Vector3f p2 = new Vector3f(center).add(new Vector3f(cutDir).mul(halfLength)).add(new Vector3f(perpDir).mul(-halfThickness));
                    Vector3f p3 = new Vector3f(center).add(new Vector3f(cutDir).mul(halfLength)).add(new Vector3f(perpDir).mul(halfThickness));
                    Vector3f p4 = new Vector3f(center).add(new Vector3f(cutDir).mul(-halfLength)).add(new Vector3f(perpDir).mul(halfThickness));

                    float totalLength = particle.currentV > 0.0001f ? particle.currentV : 1.0f;
                    float mappedV1 = seg.v1 / totalLength;
                    float mappedV2 = seg.v2 / totalLength;

                    consumer.addVertex(poseStack.last().pose(), p1.x - (float)cameraPos.x, p1.y - (float)cameraPos.y, p1.z - (float)cameraPos.z)
                            .setColor(cr, cg, cb, alpha).setUv(mappedV1, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
                    consumer.addVertex(poseStack.last().pose(), p2.x - (float)cameraPos.x, p2.y - (float)cameraPos.y, p2.z - (float)cameraPos.z)
                            .setColor(cr, cg, cb, alpha).setUv(mappedV2, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
                    consumer.addVertex(poseStack.last().pose(), p3.x - (float)cameraPos.x, p3.y - (float)cameraPos.y, p3.z - (float)cameraPos.z)
                            .setColor(cr, cg, cb, alpha).setUv(mappedV2, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
                    consumer.addVertex(poseStack.last().pose(), p4.x - (float)cameraPos.x, p4.y - (float)cameraPos.y, p4.z - (float)cameraPos.z)
                            .setColor(cr, cg, cb, alpha).setUv(mappedV1, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
                }
            }
        }

        thrustTrails.removeIf(trail -> (now - trail.startTime) > (trail.lifetime * 2L));
        for (ThrustTrailInstance thrust : thrustTrails) {
            TrailRenderingHelper.renderThrustTrail(poseStack, bufferSource, cameraPos, thrust, now, usedRenderTypes);
        }

        ShockwaveDistortionHelper.render(poseStack, bufferSource, cameraPos, now, shadersActive, usedRenderTypes);

        for (RenderType rt : usedRenderTypes) {
            bufferSource.endBatch(rt);
        }

        poseStack.popPose();
    }


    /**
     * Centripetal Catmull-Rom spline interpolation (alpha = 0.5).
     * Mathematically eliminates cusps, self-intersections, and overshoot kinks across non-uniform point spacing,
     * maintaining smooth circular curvature without collapsing into linear segments.
     */
    private static Vector3f safeCatmullRom(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float t) {
        return TrailRenderingHelper.centripetalCatmullRom(p0, p1, p2, p3, t);
    }
}