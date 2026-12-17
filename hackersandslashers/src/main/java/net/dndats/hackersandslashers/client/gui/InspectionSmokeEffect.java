package net.dndats.hackersandslashers.client.gui;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.ModShaders;
import net.dndats.hackersandslashers.client.rendering.RuneItemRendererHelper;
import net.dndats.hackersandslashers.client.utils.TrailRenderingHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class InspectionSmokeEffect {

    private static final ResourceLocation[] DUST_FRAMES = createFrames("textures/particle/generic_", 8);
    private static final ResourceLocation FALLBACK_SAMPLER_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/screens/player_inspection/rune_slot.png");

    private static final long MOTE_SPAWN_INTERVAL_MS = 105L;
    private static final int MAX_MOTES = 28;
    private static final float MAX_SMOKE_INTENSITY = 0.48f;

    private final List<DustParticle> dustParticles = new ArrayList<>();
    private final List<PixelMote> motes = new ArrayList<>();
    private final Random random = new Random();

    private long startTimeMs = System.currentTimeMillis();
    private long lastMoteSpawnMs = 0L;
    private float currentSmokeIntensity = 0.0f;
    private long lastFrameMs = System.currentTimeMillis();

    private static class DustParticle {
        float x;
        float y;
        float vx;
        float vy;
        float startSize;
        float endSize;
        float rotation;
        float vRot;
        float maxAlpha;
        int color;
        long birthMs;
        long lifetimeMs;

        DustParticle(float x, float y, float vx, float vy, float startSize, float endSize,
                     float rotation, float vRot, float maxAlpha, int color, long birthMs, long lifetimeMs) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.startSize = startSize;
            this.endSize = endSize;
            this.rotation = rotation;
            this.vRot = vRot;
            this.maxAlpha = maxAlpha;
            this.color = color;
            this.birthMs = birthMs;
            this.lifetimeMs = lifetimeMs;
        }
    }

    private static class PixelMote {
        float x;
        float y;
        float vx;
        float vy;
        float phase;
        float maxAlpha;
        int color;
        long birthMs;
        long lifetimeMs;
        boolean foreground;

        PixelMote(float x, float y, float vx, float vy, float phase, float maxAlpha, int color,
                  long birthMs, long lifetimeMs, boolean foreground) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.phase = phase;
            this.maxAlpha = maxAlpha;
            this.color = color;
            this.birthMs = birthMs;
            this.lifetimeMs = lifetimeMs;
            this.foreground = foreground;
        }
    }

    public void clear() {
        long now = System.currentTimeMillis();
        this.dustParticles.clear();
        this.motes.clear();
        this.startTimeMs = now;
        this.lastMoteSpawnMs = 0L;
        this.lastFrameMs = now;
        this.currentSmokeIntensity = 0.0f;
    }

    public void spawnEquipDustBurst(float localCx, float localCy, int color) {
        long now = System.currentTimeMillis();
        int count = 12;
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / count + (this.random.nextFloat() - 0.5f) * 0.45f;
            float radius = 10.0f + this.random.nextFloat() * 6.0f;
            float px = localCx + (float) Math.cos(angle) * radius;
            float py = localCy + (float) Math.sin(angle) * radius;
            float speed = 0.022f + this.random.nextFloat() * 0.028f;
            float vx = (float) Math.cos(angle) * speed;
            float vy = (float) Math.sin(angle) * speed - 0.01f;
            float size = 7.0f + this.random.nextFloat() * 4.0f;
            float alpha = 0.07f + this.random.nextFloat() * 0.07f;
            long life = 420L + this.random.nextInt(220);

            this.dustParticles.add(new DustParticle(
                    px, py, vx, vy, size, size * 1.45f,
                    this.random.nextFloat() * 360.0f, (this.random.nextFloat() - 0.5f) * 0.08f,
                    alpha, blendToMutedDust(color), now, life
            ));
        }
    }

    public void tickAndRenderBack(GuiGraphics guiGraphics, int mainX, int mainY,
                                  int chamberMinX, int chamberMinY, int chamberMaxX, int chamberMaxY,
                                  float runeLocalCx, float runeLocalCy, ItemStack mainRune, int runeColor) {
        long now = System.currentTimeMillis();
        float dtSec = Mth.clamp((now - this.lastFrameMs) / 1000.0f, 0.0f, 0.05f);
        this.lastFrameMs = now;

        boolean hasMainRune = !mainRune.isEmpty();
        float targetIntensity = hasMainRune ? MAX_SMOKE_INTENSITY : 0.0f;
        this.currentSmokeIntensity = Mth.lerp(Mth.clamp(dtSec * 4.5f, 0.0f, 1.0f), this.currentSmokeIntensity, targetIntensity);

        if (hasMainRune && this.motes.size() < MAX_MOTES && now - this.lastMoteSpawnMs >= MOTE_SPAWN_INTERVAL_MS) {
            this.lastMoteSpawnMs = now;
            spawnPixelMote(runeLocalCx, runeLocalCy, runeColor, now);
        }

        pruneExpiredMotes(now);

        if (this.currentSmokeIntensity <= 0.002f && this.dustParticles.isEmpty() && this.motes.isEmpty()) {
            return;
        }

        guiGraphics.enableScissor(mainX + chamberMinX, mainY + chamberMinY, mainX + chamberMaxX, mainY + chamberMaxY);

        if (this.currentSmokeIntensity > 0.002f) {
            renderProceduralSmokeShader(
                    guiGraphics, mainX, mainY,
                    chamberMinX, chamberMinY, chamberMaxX, chamberMaxY,
                    runeLocalCx, runeLocalCy, mainRune, runeColor, now, false
            );
        }

        renderPixelMotes(guiGraphics, mainX, mainY, runeLocalCx, runeLocalCy, now, false);
        renderDustParticles(guiGraphics, mainX, mainY, now);

        guiGraphics.disableScissor();
    }

    public void renderFrontWrap(GuiGraphics guiGraphics, int mainX, int mainY,
                                int chamberMinX, int chamberMinY, int chamberMaxX, int chamberMaxY,
                                float runeLocalCx, float runeLocalCy, ItemStack mainRune, int runeColor) {
        if (this.currentSmokeIntensity <= 0.002f && this.motes.isEmpty()) {
            return;
        }

        long now = System.currentTimeMillis();
        guiGraphics.enableScissor(mainX + chamberMinX, mainY + chamberMinY, mainX + chamberMaxX, mainY + chamberMaxY);

        if (this.currentSmokeIntensity > 0.002f) {
            renderProceduralSmokeShader(
                    guiGraphics, mainX, mainY,
                    chamberMinX, chamberMinY, chamberMaxX, chamberMaxY,
                    runeLocalCx, runeLocalCy, mainRune, runeColor, now, true
            );
        }

        renderPixelMotes(guiGraphics, mainX, mainY, runeLocalCx, runeLocalCy, now, true);
        guiGraphics.disableScissor();
    }

    private void renderProceduralSmokeShader(GuiGraphics guiGraphics, int mainX, int mainY,
                                             int minX, int minY, int maxX, int maxY,
                                             float runeLocalCx, float runeLocalCy, ItemStack mainRune,
                                             int runeColor, long now, boolean frontPass) {
        ShaderInstance shader = ModShaders.getInspectionSmokeShader();
        if (shader == null) {
            return;
        }

        float chamberW = Math.max(1.0f, maxX - minX);
        float chamberH = Math.max(1.0f, maxY - minY);
        float centerU = (runeLocalCx - minX) / chamberW;
        float centerV = (runeLocalCy - minY) / chamberH;

        float r = ((runeColor >> 16) & 0xFF) / 255.0f;
        float g = ((runeColor >> 8) & 0xFF) / 255.0f;
        float b = (runeColor & 0xFF) / 255.0f;

        RuneItemRendererHelper.ResolvedRuneTexture resolvedIcon = mainRune.isEmpty()
                ? null
                : RuneItemRendererHelper.resolveRuneTexture(mainRune);

        guiGraphics.flush();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        Uniform uTime = shader.getUniform("Time");
        if (uTime != null) {
            uTime.set((now - this.startTimeMs) / 1000.0f);
        }
        Uniform uCenter = shader.getUniform("RuneCenterUV");
        if (uCenter != null) {
            uCenter.set(centerU, centerV);
        }
        Uniform uSize = shader.getUniform("ChamberSize");
        if (uSize != null) {
            uSize.set(chamberW, chamberH);
        }
        Uniform uColor = shader.getUniform("SmokeColor");
        if (uColor != null) {
            uColor.set(r, g, b);
        }
        Uniform uIntensity = shader.getUniform("Intensity");
        if (uIntensity != null) {
            uIntensity.set(this.currentSmokeIntensity);
        }
        Uniform uHasIcon = shader.getUniform("HasIconTex");
        if (uHasIcon != null) {
            uHasIcon.set(resolvedIcon != null ? 1.0f : 0.0f);
        }
        Uniform uSpriteUV = shader.getUniform("IconSpriteUV");
        if (uSpriteUV != null) {
            if (resolvedIcon != null) {
                TrailRenderingHelper.SpriteSheetUV uv = resolvedIcon.uv();
                uSpriteUV.set(uv.u0(), uv.v0(), uv.u1(), uv.v1());
            } else {
                uSpriteUV.set(0.0f, 0.0f, 1.0f, 1.0f);
            }
        }
        Uniform uFront = shader.getUniform("FrontPass");
        if (uFront != null) {
            uFront.set(frontPass ? 1.0f : 0.0f);
        }

        Matrix4f matrix = guiGraphics.pose().last().pose();
        float x0 = mainX + minX;
        float y0 = mainY + minY;
        float x1 = mainX + maxX;
        float y1 = mainY + maxY;

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(matrix, x0, y0, 0.0f).setUv(0.0f, 0.0f).setColor(1.0f, 1.0f, 1.0f, 1.0f);
        buffer.addVertex(matrix, x0, y1, 0.0f).setUv(0.0f, 1.0f).setColor(1.0f, 1.0f, 1.0f, 1.0f);
        buffer.addVertex(matrix, x1, y1, 0.0f).setUv(1.0f, 1.0f).setColor(1.0f, 1.0f, 1.0f, 1.0f);
        buffer.addVertex(matrix, x1, y0, 0.0f).setUv(1.0f, 0.0f).setColor(1.0f, 1.0f, 1.0f, 1.0f);

        MeshData mesh = buffer.build();
        if (mesh != null) {
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, resolvedIcon != null ? resolvedIcon.texture() : FALLBACK_SAMPLER_TEXTURE);
            BufferUploader.drawWithShader(mesh);
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private void spawnPixelMote(float cx, float cy, int runeColor, long now) {
        double angle = this.random.nextDouble() * Math.PI * 2.0;
        float radius = 6.0f + this.random.nextFloat() * 19.0f;
        float px = cx + (float) Math.cos(angle) * radius;
        float py = cy + (float) Math.sin(angle) * (radius * 0.75f) - 1.5f;
        float vx = (this.random.nextFloat() - 0.5f) * 0.004f;
        float vy = -(0.004f + this.random.nextFloat() * 0.006f);
        float maxAlpha = 0.22f + this.random.nextFloat() * 0.22f;
        long life = 1600L + this.random.nextInt(1200);
        boolean foreground = this.random.nextFloat() < 0.30f;

        this.motes.add(new PixelMote(
                px, py, vx, vy, this.random.nextFloat() * 6.283f,
                maxAlpha, brightenMoteColor(runeColor), now, life, foreground
        ));
    }

    private void pruneExpiredMotes(long now) {
        Iterator<PixelMote> it = this.motes.iterator();
        while (it.hasNext()) {
            PixelMote m = it.next();
            if (now - m.birthMs >= m.lifetimeMs) {
                it.remove();
            }
        }
    }

    private void renderPixelMotes(GuiGraphics guiGraphics, int originX, int originY,
                                  float runeLocalCx, float runeLocalCy, long now, boolean foregroundPass) {
        if (foregroundPass) {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0f, 0.0f, 200.0f);
        }
        for (PixelMote m : this.motes) {
            if (m.foreground != foregroundPass) {
                continue;
            }
            long elapsed = now - m.birthMs;
            if (elapsed >= m.lifetimeMs) {
                continue;
            }

            float t = elapsed / (float) m.lifetimeMs;
            float localX = m.x + m.vx * elapsed + (float) Math.sin(elapsed * 0.003f + m.phase) * 1.3f;
            float localY = m.y + m.vy * elapsed;

            float dist = (float) Math.hypot(localX - runeLocalCx, localY - runeLocalCy);
            float proximity = 1.0f - Mth.clamp((dist - 6.0f) / 20.0f, 0.0f, 1.0f);

            float alpha = m.maxAlpha * (0.45f + 1.35f * proximity) * (float) Math.sin(Math.PI * t);
            int aByte = Mth.clamp((int) (alpha * 255.0f), 0, 255);
            if (aByte <= 2) {
                continue;
            }

            int color = lerpToWhite(m.color, proximity * 0.55f);
            int px = Math.round(originX + localX);
            int py = Math.round(originY + localY);
            int argb = (aByte << 24) | (color & 0x00FFFFFF);

            guiGraphics.fill(px, py, px + 1, py + 1, argb);
        }
        if (foregroundPass) {
            guiGraphics.pose().popPose();
        }
    }

    private void renderDustParticles(GuiGraphics guiGraphics, int originX, int originY, long now) {
        if (this.dustParticles.isEmpty()) {
            return;
        }

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        Iterator<DustParticle> it = this.dustParticles.iterator();
        while (it.hasNext()) {
            DustParticle p = it.next();
            long elapsed = now - p.birthMs;
            if (elapsed >= p.lifetimeMs) {
                it.remove();
                continue;
            }

            float t = elapsed / (float) p.lifetimeMs;
            float easeOut = 1.0f - (float) Math.pow(1.0f - t, 2.5f);
            float moveScale = 1.15f - 0.55f * t;

            float px = originX + p.x + p.vx * elapsed * moveScale;
            float py = originY + p.y + p.vy * elapsed * moveScale;

            float alphaFactor = t < 0.2f ? (t / 0.2f) : (1.0f - ((t - 0.2f) / 0.8f));
            float alpha = p.maxAlpha * Mth.clamp(alphaFactor, 0.0f, 1.0f);
            float size = Mth.lerp(easeOut, p.startSize, p.endSize);
            float rot = p.rotation + p.vRot * elapsed;

            int frameIdx = Mth.clamp((int) (t * DUST_FRAMES.length), 0, DUST_FRAMES.length - 1);

            float r = ((p.color >> 16) & 0xFF) / 255.0f;
            float g = ((p.color >> 8) & 0xFF) / 255.0f;
            float b = (p.color & 0xFF) / 255.0f;
            RenderSystem.setShaderColor(r, g, b, alpha);

            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(px, py, 0.0f);
            guiGraphics.pose().mulPose(Axis.ZP.rotationDegrees(rot));
            int half = Math.round(size * 0.5f);
            int full = Math.round(size);
            guiGraphics.blit(DUST_FRAMES[frameIdx], -half, -half, 0, 0, full, full, full, full);
            guiGraphics.pose().popPose();
        }

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();
    }

    private int lerpToWhite(int rgb, float factor) {
        int r = (int) Mth.lerp(factor, (rgb >> 16) & 0xFF, 255.0f);
        int g = (int) Mth.lerp(factor, (rgb >> 8) & 0xFF, 255.0f);
        int b = (int) Mth.lerp(factor, rgb & 0xFF, 255.0f);
        return (r << 16) | (g << 8) | b;
    }

    private int brightenMoteColor(int color) {
        int r = Math.min(255, ((color >> 16) & 0xFF) + 70);
        int g = Math.min(255, ((color >> 8) & 0xFF) + 70);
        int b = Math.min(255, (color & 0xFF) + 70);
        return (r << 16) | (g << 8) | b;
    }

    private int blendToMutedDust(int color) {
        int r = (int) Mth.lerp(0.25f, 200.0f, (color >> 16) & 0xFF);
        int g = (int) Mth.lerp(0.25f, 200.0f, (color >> 8) & 0xFF);
        int b = (int) Mth.lerp(0.25f, 200.0f, color & 0xFF);
        return (r << 16) | (g << 8) | b;
    }

    private static ResourceLocation[] createFrames(String prefix, int count) {
        ResourceLocation[] frames = new ResourceLocation[count];
        for (int i = 0; i < count; i++) {
            frames[i] = ResourceLocation.withDefaultNamespace(prefix + i + ".png");
        }
        return frames;
    }
}
