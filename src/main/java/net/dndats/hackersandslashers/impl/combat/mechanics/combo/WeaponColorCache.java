package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

public class WeaponColorCache {

    private static final Map<Item, Integer> COLOR_CACHE = new HashMap<>();

    private static final int DEFAULT_COLOR = 0xFFFFFFFF;

    public static int getItemColor(ItemStack stack) {
        if (stack.isEmpty()) return DEFAULT_COLOR;

        Item item = stack.getItem();

        if (COLOR_CACHE.containsKey(item)) {
            return COLOR_CACHE.get(item);
        }

        try {
            int color = calculateDominantColor(stack);
            COLOR_CACHE.put(item, color);
            return color;
        } catch (Exception e) {
            COLOR_CACHE.put(item, DEFAULT_COLOR);
            return DEFAULT_COLOR;
        }
    }

    private static int calculateDominantColor(ItemStack stack) {
        var mc = Minecraft.getInstance();
        var model = mc.getItemRenderer().getModel(stack, null, null, 0);

        TextureAtlasSprite sprite = model.getParticleIcon();
        if (sprite == null || sprite.contents() == null) return DEFAULT_COLOR;

        NativeImage image = sprite.contents().getOriginalImage();
        if (image == null) return DEFAULT_COLOR;

        long rTotal = 0, gTotal = 0, bTotal = 0;
        int count = 0;

        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {

                int pixel = image.getPixelRGBA(x, y);

                int alpha = (pixel >> 24) & 0xFF; // Bits 24-31

                if (alpha < 20) continue;

                int blue  = (pixel >> 16) & 0xFF;
                int green = (pixel >> 8)  & 0xFF;
                int red   = (pixel >> 0)  & 0xFF;

                if ((red + green + blue) < 100) continue;

                rTotal += red;
                gTotal += green;
                bTotal += blue;
                count++;
            }
        }

        if (count == 0) return DEFAULT_COLOR;

        int avgR = (int) (rTotal / count);
        int avgG = (int) (gTotal / count);
        int avgB = (int) (bTotal / count);

        return (255 << 24) | (avgR << 16) | (avgG << 8) | avgB;
    }
}