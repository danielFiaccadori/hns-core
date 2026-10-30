package net.dndats.hackersandslashers.client.effects.afterimage;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

/**
 * Multiplexing VertexConsumer that redirects item vertices into the silhouette buffer
 * with forced monochrome texture sampling and packed color tinting.
 */
public class SilhouetteVertexConsumer implements VertexConsumer {

    private final VertexConsumer target;
    private final int packedColor;
    private final int r;
    private final int g;
    private final int b;
    private final int a;

    public SilhouetteVertexConsumer(VertexConsumer target, int packedColor) {
        this.target = target;
        this.packedColor = packedColor;
        this.a = (packedColor >> 24) & 0xFF;
        this.r = (packedColor >> 16) & 0xFF;
        this.g = (packedColor >> 8) & 0xFF;
        this.b = packedColor & 0xFF;
    }

    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float normalX, float normalY, float normalZ) {
        target.addVertex(x, y, z, this.packedColor, u, v, overlay, light, normalX, normalY, normalZ);
    }

    @Override
    public @NotNull VertexConsumer addVertex(float x, float y, float z) {
        target.addVertex(x, y, z);
        return this;
    }

    @Override
    public @NotNull VertexConsumer addVertex(Matrix4f pose, float x, float y, float z) {
        target.addVertex(pose, x, y, z);
        return this;
    }

    @Override
    public @NotNull VertexConsumer setColor(int red, int green, int blue, int alpha) {
        target.setColor(this.r, this.g, this.b, this.a);
        return this;
    }

    @Override
    public @NotNull VertexConsumer setColor(float red, float green, float blue, float alpha) {
        target.setColor(this.r, this.g, this.b, this.a);
        return this;
    }

    @Override
    public @NotNull VertexConsumer setUv(float u, float v) {
        target.setUv(u, v);
        return this;
    }

    @Override
    public @NotNull VertexConsumer setUv1(int u, int v) {
        target.setUv1(u, v);
        return this;
    }

    @Override
    public @NotNull VertexConsumer setUv2(int u, int v) {
        target.setUv2(u, v);
        return this;
    }

    @Override
    public @NotNull VertexConsumer setNormal(float normalX, float normalY, float normalZ) {
        target.setNormal(normalX, normalY, normalZ);
        return this;
    }
}
