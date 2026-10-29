package net.dndats.hackersandslashers.client.rendering;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.utils.TrailRenderingHelper;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.jetbrains.annotations.NotNull;

/**
 * MultiBufferSource wrapper that intercepts item model buffer requests and returns
 * an {@link EnvelopmentVertexConsumer} to render the envelopment overlay concurrently.
 */
public class EnvelopmentBufferSource implements MultiBufferSource {

    private final MultiBufferSource delegate;
    private final RenderType envelopmentRenderType;
    private final TrailRenderingHelper.SpriteSheetUV uvCoords;
    private final float spriteU0;
    private final float spriteU1;
    private final float spriteV0;
    private final float spriteV1;
    private final int r;
    private final int g;
    private final int b;
    private final int a;

    public EnvelopmentBufferSource(MultiBufferSource delegate, RenderType envelopmentRenderType,
                                   TrailRenderingHelper.SpriteSheetUV uvCoords,
                                   float spriteU0, float spriteU1, float spriteV0, float spriteV1,
                                   int r, int g, int b, int a) {
        this.delegate = delegate;
        this.envelopmentRenderType = envelopmentRenderType;
        this.uvCoords = uvCoords;
        this.spriteU0 = spriteU0;
        this.spriteU1 = spriteU1;
        this.spriteV0 = spriteV0;
        this.spriteV1 = spriteV1;
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
    }

    @Override
    public @NotNull VertexConsumer getBuffer(@NotNull RenderType type) {
        VertexConsumer base = delegate.getBuffer(type);

        // Only wrap quad consumers matching standard item/entity models, avoiding duplicate glints/crumblings
        if (type.format() == DefaultVertexFormat.NEW_ENTITY) {
            String name = type.toString().toLowerCase();
            if (!name.contains("glint") && !name.contains("envelopment") && !name.contains("crumbling")) {
                VertexConsumer overlay = delegate.getBuffer(envelopmentRenderType);
                return new EnvelopmentVertexConsumer(base, overlay, uvCoords, spriteU0, spriteU1, spriteV0, spriteV1, r, g, b, a);
            }
        }

        return base;
    }
}
