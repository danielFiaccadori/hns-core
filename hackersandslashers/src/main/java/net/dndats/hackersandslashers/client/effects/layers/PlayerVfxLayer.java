package net.dndats.hackersandslashers.client.effects.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import net.dndats.hackersandslashers.client.effects.vfx.PlayerVfxManager;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.jetbrains.annotations.NotNull;

/**
 * Render layer attached to player renderers that draws Blockbench {@code .geo.json} VFX
 * bound to the player root or inherited from an animated {@link PlayerModel} bone.
 */
public class PlayerVfxLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    public PlayerVfxLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) {
        super(renderer);
    }

    @Override
    public void render(
            @NotNull PoseStack poseStack,
            @NotNull MultiBufferSource buffer,
            int packedLight,
            @NotNull AbstractClientPlayer entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTicks,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        boolean isFirstPersonPass = FirstPersonMode.isFirstPersonPass();
        PlayerVfxManager.renderForEntity(
                entity,
                this.getParentModel(),
                poseStack,
                buffer,
                packedLight,
                partialTicks,
                isFirstPersonPass
        );
    }
}

