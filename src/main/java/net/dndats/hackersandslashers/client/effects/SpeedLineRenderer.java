package net.dndats.hackersandslashers.client.effects;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@OnlyIn(Dist.CLIENT)
public class SpeedLineRenderer {

    // ─── Tuning Constants ───────────────────────────────────────────────────────

    /** How many new lines spawn per tick while dodging */
    private static final int SPAWN_RATE = 4;

    /** Minimum / maximum lifetime of a single line (ticks) */
    private static final int MIN_LIFETIME = 4;
    private static final int MAX_LIFETIME = 7;

    /**
     * Outer radius as a fraction of the half-diagonal of the screen.
     * Values > 1.0 mean the line starts slightly off-screen (nice bleed effect).
     */
    private static final float OUTER_RADIUS_MIN = 1.05f;
    private static final float OUTER_RADIUS_MAX = 1.05f;

    /**
     * The line length is 20% of the screen half-diagonal measured inward
     * from the outer radius. So inner = outer - 0.20.
     */
    private static final float LINE_LENGTH_FRACTION = 0.20f;

    /** Angular half-width of each triangle (radians). Smaller = thinner lines. */
    private static final float ANGULAR_WIDTH_MIN = 0.006f;
    private static final float ANGULAR_WIDTH_MAX = 0.022f;

    /** Peak alpha for speed lines */
    private static final float BASE_ALPHA = 0.45f;

    /** How fast lines contract inward per tick (fraction of half-diagonal) */
    private static final float RADIAL_SPEED = 0.025f;

    // ─── State ──────────────────────────────────────────────────────────────────

    private static final List<SpeedLine> activeLines = new ArrayList<>();

    // ─── Inner Data Class ───────────────────────────────────────────────────────

    private static class SpeedLine {
        final float angle; // radians, position around the screen center
        final float angularWidth; // half-width in radians
        final int maxAge; // lifetime in ticks
        float outerRadius; // current outer radius (shrinks over time)
        float innerRadius; // current inner radius (shrinks over time)
        int age; // current age in ticks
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

        /** Returns 0..1 alpha envelope: quick fade-in, smooth fade-out */
        float getAlpha(float partialAge) {
            float progress = partialAge / maxAge;
            // Fast attack (first 20% of life), smooth release
            if (progress < 0.2f) {
                return BASE_ALPHA * alphaMod * (progress / 0.2f);
            }
            // Quadratic ease-out for the remaining 80%
            float release = (progress - 0.2f) / 0.8f;
            return BASE_ALPHA * alphaMod * (1.0f - release * release);
        }

        boolean isDead() {
            return age >= maxAge;
        }
    }

    // ─── Tick Logic ─────────────────────────────────────────────────────────────

    public static int activeSpeedLineTicks = 0;
    private static double smoothedSpeed = 0.0;

    public static void triggerSpeedLines(int ticks) {
        activeSpeedLineTicks = ticks;
    }

    public static void tick() {
        if (!net.dndats.hackersandslashers.config.ClientConfig.ENABLE_SPEEDLINES.get()) {
            activeLines.clear();
            activeSpeedLineTicks = 0;
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        // Age existing lines FIRST
        Iterator<SpeedLine> it = activeLines.iterator();
        while (it.hasNext()) {
            SpeedLine line = it.next();
            line.age++;
            // Apenas a ponta (innerRadius) avança para o centro, esticando a linha.
            // O outerRadius fica fixo (ancorado) na borda, escondendo a reta de nascimento.
            line.innerRadius -= RADIAL_SPEED;
            if (line.isDead()) {
                it.remove();
            }
        }

        if (player == null || !mc.options.getCameraType().isFirstPerson()) return;

        net.minecraft.world.phys.Vec3 delta = player.getDeltaMovement();
        double actualSpeed = delta.length();
        
        // Suaviza a velocidade para manter as linhas vivas mesmo após o pico inicial do dash
        smoothedSpeed = net.minecraft.util.Mth.lerp(0.15, smoothedSpeed, actualSpeed);
        
        boolean isSprinting = player.isSprinting();
        
        if (activeSpeedLineTicks > 0 || isSprinting) {
            if (activeSpeedLineTicks > 0) activeSpeedLineTicks--;

            // O "Burst" é a diferença entre a velocidade atual e a suavizada.
            // Quando a habilidade joga a velocidade lá no alto de uma vez, burst é grande.
            double burst = Math.max(0, actualSpeed - smoothedSpeed);
            double visualSpeed = smoothedSpeed + burst;

            if (visualSpeed > 0.05) {
                // Calculate camera vectors
                float yRot = player.getYRot() * (float) (Math.PI / 180.0);
                net.minecraft.world.phys.Vec3 view = player.getViewVector(1.0f);
                net.minecraft.world.phys.Vec3 right = new net.minecraft.world.phys.Vec3(-Math.cos(yRot), 0, -Math.sin(yRot)).normalize();
                net.minecraft.world.phys.Vec3 up = right.cross(view).normalize();

                double vFwd = delta.dot(view);
                double vRight = delta.dot(right);
                double vUp = delta.dot(up);

                // Determine spawn rate based on visual speed (burst + smooth)
                int count = Math.min((int) (visualSpeed * 6), 8);
                if (count < 1 && visualSpeed > 0.1) count = 1;
                
                boolean isJustSprinting = (activeSpeedLineTicks <= 0 && isSprinting);
                if (isJustSprinting) {
                    count = (int) (actualSpeed * 5);
                    if (count < 1 && actualSpeed > 0.1) count = 1;
                }

                ThreadLocalRandom rng = ThreadLocalRandom.current();
                double lateralSpeed = Math.hypot(vRight, vUp);

                for (int i = 0; i < count; i++) {
                    float angle;

                    if (lateralSpeed > 0.1 && rng.nextFloat() > (vFwd / (actualSpeed + 0.001))) {
                        double baseAngle = Math.atan2(-vUp, vRight);
                        angle = (float) (baseAngle + rng.nextDouble(-1.2, 1.2));
                    } else {
                        angle = rng.nextFloat() * (float) (Math.PI * 2.0);
                    }

                    float angularWidth = rng.nextFloat(ANGULAR_WIDTH_MIN, ANGULAR_WIDTH_MAX);
                    float outerR = OUTER_RADIUS_MAX;

                    float verticality = (float) Math.abs(Math.sin(angle));
                    
                    float speedFactor = (float) (actualSpeed / 0.28); // 0.28 is roughly vanilla sprint speed
                    
                    // O bônus de burst faz a linha ser MUITO mais comprida no momento inicial (aumento de velocidade)
                    float dynamicLength = LINE_LENGTH_FRACTION * speedFactor * (1.0f + (float) (burst * 1.5f));
                    
                    // Limita a linha para ocupar no máximo 40% da tela (0.4f do raio)
                    dynamicLength = Math.min(dynamicLength, 0.40f);
                    
                    // Encurta nas verticais
                    float lengthFraction = dynamicLength * (1.0f - (0.5f * verticality));

                    float innerR = outerR - lengthFraction;
                    int lifetime = rng.nextInt(MIN_LIFETIME, MAX_LIFETIME + 1);
                    float alphaMod = Math.min(1.0f, speedFactor);

                    activeLines.add(new SpeedLine(angle, angularWidth, outerR, innerR, lifetime, alphaMod));
                }
            }
        } else {
            // Decai a velocidade quando não está spawnando
            smoothedSpeed = net.minecraft.util.Mth.lerp(0.1, smoothedSpeed, 0);
        }
    }

    // ─── Render Logic ───────────────────────────────────────────────────────────

    public static void render(GuiGraphics guiGraphics, float partialTick) {
        if (activeLines.isEmpty() || !Minecraft.getInstance().options.getCameraType().isFirstPerson())
            return;

        Minecraft mc = Minecraft.getInstance();
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        float centerX = screenW * 0.5f;
        float centerY = screenH * 0.5f;
        float halfDiag = (float) Math.sqrt(centerX * centerX + centerY * centerY);

        Matrix4f matrix = guiGraphics.pose().last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        RenderSystem.disableDepthTest();

        RenderSystem.disableCull();

        BufferBuilder buffer = Tesselator.getInstance().begin(
                VertexFormat.Mode.TRIANGLES,
                DefaultVertexFormat.POSITION_COLOR);

        boolean hasVertices = false;

        for (SpeedLine line : activeLines) {
            float partialAge = line.age + partialTick;
            float alpha = line.getAlpha(partialAge);
            if (alpha <= 0.01f)
                continue;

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

            int a = (int) (alpha * 255);

            buffer.addVertex(matrix, olX, olY, 0).setColor(255, 255, 255, a);
            buffer.addVertex(matrix, orX, orY, 0).setColor(255, 255, 255, a);
            buffer.addVertex(matrix, inX, inY, 0).setColor(255, 255, 255, a);
            hasVertices = true;
        }

        if (hasVertices) {
            MeshData mesh = buffer.build();
            if (mesh != null) {
                BufferUploader.drawWithShader(mesh);
            }
        }

        RenderSystem.enableCull(); 
        RenderSystem.enableDepthTest(); 
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

}
