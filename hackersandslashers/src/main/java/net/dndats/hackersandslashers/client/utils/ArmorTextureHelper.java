package net.dndats.hackersandslashers.client.utils;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Utility helper responsible for resolving canonical armor model texture locations
 * from equipped armor item stacks.
 */
@OnlyIn(Dist.CLIENT)
public class ArmorTextureHelper {

    private static final Map<String, ResourceLocation> CACHE = new ConcurrentHashMap<>();

    /**
     * Resolves the canonical 2D texture map for an armor item stack.
     *
     * @param stack the equipped armor item stack
     * @param isInnerLayer true if resolving layer 2 (leggings), false for layer 1 (helmet, chest, boots)
     * @return the resolved texture ResourceLocation, or null if unresolvable
     */
    public static ResourceLocation getArmorTexture(ItemStack stack, boolean isInnerLayer) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof ArmorItem armorItem)) {
            return null;
        }

        Holder<ArmorMaterial> materialHolder = armorItem.getMaterial();
        return materialHolder.unwrapKey().map(key -> {
            ResourceLocation matLoc = key.location();
            int layer = isInnerLayer ? 2 : 1;
            String cacheKey = matLoc.toString() + "_layer_" + layer;
            return CACHE.computeIfAbsent(cacheKey, k ->
                    ResourceLocation.fromNamespaceAndPath(matLoc.getNamespace(), "textures/models/armor/" + matLoc.getPath() + "_layer_" + layer + ".png")
            );
        }).orElse(null);
    }
}
