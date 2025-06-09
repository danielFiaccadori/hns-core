package net.dndats.hackersandslashers.client.effects.layers;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.jetbrains.annotations.NotNull;

public class ColorChangingVertexConsumer implements VertexConsumer {

    private final VertexConsumer parent;
    private final int r, g, b, a;

    public ColorChangingVertexConsumer(VertexConsumer parent, int packedColor) {
        this.parent = parent;
        this.a = (packedColor >> 24) & 0xFF;
        this.r = (packedColor >> 16) & 0xFF;
        this.g = (packedColor >> 8) & 0xFF;
        this.b = packedColor & 0xFF;
    }

    @Override
    public @NotNull VertexConsumer addVertex(float v, float v1, float v2) {
        return parent.addVertex(v, v1, v2)
                .setColor(r, g, b, a);
    }

    @Override
    public @NotNull VertexConsumer setColor(int i, int i1, int i2, int i3) {
        parent.setColor(this.r, this.g, this.b, this.a);
        return this;
    }

    @Override
    public @NotNull VertexConsumer setUv(float v, float v1) {
        return parent.setUv(v, v1);
    }

    @Override
    public @NotNull VertexConsumer setUv1(int i, int i1) {
        return parent.setUv1(i, i1);
    }

    @Override
    public @NotNull VertexConsumer setUv2(int i, int i1) {
        return parent.setUv2(i, i1);
    }

    @Override
    public @NotNull VertexConsumer setNormal(float v, float v1, float v2) {
        return parent.setNormal(v, v1, v2);
    }

}
