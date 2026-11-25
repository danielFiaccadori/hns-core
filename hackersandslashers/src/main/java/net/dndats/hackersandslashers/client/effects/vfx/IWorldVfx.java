package net.dndats.hackersandslashers.client.effects.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * World-space visual effect interface rendered in the 3D game level with camera transformation.
 * Dispatched at AFTER_TRANSLUCENT_BLOCKS or AFTER_ENTITIES.
 */
@OnlyIn(Dist.CLIENT)
public interface IWorldVfx extends IVisualEffect {

    /**
     * Renders 3D geometry in world space.
     *
     * @param poseStack Active Blaze3D pose stack.
     * @param camera The active game camera.
     * @param partialTick Game frame partial tick delta.
     */
    void renderWorld(PoseStack poseStack, Camera camera, float partialTick);
}

