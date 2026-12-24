package net.dndats.hackersandslashers.client.effects.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public interface IWorldVfx extends IVisualEffect {

    void renderWorld(PoseStack poseStack, Camera camera, float partialTick);
}

