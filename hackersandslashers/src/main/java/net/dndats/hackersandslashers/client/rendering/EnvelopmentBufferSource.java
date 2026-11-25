package net.dndats.hackersandslashers.client.rendering;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.LinkedHashMap;
import java.util.SequencedMap;
import net.dndats.hackersandslashers.client.utils.TrailRenderingHelper;
import net.dndats.hackersandslashers.mixin.accessor.BufferSourceAccessor;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.jetbrains.annotations.NotNull;

/**
 * MultiBufferSource wrapper that intercepts item model buffer requests and returns
 * an EnvelopmentVertexConsumer to record the envelopment overlay into the primary buffer source.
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
    private final int packedChannelOverlay;
    private final boolean fullBright;

    public EnvelopmentBufferSource(MultiBufferSource delegate, RenderType envelopmentRenderType,
                                   TrailRenderingHelper.SpriteSheetUV uvCoords,
                                   float spriteU0, float spriteU1, float spriteV0, float spriteV1,
                                   int r, int g, int b, int a,
                                   int packedChannelOverlay, boolean fullBright) {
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
        this.packedChannelOverlay = packedChannelOverlay;
        this.fullBright = fullBright;

        ensureFixedBuffer(delegate, envelopmentRenderType);
    }

    private static void ensureFixedBuffer(MultiBufferSource bufferSource, RenderType renderType) {
        MultiBufferSource current = bufferSource;
        while (current instanceof EnvelopmentBufferSource env) {
            current = env.delegate;
        }
        if (current instanceof MultiBufferSource.BufferSource bs) {
            try {
                SequencedMap<RenderType, ByteBufferBuilder> fixed = ((BufferSourceAccessor) bs).getFixedBuffers();
                if (!fixed.containsKey(renderType)) {
                    SequencedMap<RenderType, ByteBufferBuilder> copy = new LinkedHashMap<>(fixed);
                    copy.put(renderType, new ByteBufferBuilder(256 * 1024));
                    ((BufferSourceAccessor) bs).setFixedBuffers(copy);
                }
            } catch (Exception ignored) {
            }
        }
    }

    public MultiBufferSource getDelegate() {
        return delegate;
    }

    public RenderType getEnvelopmentRenderType() {
        return envelopmentRenderType;
    }

    @Override
    public @NotNull VertexConsumer getBuffer(@NotNull RenderType type) {
        VertexConsumer base = delegate.getBuffer(type);

        if (type.format() == DefaultVertexFormat.NEW_ENTITY) {
            String name = type.toString().toLowerCase();
            if (!name.contains("glint") && !name.contains("envelopment") && !name.contains("crumbling")) {
                VertexConsumer overlay = delegate.getBuffer(envelopmentRenderType);
                return new EnvelopmentVertexConsumer(base, overlay, uvCoords, spriteU0, spriteU1, spriteV0, spriteV1, r, g, b, a, packedChannelOverlay, fullBright);
            }
        }

        return base;
    }

    public void drawAndClose() {
    }
}
