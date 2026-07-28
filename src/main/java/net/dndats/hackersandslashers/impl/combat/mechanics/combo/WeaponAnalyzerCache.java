package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WeaponAnalyzerCache {

    public static class WeaponAnalysis {
        public final int color;
        public final float bladeStartRatio;
        public final float bladeEndRatio;

        public WeaponAnalysis(int color, float bladeStartRatio, float bladeEndRatio) {
            this.color = color;
            this.bladeStartRatio = bladeStartRatio;
            this.bladeEndRatio = bladeEndRatio;
        }
    }

    private static final Map<Item, WeaponAnalysis> CACHE = new HashMap<>();
    private static final WeaponAnalysis DEFAULT_ANALYSIS = new WeaponAnalysis(0xFFFFFFFF, 0.1f, 1.0f);

    public static WeaponAnalysis getAnalysis(ItemStack stack) {
        if (stack.isEmpty()) return DEFAULT_ANALYSIS;

        Item item = stack.getItem();

        if (CACHE.containsKey(item)) {
            return CACHE.get(item);
        }

        try {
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

    private static WeaponAnalysis performHeuristicAnalysis(ItemStack stack) {
        var mc = Minecraft.getInstance();

        int tintColor = mc.getItemColors().getColor(stack, 0);
        int finalColor = 0xFFFFFFFF;
        
        if (tintColor != -1 && tintColor != 0xFFFFFFFF) {
            finalColor = (255 << 24) | tintColor;
        }

        var model = mc.getItemRenderer().getModel(stack, null, null, 0);

        TextureAtlasSprite sprite = null;

        RandomSource random = RandomSource.create();
        List<BakedQuad> quads = model.getQuads(null, null, random);

        if (quads.isEmpty()) {
            quads = model.getQuads(null, Direction.NORTH, random);
        }

        if (!quads.isEmpty()) {
            sprite = quads.get(0).getSprite();
        } else {
            sprite = model.getParticleIcon();
        }

        if (sprite == null || sprite.contents() == null) {
            return new WeaponAnalysis(finalColor, 0.1f, 1.0f);
        }

        NativeImage image = sprite.contents().getOriginalImage();
        if (image == null) {
            return new WeaponAnalysis(finalColor, 0.1f, 1.0f);
        }

        int width = image.getWidth();
        int height = image.getHeight();
        int numSlices = width + height - 1;

        int[] thickness = new int[numSlices];
        float[] lightness = new float[numSlices];

        long rTotal = 0, gTotal = 0, bTotal = 0;
        int count = 0;

        int minSlice = numSlices;
        int maxSlice = -1;
        int maxThickness = 0;

        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                int pixel = image.getPixelRGBA(x, y);

                int alpha = (pixel >> 24) & 0xFF;
                if (alpha < 20) continue;

                int blue  = (pixel >> 16) & 0xFF;
                int green = (pixel >> 8)  & 0xFF;
                int red   = (pixel >> 0)  & 0xFF;

                if ((red + green + blue) < 10) continue; // practically black or empty

                // Slices from bottom-left (0, height-1) to top-right (width-1, 0)
                int slice = x + (height - 1 - y);

                thickness[slice]++;
                float l = (red + green + blue) / (3.0f * 255.0f);
                lightness[slice] += l;

                rTotal += red;
                gTotal += green;
                bTotal += blue;
                count++;

                if (slice < minSlice) minSlice = slice;
                if (slice > maxSlice) maxSlice = slice;
            }
        }

        if (count == 0) return new WeaponAnalysis(finalColor, 0.1f, 1.0f);

        if (finalColor == 0xFFFFFFFF) {
            int avgR = (int) (rTotal / count);
            int avgG = (int) (gTotal / count);
            int avgB = (int) (bTotal / count);

            avgR = Math.min(255, (int)(avgR * 1.1));
            avgG = Math.min(255, (int)(avgG * 1.1));
            avgB = Math.min(255, (int)(avgB * 1.1));

            finalColor = (255 << 24) | (avgR << 16) | (avgG << 8) | avgB;
        }

        for (int s = minSlice; s <= maxSlice; s++) {
            if (thickness[s] > 0) {
                lightness[s] /= thickness[s];
                if (thickness[s] > maxThickness) {
                    maxThickness = thickness[s];
                }
            }
        }

        float[] score = new float[numSlices];
        float totalScore = 0;
        int validSlices = 0;

        for (int s = minSlice; s <= maxSlice; s++) {
            if (thickness[s] > 0) {
                float normThickness = (float) thickness[s] / maxThickness;
                // Weight: 60% lightness, 40% thickness
                score[s] = (lightness[s] * 0.6f) + (normThickness * 0.4f);
                totalScore += score[s];
                validSlices++;
            }
        }

        float avgScore = totalScore / validSlices;
        
        int bladeStartSlice = minSlice;
        for (int s = minSlice; s <= maxSlice; s++) {
            if (thickness[s] > 0 && score[s] >= avgScore * 0.9f) {
                bladeStartSlice = s;
                break;
            }
        }

        float range = maxSlice - minSlice;
        float bladeStartRatio = 0.1f;
        if (range > 0) {
            bladeStartRatio = (bladeStartSlice - minSlice) / range;
        }

        // We clamp just in case
        bladeStartRatio = Math.max(0.05f, Math.min(0.9f, bladeStartRatio));
        float bladeEndRatio = 1.0f; // Always reaches the tip

        return new WeaponAnalysis(finalColor, bladeStartRatio, bladeEndRatio);
    }
}
