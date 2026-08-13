package net.dndats.hackersandslashers.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.datapacks.loaders.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.BakedModelWrapper;

public class CustomWeaponBakedModel extends BakedModelWrapper<BakedModel> {

    private final ResourceLocation itemLocation;

    public CustomWeaponBakedModel(BakedModel originalModel, ResourceLocation itemLocation) {
        super(originalModel);
        this.itemLocation = itemLocation;
    }

    @Override
    public BakedModel applyTransform(ItemDisplayContext cameraTransformType, PoseStack poseStack, boolean applyLeftHandTransform) {
        // First apply the original transformations
        BakedModel result = super.applyTransform(cameraTransformType, poseStack, applyLeftHandTransform);

        // Only apply our custom scale/offsets in hand views
        if (cameraTransformType == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND ||
            cameraTransformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ||
            cameraTransformType == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND ||
            cameraTransformType == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {

            // Look up the override data for this weapon
            WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(itemLocation);

            if (override != null) {
                // Apply offsets if present
                float offsetX = override.offset_x != null ? override.offset_x : 0.0f;
                float offsetY = override.offset_y != null ? override.offset_y : 0.0f;
                float offsetZ = override.offset_z != null ? override.offset_z : 0.0f;

                if (offsetX != 0.0f || offsetY != 0.0f || offsetZ != 0.0f) {
                    poseStack.translate(offsetX, offsetY, offsetZ);
                }

                // Apply scale override if present
                if (override.scale_override != null && override.scale_override != 1.0f) {
                    float scale = override.scale_override;
                    poseStack.scale(scale, scale, scale);
                }
            }
        }

        return result;
    }
}
