package net.dndats.hackersandslashers.client.rendering;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.utils.TrailRenderingHelper;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

/**
 * Multiplexing VertexConsumer that feeds vertices both to the base weapon model
 * and to an overlay buffer mapped with the animated envelopment spritesheet.
 */
public class EnvelopmentVertexConsumer implements VertexConsumer {

    private final VertexConsumer delegate;
    private final VertexConsumer overlay;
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
    private final int uv1U;
    private final int uv1V;
    private final boolean fullBright;

    public EnvelopmentVertexConsumer(VertexConsumer delegate, VertexConsumer overlay,
                                     TrailRenderingHelper.SpriteSheetUV uvCoords,
                                     float spriteU0, float spriteU1, float spriteV0, float spriteV1,
                                     int r, int g, int b, int a,
                                     int packedChannelOverlay, boolean fullBright) {
        this.delegate = delegate;
        this.overlay = overlay;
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
        this.uv1U = packedChannelOverlay & 0xFFFF;
        this.uv1V = (packedChannelOverlay >>> 16) & 0xFFFF;
        this.fullBright = fullBright;
    }

    private float mapU(float u) {
        if (uvCoords == null) return u;
        float du = spriteU1 - spriteU0;
        float normU;
        if (Math.abs(du) > 0.0001f && u >= spriteU0 - 0.02f && u <= spriteU1 + 0.02f) {
            normU = Mth.clamp((u - spriteU0) / du, 0.0f, 1.0f);
        } else {
            normU = Mth.clamp(u - (float) Math.floor(u), 0.0f, 1.0f);
        }
        return uvCoords.u0() + normU * (uvCoords.u1() - uvCoords.u0());
    }

    private float mapV(float v) {
        if (uvCoords == null) return v;
        float dv = spriteV1 - spriteV0;
        float normV;
        if (Math.abs(dv) > 0.0001f && v >= spriteV0 - 0.02f && v <= spriteV1 + 0.02f) {
            normV = Mth.clamp((v - spriteV0) / dv, 0.0f, 1.0f);
        } else {
            normV = Mth.clamp(v - (float) Math.floor(v), 0.0f, 1.0f);
        }
        return uvCoords.v0() + normV * (uvCoords.v1() - uvCoords.v0());
    }

    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float normalX, float normalY, float normalZ) {
        delegate.addVertex(x, y, z, color, u, v, overlay, light, normalX, normalY, normalZ);

        float mappedU = mapU(u);
        float mappedV = mapV(v);

        int origA = (color >> 24) & 0xFF;
        int origR = (color >> 16) & 0xFF;
        int origG = (color >> 8) & 0xFF;
        int origB = color & 0xFF;

        int finalR = (this.r * origR) / 255;
        int finalG = (this.g * origG) / 255;
        int finalB = (this.b * origB) / 255;
        int finalA = (this.a * origA) / 255;
        int finalColor = (finalA << 24) | (finalR << 16) | (finalG << 8) | finalB;

        int targetLight = this.fullBright ? 15728880 : light;
        this.overlay.addVertex(x, y, z, finalColor, mappedU, mappedV, this.packedChannelOverlay, targetLight, normalX, normalY, normalZ);
    }

    @Override
    public @NotNull VertexConsumer addVertex(float x, float y, float z) {
        delegate.addVertex(x, y, z);
        overlay.addVertex(x, y, z);
        return this;
    }

    @Override
    public @NotNull VertexConsumer setColor(int red, int green, int blue, int alpha) {
        delegate.setColor(red, green, blue, alpha);
        int finalR = (this.r * red) / 255;
        int finalG = (this.g * green) / 255;
        int finalB = (this.b * blue) / 255;
        int finalA = (this.a * alpha) / 255;
        overlay.setColor(finalR, finalG, finalB, finalA);
        return this;
    }

    @Override
    public @NotNull VertexConsumer setUv(float u, float v) {
        delegate.setUv(u, v);
        overlay.setUv(mapU(u), mapV(v));
        return this;
    }

    @Override
    public @NotNull VertexConsumer setUv1(int u, int v) {
        delegate.setUv1(u, v);
        overlay.setUv1(this.uv1U, this.uv1V);
        return this;
    }

    @Override
    public @NotNull VertexConsumer setUv2(int u, int v) {
        delegate.setUv2(u, v);
        if (this.fullBright) {
            overlay.setUv2(240, 240);
        } else {
            overlay.setUv2(u, v);
        }
        return this;
    }

    @Override
    public @NotNull VertexConsumer setNormal(float normalX, float normalY, float normalZ) {
        delegate.setNormal(normalX, normalY, normalZ);
        overlay.setNormal(normalX, normalY, normalZ);
        return this;
    }

    @Override
    public @NotNull VertexConsumer setColor(float red, float green, float blue, float alpha) {
        delegate.setColor(red, green, blue, alpha);
        float finalR = (this.r / 255.0f) * red;
        float finalG = (this.g / 255.0f) * green;
        float finalB = (this.b / 255.0f) * blue;
        float finalA = (this.a / 255.0f) * alpha;
        overlay.setColor(finalR, finalG, finalB, finalA);
        return this;
    }
}
