package net.dndats.hackersandslashers.client.rendering;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.mixin.accessor.CompositeRenderTypeAccessor;
import net.dndats.hackersandslashers.mixin.accessor.CompositeStateAccessor;
import net.dndats.hackersandslashers.mixin.accessor.TextureShardAccessor;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public class StealthModeBufferSource implements MultiBufferSource {
    private final MultiBufferSource delegate;
    private final float alpha;

    public StealthModeBufferSource(MultiBufferSource originalBuffer, float alpha) {
        this.delegate = originalBuffer;
        this.alpha    = alpha;
    }

    @Override
    public @NotNull VertexConsumer getBuffer(@NotNull RenderType type) {
        RenderType effective = type;
        float alpha = this.alpha;

        if (alpha < 1.0f && isArmorCutout(type)) {
            RenderType.CompositeState cs = ((CompositeRenderTypeAccessor) type).getCompositeState();

            RenderStateShard.EmptyTextureStateShard texShard =
                    ((CompositeStateAccessor)(Object) cs).getTextureState();

            Optional<ResourceLocation> tex = ((TextureShardAccessor) texShard).getTexture();

            if (tex.isPresent()) {
                effective = RenderType.entityTranslucent(tex.get());
            }
        }

        VertexConsumer base = delegate.getBuffer(effective);

        return alpha < 1.0f
                ? new StealthVertexConsumer(base, alpha)
                : base;
    }

    private boolean isArmorCutout(RenderType type) {
        String name = type.toString();
        return name.contains("armor");
    }

}