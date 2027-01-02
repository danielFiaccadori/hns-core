package net.dndats.hackersandslashers.client.effects.afterimage;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

public class TranslucentAlphaVertexConsumer implements VertexConsumer {

    private final VertexConsumer target;
    private final float redMultiplier;
    private final float greenMultiplier;
    private final float blueMultiplier;
    private final float alphaMultiplier;

    public TranslucentAlphaVertexConsumer(VertexConsumer target, float alphaMultiplier) {
        this(target, 1.0f, 1.0f, 1.0f, alphaMultiplier);
    }

    public TranslucentAlphaVertexConsumer(
            VertexConsumer target,
            float redMultiplier,
            float greenMultiplier,
            float blueMultiplier,
            float alphaMultiplier
    ) {
        this.target = target;
        this.redMultiplier = Mth.clamp(redMultiplier, 0.0f, 2.0f);
        this.greenMultiplier = Mth.clamp(greenMultiplier, 0.0f, 2.0f);
        this.blueMultiplier = Mth.clamp(blueMultiplier, 0.0f, 2.0f);
        this.alphaMultiplier = Mth.clamp(alphaMultiplier, 0.0f, 1.0f);
    }

    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float normalX, float normalY, float normalZ) {
        int origAlpha = (color >> 24) & 0xFF;
        int origRed = (color >> 16) & 0xFF;
        int origGreen = (color >> 8) & 0xFF;
        int origBlue = color & 0xFF;

        int modulatedAlpha = Math.clamp((int) (origAlpha * alphaMultiplier), 0, 255);
        int modulatedRed = Math.clamp((int) (origRed * redMultiplier), 0, 255);
        int modulatedGreen = Math.clamp((int) (origGreen * greenMultiplier), 0, 255);
        int modulatedBlue = Math.clamp((int) (origBlue * blueMultiplier), 0, 255);

        int packedColor = (modulatedAlpha << 24) | (modulatedRed << 16) | (modulatedGreen << 8) | modulatedBlue;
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
        int modulatedRed = Math.clamp((int) (red * redMultiplier), 0, 255);
        int modulatedGreen = Math.clamp((int) (green * greenMultiplier), 0, 255);
        int modulatedBlue = Math.clamp((int) (blue * blueMultiplier), 0, 255);
        int modulatedAlpha = Math.clamp((int) (alpha * alphaMultiplier), 0, 255);
        target.setColor(modulatedRed, modulatedGreen, modulatedBlue, modulatedAlpha);
        return this;
    }

    @Override
    public @NotNull VertexConsumer setColor(float red, float green, float blue, float alpha) {
        float modulatedRed = Mth.clamp(red * redMultiplier, 0.0f, 1.0f);
        float modulatedGreen = Mth.clamp(green * greenMultiplier, 0.0f, 1.0f);
        float modulatedBlue = Mth.clamp(blue * blueMultiplier, 0.0f, 1.0f);
        float modulatedAlpha = Mth.clamp(alpha * alphaMultiplier, 0.0f, 1.0f);
        target.setColor(modulatedRed, modulatedGreen, modulatedBlue, modulatedAlpha);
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
