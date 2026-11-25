package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.hackersandslashers.HackersAndSlashers;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;


/**
 * Analyzes weapon item textures to extract blade boundaries and dominant color.
 * Results are cached per Item type.
 *
 * <p>The heuristic uses a <b>color-contrast-dominant</b> approach (80% color / 20% structure)
 * and walks from the weapon tip inward to correctly handle weapons with dual guards.</p>
 */
public class WeaponAnalyzerCache {

    /**
     * Represents a multi-stop color gradient along the blade from base to tip.
     */
    public static class BladeColorProfile {
        /** Colors along the blade from base (0.0) to tip (1.0). */
        public final List<Integer> colors;

        /** Normalized gradient stop positions matching each color in [0.0 .. 1.0]. */
        public final List<Float> positions;

        /** Dominant blade body color (darker/weighty). */
        public final int darkBodyColor;

        /** Peak brightness/saturation color at the tip. */
        public final int brightTipColor;

        public BladeColorProfile(List<Integer> colors, List<Float> positions, int darkBodyColor, int brightTipColor) {
            this.colors = (colors != null && !colors.isEmpty()) ? List.copyOf(colors) : List.of(darkBodyColor);
            this.positions = (positions != null && !positions.isEmpty()) ? List.copyOf(positions) : List.of(0.0f);
            this.darkBodyColor = darkBodyColor;
            this.brightTipColor = brightTipColor;
        }

        public static BladeColorProfile single(int color) {
            return new BladeColorProfile(List.of(color), List.of(0.0f), color, color);
        }
    }

    public static class WeaponAnalysis {
        /** Dominant weapon color (ARGB packed int). */
        public final int color;

        /** Multi-stop vertical color gradient profile extracted from blade texture. */
        public final BladeColorProfile colorProfile;

        /** Trail blade start ratio (0.0 = weapon bottom, 1.0 = weapon tip). */
        public final float bladeStartRatio;

        /** Trail blade end ratio — always 1.0 (tip). */
        public final float bladeEndRatio;

        /** Hitbox start ratio — always 0.0 (full weapon bottom). */
        public final float weaponStartRatio;

        /** Hitbox end ratio — always 1.0 (full weapon tip). */
        public final float weaponEndRatio;

        /** Model scale factor derived from BakedModel transforms. */
        public final float modelScale;

        /** Model physical length derived from BakedQuad bounds. */
        public final float modelLength;

        public final float[] modelBounds;

        /** Quad-space blade base position [0..1] aligned to the physical texture/mesh contour. */
        public final Vector3f quadBladeBase;

        /** Quad-space blade tip position [0..1] aligned to the physical texture/mesh contour. */
        public final Vector3f quadBladeTip;

        /** Quad-space full model base position [0..1] at the extreme pommel/root (ratio 0.0). */
        public final Vector3f quadFullBase;

        /** Quad-space full model tip position [0..1] at the extreme tip (ratio 1.0). */
        public final Vector3f quadFullTip;

        public WeaponAnalysis(int color, float bladeStartRatio, float bladeEndRatio, float modelScale, float modelLength, float[] modelBounds) {
            this(color, bladeStartRatio, bladeEndRatio, modelScale, modelLength, modelBounds, null, null);
        }

        public WeaponAnalysis(int color, float bladeStartRatio, float bladeEndRatio, float modelScale, float modelLength, float[] modelBounds, Vector3f quadBladeBase, Vector3f quadBladeTip) {
            this(color, bladeStartRatio, bladeEndRatio, modelScale, modelLength, modelBounds, quadBladeBase, quadBladeTip, null, null);
        }

        public WeaponAnalysis(int color, float bladeStartRatio, float bladeEndRatio, float modelScale, float modelLength, float[] modelBounds, Vector3f quadBladeBase, Vector3f quadBladeTip, Vector3f quadFullBase, Vector3f quadFullTip) {
            this(color, bladeStartRatio, bladeEndRatio, modelScale, modelLength, modelBounds, quadBladeBase, quadBladeTip, quadFullBase, quadFullTip, BladeColorProfile.single(color));
        }

        public WeaponAnalysis(int color, float bladeStartRatio, float bladeEndRatio, float modelScale, float modelLength, float[] modelBounds, Vector3f quadBladeBase, Vector3f quadBladeTip, Vector3f quadFullBase, Vector3f quadFullTip, BladeColorProfile colorProfile) {
            this.color = color;
            this.bladeStartRatio = bladeStartRatio;
            this.bladeEndRatio = bladeEndRatio;
            this.weaponStartRatio = 0.0f;
            this.weaponEndRatio = 1.0f;
            this.modelScale = modelScale;
            this.modelLength = modelLength;
            this.modelBounds = modelBounds;
            this.quadBladeBase = quadBladeBase;
            this.quadBladeTip = quadBladeTip;
            this.quadFullBase = quadFullBase != null ? quadFullBase : (quadBladeBase != null ? quadBladeBase : new Vector3f(0.0f, 0.0f, 0.5f));
            this.quadFullTip = quadFullTip != null ? quadFullTip : (quadBladeTip != null ? quadBladeTip : new Vector3f(1.0f, 1.0f, 0.5f));
            this.colorProfile = colorProfile != null ? colorProfile : BladeColorProfile.single(color);
        }
    }

    private static final Map<Item, WeaponAnalysis> CACHE = new HashMap<>();
    private static final WeaponAnalysis DEFAULT_ANALYSIS = new WeaponAnalysis(
            0xFFFFFFFF, 0.1f, 1.0f, 1.0f, 1.5f, new float[]{1.0f, 1.0f, 0.0625f},
            new Vector3f(0.2f, 0.2f, 0.5f), new Vector3f(1.0f, 1.0f, 0.5f),
            new Vector3f(0.0f, 0.0f, 0.5f), new Vector3f(1.0f, 1.0f, 0.5f),
            BladeColorProfile.single(0xFFFFFFFF)
    );

    public static WeaponAnalysis getAnalysis(ItemStack stack) {
        if (stack.isEmpty()) return DEFAULT_ANALYSIS;

        Item item = stack.getItem();

        if (CACHE.containsKey(item)) {
            return CACHE.get(item);
        }

        try {
            BakedModel debugModel = Minecraft.getInstance().getItemRenderer().getModel(stack, null, null, 0);
            boolean isCustom = debugModel.isCustomRenderer();

            WeaponAnalysis analysis = performHeuristicAnalysis(stack);
            CACHE.put(item, analysis);
            return analysis;
        } catch (Exception e) {
            CACHE.put(item, DEFAULT_ANALYSIS);
            return DEFAULT_ANALYSIS;
        }
    }

    public static int getItemColor(ItemStack stack) {
        return getAnalysis(stack).color;
    }

    /**
     * Invalidates the cache. Call when resource packs change.
     */
    public static void clearCache() {
        CACHE.clear();
    }

    // --- Core Heuristic ---

    private static WeaponAnalysis performHeuristicAnalysis(ItemStack stack) {
        var mc = Minecraft.getInstance();

        // --- Extract tint color ---
        int tintColor = mc.getItemColors().getColor(stack, 0);
        int finalColor = 0xFFFFFFFF;

        if (tintColor != -1 && tintColor != 0xFFFFFFFF) {
            finalColor = (255 << 24) | tintColor;
        }

        // --- Get BakedModel and extract scale/bounds ---
        BakedModel model = mc.getItemRenderer().getModel(stack, null, null, 0);
        float modelScale = extractModelScale(model);
        RandomSource random = RandomSource.create();
        float[] bounds = extractModelBounds(model, random);
        
        float dx = bounds[0];
        float dy = bounds[1];
        float dz = bounds[2];
        
        // Default to max dimension for 3D models (prevents thickness from inflating length, fixes mace)
        float modelLength = Math.max(dx, Math.max(dy, dz));

        // --- Get texture sprite ---
        TextureAtlasSprite sprite = null;
        if (!model.isCustomRenderer()) {
            List<BakedQuad> quads = model.getQuads(null, null, random);

            if (quads.isEmpty()) {
                quads = model.getQuads(null, Direction.NORTH, random);
            }

            if (!quads.isEmpty()) {
                sprite = quads.get(0).getSprite();
            }
        }
        
        if (sprite == null) {
            sprite = model.getParticleIcon();
        }

        if (sprite == null || sprite.contents() == null) {
            return new WeaponAnalysis(finalColor, 0.1f, 1.0f, modelScale, modelLength, new float[]{dx, dy, dz});
        }

        NativeImage image = sprite.contents().getOriginalImage();
        if (image == null) {
            return new WeaponAnalysis(finalColor, 0.1f, 1.0f, modelScale, modelLength, new float[]{dx, dy, dz});
        }

        int width = image.getWidth();
        int height = image.getHeight();
        int numSlices = width + height - 1;

        // Per-slice data: thickness, color components, HSB values
        int[] thickness = new int[numSlices];
        float[] sliceHue = new float[numSlices];
        float[] sliceSaturation = new float[numSlices];
        float[] sliceBrightness = new float[numSlices];
        long[] sliceR = new long[numSlices];
        long[] sliceG = new long[numSlices];
        long[] sliceB = new long[numSlices];

        long rTotal = 0, gTotal = 0, bTotal = 0;
        int pixelCount = 0;

        int minSlice = numSlices;
        int maxSlice = -1;
        int tipSumX = 0;
        int tipSumY = 0;
        int tipCount = 0;
        int maxTipSlice = -1;

        // --- Pass 1: Collect per-slice color and thickness data ---
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                int pixel = image.getPixelRGBA(x, y);

                int alpha = (pixel >> 24) & 0xFF;
                if (alpha < 20) continue;

                int blue  = (pixel >> 16) & 0xFF;
                int green = (pixel >> 8)  & 0xFF;
                int red   = (pixel >> 0)  & 0xFF;

                if ((red + green + blue) < 10) continue;

                // Anti-diagonal slice: bottom-left (0, height-1) to top-right (width-1, 0)
                int slice = x + (height - 1 - y);

                thickness[slice]++;

                if (slice > maxTipSlice) {
                    maxTipSlice = slice;
                    tipSumX = x;
                    tipSumY = y;
                    tipCount = 1;
                } else if (slice == maxTipSlice) {
                    tipSumX += x;
                    tipSumY += y;
                    tipCount++;
                }

                // Accumulate RGB for per-slice HSB calculation
                float[] hsb = rgbToHsb(red, green, blue);
                sliceHue[slice] += hsb[0];
                sliceSaturation[slice] += hsb[1];
                sliceBrightness[slice] += hsb[2];

                sliceR[slice] += red;
                sliceG[slice] += green;
                sliceB[slice] += blue;

                rTotal += red;
                gTotal += green;
                bTotal += blue;
                pixelCount++;

                if (slice < minSlice) minSlice = slice;
                if (slice > maxSlice) maxSlice = slice;
            }
        }

        if (pixelCount == 0) return new WeaponAnalysis(finalColor, 0.1f, 1.0f, modelScale, modelLength, new float[]{dx, dy, dz});

        // --- Compute average color ---
        if (finalColor == 0xFFFFFFFF) {
            int avgR = Math.min(255, (int)((rTotal / pixelCount) * 1.1));
            int avgG = Math.min(255, (int)((gTotal / pixelCount) * 1.1));
            int avgB = Math.min(255, (int)((bTotal / pixelCount) * 1.1));
            finalColor = (255 << 24) | (avgR << 16) | (avgG << 8) | avgB;
        }

        // --- Calculate true visual model length ---
        // Identify if it's a standard 2D generated item (1x1 bounds, 0.0625 thick)
        boolean is2DGenerated = (Math.abs(dx - 1.0f) < 0.05f && Math.abs(dy - 1.0f) < 0.05f && Math.abs(dz - 0.0625f) < 0.05f) ||
                                (Math.abs(dx - 1.0f) < 0.05f && Math.abs(dz - 1.0f) < 0.05f && Math.abs(dy - 0.0625f) < 0.05f) ||
                                (Math.abs(dy - 1.0f) < 0.05f && Math.abs(dz - 1.0f) < 0.05f && Math.abs(dx - 0.0625f) < 0.05f);

        if (is2DGenerated && numSlices > 1) {
            float fraction = (maxSlice - minSlice) / (float) (numSlices - 1);
            modelLength = 1.414f * fraction; // 2D diagonal
        } else if (!is2DGenerated) {
            // For 3D models (like greatsword/mace), the bounding box already perfectly represents the mesh.
            // We use max(dx, dy, dz) which we already set as the default modelLength.
        }

        // Safety fallback: if the detected modelLength is suspiciously small, the BakedModel quads
        // likely don't represent the full visual model (common with modded items that use partial geometry).
        // A standard 2D 16x16 item has a diagonal of ~1.0-1.4, so anything below 0.5 is an outlier.
        final float MIN_RELIABLE_LENGTH = 0.5f;
        final float REFERENCE_LENGTH = 1.0f;
        if (modelLength < MIN_RELIABLE_LENGTH) {
            String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            HackersAndSlashers.LOGGER.debug("Item '{}' has unreliable modelLength={}, falling back to reference length {}",
                    itemId, String.format("%.4f", modelLength), REFERENCE_LENGTH);
            modelLength = REFERENCE_LENGTH;
        }

        // --- Normalize per-slice HSB ---
        for (int s = minSlice; s <= maxSlice; s++) {
            if (thickness[s] > 0) {
                sliceHue[s] /= thickness[s];
                sliceSaturation[s] /= thickness[s];
                sliceBrightness[s] /= thickness[s];
            }
        }

        // --- Pass 2: Walk from tip inward to find blade boundary via color contrast ---
        float bladeStartRatio = findBladeStartByColorContrast(
                thickness, sliceHue, sliceSaturation, sliceBrightness,
                minSlice, maxSlice
        );

        bladeStartRatio = Math.max(0.15f, Math.min(0.45f, bladeStartRatio));

        boolean isStaff = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().contains("staff");
        if (isStaff) {
            bladeStartRatio = 0.5f;
            modelLength *= 0.85f;
        }

        int bladeStartSlice = minSlice + Math.round((maxSlice - minSlice) * bladeStartRatio);
        BladeColorProfile colorProfile = extractBladeColorProfile(
                image, width, height, thickness, sliceR, sliceG, sliceB,
                bladeStartSlice, maxSlice, finalColor
        );

        Vector3f quadBladeBase = null;
        Vector3f quadBladeTip = null;
        Vector3f quadFullBase = null;
        Vector3f quadFullTip = null;

        if (is2DGenerated && tipCount > 0 && maxSlice > minSlice) {
            float avgTipX = (float) tipSumX / tipCount;
            float avgTipY = (float) tipSumY / tipCount;

            float quadTipX = (avgTipX + 0.5f) / (float) width;
            float quadTipY = ((height - 1 - avgTipY) + 0.5f) / (float) height;
            float quadTipZ = 0.5f;
            quadBladeTip = new Vector3f(quadTipX, quadTipY, quadTipZ);
            quadFullTip = new Vector3f(quadTipX, quadTipY, quadTipZ);

            int targetBaseSlice = minSlice + Math.round((maxSlice - minSlice) * bladeStartRatio);
            int baseSumX = 0;
            int baseSumY = 0;
            int baseCount = 0;

            for (int radius = 0; radius <= 2 && baseCount == 0; radius++) {
                for (int x = 0; x < width; x++) {
                    for (int y = 0; y < height; y++) {
                        int pixel = image.getPixelRGBA(x, y);
                        if (((pixel >> 24) & 0xFF) < 20) continue;
                        int s = x + (height - 1 - y);
                        if (Math.abs(s - targetBaseSlice) <= radius) {
                            baseSumX += x;
                            baseSumY += y;
                            baseCount++;
                        }
                    }
                }
            }

            if (baseCount > 0) {
                float avgBaseX = (float) baseSumX / baseCount;
                float avgBaseY = (float) baseSumY / baseCount;
                float quadBaseX = (avgBaseX + 0.5f) / (float) width;
                float quadBaseY = ((height - 1 - avgBaseY) + 0.5f) / (float) height;
                float quadBaseZ = 0.5f;
                quadBladeBase = new Vector3f(quadBaseX, quadBaseY, 0.5f);
            } else {
                quadBladeBase = new Vector3f(0.2f, 0.2f, 0.5f);
            }

            // Extract root (pommel) at minSlice for entire weapon model motion trail
            int rootSumX = 0;
            int rootSumY = 0;
            int rootCount = 0;

            for (int radius = 0; radius <= 2 && rootCount == 0; radius++) {
                for (int x = 0; x < width; x++) {
                    for (int y = 0; y < height; y++) {
                        int pixel = image.getPixelRGBA(x, y);
                        if (((pixel >> 24) & 0xFF) < 20) continue;
                        int s = x + (height - 1 - y);
                        if (Math.abs(s - minSlice) <= radius) {
                            rootSumX += x;
                            rootSumY += y;
                            rootCount++;
                        }
                    }
                }
            }

            if (rootCount > 0) {
                float avgRootX = (float) rootSumX / rootCount;
                float avgRootY = (float) rootSumY / rootCount;
                float quadRootX = (avgRootX + 0.5f) / (float) width;
                float quadRootY = ((height - 1 - avgRootY) + 0.5f) / (float) height;
                quadFullBase = new Vector3f(quadRootX, quadRootY, 0.5f);
            } else {
                quadFullBase = new Vector3f(0.0f, 0.0f, 0.5f);
            }
        } else if (!is2DGenerated && model != null) {
            Vector3f[] endpoints3D = extract3DModelEndpoints(model, random, bladeStartRatio);
            if (endpoints3D != null && endpoints3D.length >= 4) {
                quadBladeBase = endpoints3D[0];
                quadBladeTip = endpoints3D[1];
                quadFullBase = endpoints3D[2];
                quadFullTip = endpoints3D[3];
            } else if (endpoints3D != null && endpoints3D.length == 2) {
                quadBladeBase = endpoints3D[0];
                quadBladeTip = endpoints3D[1];
                quadFullBase = endpoints3D[0];
                quadFullTip = endpoints3D[1];
            }
        }

        return new WeaponAnalysis(finalColor, bladeStartRatio, 1.0f, modelScale, modelLength, new float[]{dx, dy, dz}, quadBladeBase, quadBladeTip, quadFullBase, quadFullTip, colorProfile);
    }

    /**
     * Extracts a multi-stop vertical color gradient profile along the weapon blade.
     * Evaluates peak brightness/saturation at the tip, representative dark tone for the body,
     * and auto-detects multi-color blade zones (e.g. rainbow, multi-material weapons).
     */
    private static BladeColorProfile extractBladeColorProfile(
            NativeImage image, int width, int height,
            int[] thickness, long[] sliceR, long[] sliceG, long[] sliceB,
            int bladeStartSlice, int bladeEndSlice, int fallbackColor
    ) {
        if (bladeEndSlice <= bladeStartSlice) {
            return BladeColorProfile.single(fallbackColor);
        }

        int bladeSpan = bladeEndSlice - bladeStartSlice;
        int tipThresholdSlice = bladeStartSlice + (int)(bladeSpan * 0.80f);

        // 1. Find brightest / most saturated specular tip pixel in the upper 20% of the blade
        int bestTipColor = fallbackColor;
        float maxTipScore = -1.0f;

        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                int pixel = image.getPixelRGBA(x, y);
                int alpha = (pixel >> 24) & 0xFF;
                if (alpha < 20) continue;

                int slice = x + (height - 1 - y);
                if (slice < tipThresholdSlice || slice > bladeEndSlice) continue;

                int b = (pixel >> 16) & 0xFF;
                int g = (pixel >> 8) & 0xFF;
                int r = pixel & 0xFF;
                if ((r + g + b) < 10) continue;

                float[] hsb = rgbToHsb(r, g, b);
                float saturation = hsb[1];
                float brightness = hsb[2];

                // Prioritizes vivid saturated edges and highlights, while valuing pure specular whites
                float tipScore = brightness * (1.0f + saturation * 1.5f);
                if (tipScore > maxTipScore) {
                    maxTipScore = tipScore;
                    bestTipColor = (0xFF << 24) | (r << 16) | (g << 8) | b;
                }
            }
        }

        // 2. Compute dark/weighted body color from lower 75% of blade
        long bodyR = 0, bodyG = 0, bodyB = 0;
        int bodyCount = 0;
        int bodyCutoffSlice = bladeStartSlice + (int)(bladeSpan * 0.75f);

        for (int s = bladeStartSlice; s <= bodyCutoffSlice; s++) {
            if (thickness[s] > 0) {
                bodyR += sliceR[s];
                bodyG += sliceG[s];
                bodyB += sliceB[s];
                bodyCount += thickness[s];
            }
        }

        int darkBodyColor;
        if (bodyCount > 0) {
            int avgR = (int)(bodyR / bodyCount);
            int avgG = (int)(bodyG / bodyCount);
            int avgB = (int)(bodyB / bodyCount);
            float[] bodyHsb = rgbToHsb(avgR, avgG, avgB);
            // If weapon is dark (obsidian/netherite/shadow), push it to deep black for dramatic contrast
            float darkFactor = (bodyHsb[2] < 0.45f) ? (0.35f + bodyHsb[2] * 0.5f) : 0.85f;
            int darkR = Math.clamp((int)(avgR * darkFactor), 0, 255);
            int darkG = Math.clamp((int)(avgG * darkFactor), 0, 255);
            int darkB = Math.clamp((int)(avgB * darkFactor), 0, 255);
            darkBodyColor = (0xFF << 24) | (darkR << 16) | (darkG << 8) | darkB;
        } else {
            darkBodyColor = fallbackColor;
        }

        // 3. Sample checkpoints along the blade to detect color variation (e.g. yellow base -> purple mid -> green tip)
        float[] sampleFractions = new float[]{0.05f, 0.35f, 0.65f, 0.85f};
        int[] checkpointColors = new int[sampleFractions.length];

        for (int i = 0; i < sampleFractions.length; i++) {
            int targetSlice = bladeStartSlice + Math.round(bladeSpan * sampleFractions[i]);
            // Search nearby slice if empty
            int foundSlice = -1;
            for (int rad = 0; rad <= 3; rad++) {
                int s1 = targetSlice + rad;
                if (s1 <= bladeEndSlice && thickness[s1] > 0) { foundSlice = s1; break; }
                int s2 = targetSlice - rad;
                if (s2 >= bladeStartSlice && thickness[s2] > 0) { foundSlice = s2; break; }
            }
            if (foundSlice >= 0 && thickness[foundSlice] > 0) {
                int cr = (int)(sliceR[foundSlice] / thickness[foundSlice]);
                int cg = (int)(sliceG[foundSlice] / thickness[foundSlice]);
                int cb = (int)(sliceB[foundSlice] / thickness[foundSlice]);
                checkpointColors[i] = (0xFF << 24) | (cr << 16) | (cg << 8) | cb;
            } else {
                checkpointColors[i] = darkBodyColor;
            }
        }

        // Measure color diversity between checkpoints
        float maxDistance = 0.0f;
        for (int i = 0; i < checkpointColors.length; i++) {
            for (int j = i + 1; j < checkpointColors.length; j++) {
                maxDistance = Math.max(maxDistance, colorDistance(checkpointColors[i], checkpointColors[j]));
            }
        }

        // If weapon has multi-colored blade regions (distance threshold > 0.22)
        if (maxDistance > 0.22f) {
            List<Integer> colors = new ArrayList<>();
            List<Float> positions = new ArrayList<>();

            colors.add(checkpointColors[0]);
            positions.add(0.0f);

            colors.add(checkpointColors[1]);
            positions.add(0.35f);

            colors.add(checkpointColors[2]);
            positions.add(0.65f);

            colors.add(checkpointColors[3]);
            positions.add(0.85f);

            colors.add(bestTipColor);
            positions.add(1.0f);

            return new BladeColorProfile(colors, positions, darkBodyColor, bestTipColor);
        }

        // Monochromatic / standard weapon: Option A (90% dark body + 10-15% bright glowing tip)
        List<Integer> colors = List.of(darkBodyColor, darkBodyColor, bestTipColor);
        List<Float> positions = List.of(0.0f, 0.85f, 1.0f);
        return new BladeColorProfile(colors, positions, darkBodyColor, bestTipColor);
    }

    private static float colorDistance(int c1, int c2) {
        float r1 = ((c1 >> 16) & 0xFF) / 255.0f;
        float g1 = ((c1 >> 8) & 0xFF) / 255.0f;
        float b1 = (c1 & 0xFF) / 255.0f;

        float r2 = ((c2 >> 16) & 0xFF) / 255.0f;
        float g2 = ((c2 >> 8) & 0xFF) / 255.0f;
        float b2 = (c2 & 0xFF) / 255.0f;

        float dr = r1 - r2;
        float dg = g1 - g2;
        float db = b1 - b2;
        return (float) Math.sqrt(dr * dr + dg * dg + db * db);
    }

    /**
     * Finds the boundary between the blade and the handle/hilt.
     * Evaluates color shift in the lower portion of the weapon (<= 42% from base)
     * using the mid-blade reference color, ensuring that blade features like
     * specular white tips, runes, or multi-color gradients are not mistaken for the handle.
     */
    private static float findBladeStartByColorContrast(
            int[] thickness, float[] hue, float[] saturation, float[] brightness,
            int minSlice, int maxSlice) {

        if (maxSlice <= minSlice) return 0.20f;

        float range = maxSlice - minSlice;
        if (range < 2) return 0.20f;

        // Establish the mid-blade reference color from the 45% - 65% slice zone
        int refStart = minSlice + (int)(range * 0.45f);
        int refEnd = minSlice + (int)(range * 0.65f);

        float refHue = 0, refSat = 0, refBri = 0;
        int refSamples = 0;

        for (int s = refStart; s <= refEnd && s <= maxSlice; s++) {
            if (thickness[s] > 0) {
                refHue += hue[s];
                refSat += saturation[s];
                refBri += brightness[s];
                refSamples++;
            }
        }

        // Fallback: if mid-blade is empty, sample down from maxSlice
        if (refSamples == 0) {
            for (int s = maxSlice; s >= minSlice; s--) {
                if (thickness[s] > 0) {
                    refHue += hue[s];
                    refSat += saturation[s];
                    refBri += brightness[s];
                    refSamples++;
                    if (refSamples >= 3) break;
                }
            }
        }

        if (refSamples == 0) return 0.20f;

        refHue /= refSamples;
        refSat /= refSamples;
        refBri /= refSamples;

        // Walk downward from 42% toward minSlice to detect the true handle/crossguard transition
        int maxHandleSlice = minSlice + (int)(range * 0.42f);
        int consecutiveDifferent = 0;
        int bladeEndSlice = minSlice + (int)(range * 0.20f);

        final float HUE_THRESHOLD = 0.08f;       // ~30° in 0-1 range
        final float SATURATION_THRESHOLD = 0.25f;
        final float BRIGHTNESS_THRESHOLD = 0.30f;
        final int SUSTAINED_SLICES = 2;

        for (int s = maxHandleSlice; s >= minSlice; s--) {
            if (thickness[s] == 0) continue;

            float hueDelta = Math.abs(hue[s] - refHue);
            if (hueDelta > 0.5f) hueDelta = 1.0f - hueDelta;

            float satDelta = Math.abs(saturation[s] - refSat);
            float briDelta = Math.abs(brightness[s] - refBri);

            float colorScore = (hueDelta / HUE_THRESHOLD) * 0.4f
                             + (satDelta / SATURATION_THRESHOLD) * 0.4f
                             + (briDelta / BRIGHTNESS_THRESHOLD) * 0.2f;

            if (colorScore >= 1.0f) {
                consecutiveDifferent++;
                if (consecutiveDifferent >= SUSTAINED_SLICES) {
                    bladeEndSlice = s + SUSTAINED_SLICES;
                    break;
                }
            } else {
                consecutiveDifferent = 0;
            }
        }

        return Math.clamp((bladeEndSlice - minSlice) / range, 0.15f, 0.42f);
    }

    /**
     * Extracts the model scale from BakedModel transforms for third-person right hand.
     * Falls back to 1.0 if the transform is unavailable or identity.
     */
    private static float extractModelScale(BakedModel model) {
        try {
            var transforms = model.getTransforms();
            var transform = transforms.getTransform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND);

            Vector3f scale = transform.scale;
            // Use the average of the scale components (most items use uniform scale)
            float avg = (scale.x + scale.y + scale.z) / 3.0f;

            // Only apply if meaningfully different from default (items with no transform return identity)
            if (avg > 0.01f && Math.abs(avg - 1.0f) > 0.01f) {
                return avg;
            }
        } catch (Exception ignored) {
            // Some models may not have transforms configured
        }
        return 1.0f;
    }

    /**
     * Extracts the physical bounds (dx, dy, dz) of the model's bounding box.
     */
    private static float[] extractModelBounds(BakedModel model, RandomSource random) {
        if (model.isCustomRenderer()) {
            return new float[]{1.0f, 1.0f, 0.0625f}; // Default flat bounds
        }
        
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        boolean hasVertices = false;

        for (Direction d : new Direction[]{null, Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            List<BakedQuad> quads = model.getQuads(null, d, random);
            for (BakedQuad quad : quads) {
                int[] vertices = quad.getVertices();
                int vertexSize = vertices.length / 4;
                for (int i = 0; i < 4; i++) {
                    float x = Float.intBitsToFloat(vertices[i * vertexSize + 0]);
                    float y = Float.intBitsToFloat(vertices[i * vertexSize + 1]);
                    float z = Float.intBitsToFloat(vertices[i * vertexSize + 2]);
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (z < minZ) minZ = z;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                    if (z > maxZ) maxZ = z;
                    hasVertices = true;
                }
            }
        }

        if (hasVertices) {
            return new float[]{maxX - minX, maxY - minY, maxZ - minZ};
        }
        return new float[]{1.0f, 1.0f, 0.0625f}; // Fallback to standard 2D bounds
    }

    /**
     * Extracts precise 3D quad-space endpoints for custom Blockbench models along the primary axis.
     */
    private static Vector3f[] extract3DModelEndpoints(BakedModel model, RandomSource random, float bladeStartRatio) {
        if (model == null || model.isCustomRenderer()) return null;

        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        boolean hasVertices = false;

        for (Direction d : new Direction[]{null, Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            List<BakedQuad> quads = model.getQuads(null, d, random);
            for (BakedQuad quad : quads) {
                int[] vertices = quad.getVertices();
                int vertexSize = vertices.length / 4;
                for (int i = 0; i < 4; i++) {
                    float x = Float.intBitsToFloat(vertices[i * vertexSize + 0]);
                    float y = Float.intBitsToFloat(vertices[i * vertexSize + 1]);
                    float z = Float.intBitsToFloat(vertices[i * vertexSize + 2]);
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (z < minZ) minZ = z;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                    if (z > maxZ) maxZ = z;
                    hasVertices = true;
                }
            }
        }

        if (!hasVertices) return null;

        float dx = maxX - minX;
        float dy = maxY - minY;
        float dz = maxZ - minZ;

        Vector3f tip;
        Vector3f base;
        Vector3f fullBase;

        if (dy >= dx && dy >= dz) {
            float midX = (minX + maxX) * 0.5f;
            float midZ = (minZ + maxZ) * 0.5f;
            tip = new Vector3f(midX, maxY, midZ);
            base = new Vector3f(midX, minY + dy * bladeStartRatio, midZ);
            fullBase = new Vector3f(midX, minY, midZ);
        } else if (dz >= dx && dz >= dy) {
            float midX = (minX + maxX) * 0.5f;
            float midY = (minY + maxY) * 0.5f;
            tip = new Vector3f(midX, midY, maxZ);
            base = new Vector3f(midX, midY, minZ + dz * bladeStartRatio);
            fullBase = new Vector3f(midX, midY, minZ);
        } else {
            float midY = (minY + maxY) * 0.5f;
            float midZ = (minZ + maxZ) * 0.5f;
            tip = new Vector3f(maxX, midY, midZ);
            base = new Vector3f(minX + dx * bladeStartRatio, midY, midZ);
            fullBase = new Vector3f(minX, midY, midZ);
        }

        return new Vector3f[]{base, tip, fullBase, tip};
    }

    // --- Utility ---

    /**
     * Converts RGB (0-255 each) to HSB (0.0-1.0 each).
     */
    private static float[] rgbToHsb(int r, int g, int b) {
        float rf = r / 255.0f;
        float gf = g / 255.0f;
        float bf = b / 255.0f;

        float max = Math.max(rf, Math.max(gf, bf));
        float min = Math.min(rf, Math.min(gf, bf));
        float delta = max - min;

        // Brightness
        float brightness = max;

        // Saturation
        float saturation = (max == 0) ? 0 : delta / max;

        // Hue
        float hue = 0;
        if (delta > 0) {
            if (max == rf) {
                hue = ((gf - bf) / delta) % 6.0f;
            } else if (max == gf) {
                hue = ((bf - rf) / delta) + 2.0f;
            } else {
                hue = ((rf - gf) / delta) + 4.0f;
            }
            hue /= 6.0f;
            if (hue < 0) hue += 1.0f;
        }

        return new float[]{hue, saturation, brightness};
    }
}
