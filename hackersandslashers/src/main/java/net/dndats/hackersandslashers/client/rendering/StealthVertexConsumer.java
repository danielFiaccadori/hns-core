package net.dndats.hackersandslashers.client.rendering;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.jetbrains.annotations.NotNull;

public class StealthVertexConsumer implements VertexConsumer {

    private final VertexConsumer delegate;
    private final int alpha;

    public StealthVertexConsumer(VertexConsumer delegate, float alpha) {
        this.delegate = delegate;
        this.alpha = (int) (alpha * 255);
    }

    @Override
    public @NotNull VertexConsumer addVertex(float v, float v1, float v2) {
        return delegate.addVertex(v, v1, v2);
    }

    @Override
    public @NotNull VertexConsumer setColor(int i, int i1, int i2, int i3) {
        return delegate.setColor(alpha, alpha, alpha, alpha);
    }

    @Override
    public @NotNull VertexConsumer setUv(float v, float v1) {
        return delegate.setUv(v, v1);
    }

    @Override
    public @NotNull VertexConsumer setUv1(int i, int i1) {
        return delegate.setUv1(i, i1);
    }

    @Override
    public @NotNull VertexConsumer setUv2(int i, int i1) {
        return delegate.setUv2(i, i1);
    }

    @Override
    public @NotNull VertexConsumer setNormal(float v, float v1, float v2) {
        return delegate.setNormal(v, v1, v2);
    }

    @Override
    public @NotNull VertexConsumer setColor(float i, float i1, float i2, float i3) {
        return delegate.setColor(i, i1, i2, i3);
    }

}
