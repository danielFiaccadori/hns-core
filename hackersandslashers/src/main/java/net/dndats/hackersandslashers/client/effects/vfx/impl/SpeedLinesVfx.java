package net.dndats.hackersandslashers.client.effects.vfx.impl;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.dndats.hackersandslashers.client.effects.vfx.IGuiVfx;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 2D radial anime speed lines visual effect rendered on the viewport.
 */
@OnlyIn(Dist.CLIENT)
public class SpeedLinesVfx implements IGuiVfx {

    public static final String ID = "speedlines";

    private static final int SPAWN_RATE = 4;
    private static final int MIN_LIFETIME = 4;
    private static final int MAX_LIFETIME = 7;
    private static final float OUTER_RADIUS_MIN = 1.05f;
    private static final float OUTER_RADIUS_MAX = 1.05f;
    private static final float LINE_LENGTH_FRACTION = 0.20f;
    private static final float ANGULAR_WIDTH_MIN = 0.006f;
    private static final float ANGULAR_WIDTH_MAX = 0.022f;
    private static final float BASE_ALPHA = 0.45f;
    private static final float RADIAL_SPEED = 0.025f;

    private int activeTicks;
    private final List<SpeedLine> activeLines = new ArrayList<>();

    public SpeedLinesVfx(int durationTicks) {
        this.activeTicks = Math.max(1, durationTicks);
    }

    private static class SpeedLine {
        final float angle;
        final float angularWidth;
        final int maxAge;
        float outerRadius;
        float innerRadius;
        int age;
        float alphaMod;

        SpeedLine(float angle, float angularWidth, float outerRadius, float innerRadius, int maxAge, float alphaMod) {
            this.angle = angle;
            this.angularWidth = angularWidth;
            this.outerRadius = outerRadius;
            this.innerRadius = innerRadius;
            this.maxAge = maxAge;
            this.alphaMod = alphaMod;
            this.age = 0;
        }

        float getAlpha(float partialAge) {
            float progress = partialAge / maxAge;
            if (progress < 0.2f) {
                return BASE_ALPHA * alphaMod * (progress / 0.2f);
            }
            float release = (progress - 0.2f) / 0.8f;
            return BASE_ALPHA * alphaMod * (1.0f - release * release);
        }

        boolean isDead() {
            return age >= maxAge;
        }
    }

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public boolean isFinished() {
        return activeTicks <= 0 && activeLines.isEmpty();
    }

    @Override
    public void tick() {
        if (!ClientConfig.ENABLE_SPEEDLINES.get()) {
            activeLines.clear();
            activeTicks = 0;
            return;
        }

        Iterator<SpeedLine> it = activeLines.iterator();
        while (it.hasNext()) {
            SpeedLine line = it.next();
            line.age++;
            line.innerRadius -= RADIAL_SPEED;
            if (line.isDead()) {
                it.remove();
            }
        }

        if (activeTicks > 0) {
            activeTicks--;
            var rng = ThreadLocalRandom.current();
            for (int i = 0; i < SPAWN_RATE; i++) {
                float angle = rng.nextFloat() * ((float) Math.PI * 2.0f);
                float angularWidth = ANGULAR_WIDTH_MIN + rng.nextFloat() * (ANGULAR_WIDTH_MAX - ANGULAR_WIDTH_MIN);
                int lifetime = rng.nextInt(MIN_LIFETIME, MAX_LIFETIME + 1);
                float outer = OUTER_RADIUS_MIN + rng.nextFloat() * (OUTER_RADIUS_MAX - OUTER_RADIUS_MIN);
                float inner = outer - LINE_LENGTH_FRACTION;
                activeLines.add(new SpeedLine(angle, angularWidth, outer, inner, lifetime, 1.0f));
            }
        }
    }

    @Override
    public void cancel() {
        activeTicks = 0;
        activeLines.clear();
    }

    @Override
    public void renderGui(GuiGraphics guiGraphics, float partialTick) {
        if (activeLines.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();

        float centerX = width / 2.0f;
        float centerY = height / 2.0f;
        float halfDiag = (float) Math.hypot(centerX, centerY);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        boolean hasVertices = false;

        for (SpeedLine line : activeLines) {
            float partialAge = line.age + partialTick;
            float alpha = line.getAlpha(partialAge);
            if (alpha <= 0.01f) continue;

            float smoothOuter = line.outerRadius + RADIAL_SPEED * (1.0f - partialTick);
            float smoothInner = line.innerRadius + RADIAL_SPEED * (1.0f - partialTick);

            float outerDist = smoothOuter * halfDiag;
            float innerDist = smoothInner * halfDiag;

            float olAngle = line.angle - line.angularWidth;
            float olX = centerX + (float) Math.cos(olAngle) * outerDist;
            float olY = centerY + (float) Math.sin(olAngle) * outerDist;

            float orAngle = line.angle + line.angularWidth;
            float orX = centerX + (float) Math.cos(orAngle) * outerDist;
            float orY = centerY + (float) Math.sin(orAngle) * outerDist;

            float inX = centerX + (float) Math.cos(line.angle) * innerDist;
            float inY = centerY + (float) Math.sin(line.angle) * innerDist;

            buffer.addVertex(olX, olY, 0.0f).setColor(1.0f, 1.0f, 1.0f, alpha);
            buffer.addVertex(orX, orY, 0.0f).setColor(1.0f, 1.0f, 1.0f, alpha);
            buffer.addVertex(inX, inY, 0.0f).setColor(1.0f, 1.0f, 1.0f, alpha * 0.7f);
            hasVertices = true;
        }

        if (hasVertices) {
            MeshData mesh = buffer.build();
            if (mesh != null) {
                BufferUploader.drawWithShader(mesh);
            }
        }

        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
    }
}

