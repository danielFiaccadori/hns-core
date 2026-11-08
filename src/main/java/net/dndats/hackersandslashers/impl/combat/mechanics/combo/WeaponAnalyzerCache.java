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

    public static class WeaponAnalysis {
        /** Dominant weapon color (ARGB packed int). */
        public final int color;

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
        }
    }

    private static final Map<Item, WeaponAnalysis> CACHE = new HashMap<>();
    private static final WeaponAnalysis DEFAULT_ANALYSIS = new WeaponAnalysis(
            0xFFFFFFFF, 0.1f, 1.0f, 1.0f, 1.5f, new float[]{1.0f, 1.0f, 0.0625f},
            new Vector3f(0.2f, 0.2f, 0.5f), new Vector3f(1.0f, 1.0f, 0.5f),
            new Vector3f(0.0f, 0.0f, 0.5f), new Vector3f(1.0f, 1.0f, 0.5f)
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

        bladeStartRatio = Math.max(0.05f, Math.min(0.9f, bladeStartRatio));

        boolean isStaff = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().contains("staff");
        if (isStaff) {
            bladeStartRatio = 0.5f;
            modelLength *= 0.85f;
        }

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

        return new WeaponAnalysis(finalColor, bladeStartRatio, 1.0f, modelScale, modelLength, new float[]{dx, dy, dz}, quadBladeBase, quadBladeTip, quadFullBase, quadFullTip);
    }

    /**
     * Walks from the weapon tip (maxSlice) toward the handle (minSlice) tracking
     * color changes. The blade region shares a consistent color palette (metallic,
     * bright). When we detect a sustained shift to a different color zone
     * (handle material — wood, leather, etc.), that marks the blade boundary.
     *
     * <p>This approach naturally handles dual-guard weapons because guards share
     * the blade's metallic color and won't trigger a color transition.</p>
     */
    private static float findBladeStartByColorContrast(
            int[] thickness, float[] hue, float[] saturation, float[] brightness,
            int minSlice, int maxSlice) {

        if (maxSlice <= minSlice) return 0.1f;

        float range = maxSlice - minSlice;
        if (range < 2) return 0.1f;

        // Establish the "tip color" reference from the top ~15% of the weapon
        int tipSampleEnd = maxSlice;
        int tipSampleStart = maxSlice - Math.max(1, (int)(range * 0.15f));
        tipSampleStart = Math.max(tipSampleStart, minSlice);

        float tipHue = 0, tipSat = 0, tipBri = 0;
        int tipSamples = 0;

        for (int s = tipSampleStart; s <= tipSampleEnd; s++) {
            if (thickness[s] > 0) {
                tipHue += hue[s];
                tipSat += saturation[s];
                tipBri += brightness[s];
                tipSamples++;
            }
        }

        if (tipSamples == 0) return 0.1f;

        tipHue /= tipSamples;
        tipSat /= tipSamples;
        tipBri /= tipSamples;

        // Walk from tip toward handle, looking for sustained color shift
        int consecutiveDifferent = 0;
        int bladeEndSlice = minSlice;

        // Thresholds for color contrast detection
        final float HUE_THRESHOLD = 0.08f;       // ~30° in 0-1 range
        final float SATURATION_THRESHOLD = 0.25f;
        final float BRIGHTNESS_THRESHOLD = 0.30f;
        final int SUSTAINED_SLICES = 3;           // Need 3+ consecutive different slices

        for (int s = tipSampleStart - 1; s >= minSlice; s--) {
            if (thickness[s] == 0) continue;

            // Compute color distance from tip reference
            float hueDelta = Math.abs(hue[s] - tipHue);
            // Handle hue wrapping (0.0 and 1.0 are the same hue)
            if (hueDelta > 0.5f) hueDelta = 1.0f - hueDelta;

            float satDelta = Math.abs(saturation[s] - tipSat);
            float briDelta = Math.abs(brightness[s] - tipBri);

            // Combined color distance — 80% color (hue+sat), 20% brightness
            float colorScore = (hueDelta / HUE_THRESHOLD) * 0.4f
                             + (satDelta / SATURATION_THRESHOLD) * 0.4f
                             + (briDelta / BRIGHTNESS_THRESHOLD) * 0.2f;

            if (colorScore >= 1.0f) {
                consecutiveDifferent++;
                if (consecutiveDifferent >= SUSTAINED_SLICES) {
                    // Found sustained transition — blade starts here
                    bladeEndSlice = s + SUSTAINED_SLICES;
                    break;
                }
            } else {
                // Reset: this slice is still blade-colored
                consecutiveDifferent = 0;
            }
        }

        // If no transition found, the blade covers the full weapon (e.g., dagger)
        if (consecutiveDifferent < SUSTAINED_SLICES) {
            return 0.05f;
        }

        return (bladeEndSlice - minSlice) / range;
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
