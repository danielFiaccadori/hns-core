package net.dndats.hackersandslashers.client.effects.afterimage;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

/**
 * Multiplexing VertexConsumer that preserves original RGB colors and textures
 * while modulating the vertex alpha channel by a translucent multiplier.
 */
public class TranslucentAlphaVertexConsumer implements VertexConsumer {

    private final VertexConsumer target;
    private final float alphaMultiplier;

    /**
     * Constructs a translucent alpha vertex consumer.
     *
     * @param target The underlying vertex consumer delegate.
     * @param alphaMultiplier Alpha modulation factor between 0.0 and 1.0.
     */
    public TranslucentAlphaVertexConsumer(VertexConsumer target, float alphaMultiplier) {
        this.target = target;
        this.alphaMultiplier = Mth.clamp(alphaMultiplier, 0.0f, 1.0f);
    }

    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float normalX, float normalY, float normalZ) {
        int origAlpha = (color >> 24) & 0xFF;
        int modulatedAlpha = Math.clamp((int) (origAlpha * alphaMultiplier), 0, 255);
        int packedColor = (modulatedAlpha << 24) | (color & 0x00FFFFFF);
        target.addVertex(x, y, z, packedColor, u, v, overlay, light, normalX, normalY, normalZ);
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
        int modulatedAlpha = Math.clamp((int) (alpha * alphaMultiplier), 0, 255);
        target.setColor(red, green, blue, modulatedAlpha);
        return this;
    }

    @Override
    public @NotNull VertexConsumer setColor(float red, float green, float blue, float alpha) {
        float modulatedAlpha = Math.clamp(alpha * alphaMultiplier, 0.0f, 1.0f);
        target.setColor(red, green, blue, modulatedAlpha);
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

