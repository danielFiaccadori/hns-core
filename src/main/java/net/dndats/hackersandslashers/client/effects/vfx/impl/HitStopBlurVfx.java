package net.dndats.hackersandslashers.client.effects.vfx.impl;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.dndats.hackersandslashers.client.effects.ModShaders;
import net.dndats.hackersandslashers.client.effects.vfx.IScreenVfx;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

/**
 * Directional screen-space motion blur effect with an elliptical focal deadzone.
 * Applied during hitstop freeze frames when the player connects a strike in motion.
 */
@OnlyIn(Dist.CLIENT)
public class HitStopBlurVfx implements IScreenVfx {

    public static final String ID = "motion_blur";

    private final int totalTicks;
    private int remainingTicks;

    private final float motionU;
    private final float motionV;
    private final float forwardIntensity;
    private final float baseStrength;

    private final float focalCenterX;
    private final float focalCenterY;
    private final float focalRadiusX;
    private final float focalRadiusY;

    public HitStopBlurVfx(Player player, @Nullable Entity target, int ticks) {
        this(player, target, ticks, 1.0f);
    }

    public HitStopBlurVfx(Player player, @Nullable Entity target, int ticks, float intensityMultiplier) {
        this.totalTicks = Math.max(1, ticks);
        this.remainingTicks = totalTicks;

        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 velocity = player != null ? player.getDeltaMovement() : Vec3.ZERO;
        double speed = velocity.length();

        // If player has negligible velocity (e.g. test command), use camera forward vector for demonstration
        if (speed < 0.04) {
            velocity = new Vec3(camera.getLookVector()).scale(0.35);
            speed = velocity.length();
        }

        Vector3f look = camera.getLookVector();
        Vector3f up = camera.getUpVector();
        Vector3f right = new Vector3f(camera.getLeftVector()).mul(-1.0f);

        // Project world velocity into camera coordinate space
        float vForward = (float) (velocity.x * look.x + velocity.y * look.y + velocity.z * look.z);
        float vRight   = (float) (velocity.x * right.x + velocity.y * right.y + velocity.z * right.z);
        float vUp      = (float) (velocity.x * up.x + velocity.y * up.y + velocity.z * up.z);

        float speedFactor = (float) Mth.clamp((speed - 0.04) / 0.30, 0.0, 1.0);

        this.motionU = -vRight * 0.045f * intensityMultiplier;
        this.motionV = -vUp * 0.045f * intensityMultiplier;
        this.forwardIntensity = vForward * 0.060f * intensityMultiplier;
        this.baseStrength = Math.min(1.0f, Math.max(0.70f, speedFactor) * intensityMultiplier);

        boolean isFirstPerson = mc.options.getCameraType().isFirstPerson();
        if (isFirstPerson) {
            this.focalCenterX = 0.5f;
            this.focalCenterY = 0.5f;
            this.focalRadiusX = 0.14f;
            this.focalRadiusY = 0.20f;
        } else {
            this.focalCenterX = 0.5f;
            this.focalCenterY = 0.48f;
            this.focalRadiusX = 0.16f;
            this.focalRadiusY = 0.24f;
        }
    }

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public boolean isFinished() {
        return remainingTicks <= 0 || baseStrength <= 0.001f;
    }

    @Override
    public void tick() {
        if (remainingTicks > 0) {
            remainingTicks--;
        }
    }

    @Override
    public void cancel() {
        remainingTicks = 0;
    }

    @Override
    public void renderScreen(RenderLevelStageEvent event, int capturedTextureId) {
        if (isFinished()) return;

        ShaderInstance shader = ModShaders.getHitstopMotionBlurShader();
        if (shader == null) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        float progress = (float) remainingTicks / (float) totalTicks;
        float currentStrength = baseStrength * progress;
        if (currentStrength <= 0.001f) return;

        Matrix4f previousProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting previousSorting = RenderSystem.getVertexSorting();
        Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
        modelViewStack.pushMatrix();
        modelViewStack.identity();
        RenderSystem.applyModelViewMatrix();

        Matrix4f identity = new Matrix4f().identity();
        RenderSystem.setProjectionMatrix(identity, VertexSorting.DISTANCE_TO_ORIGIN);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        var window = mc.getWindow();
        if (shader.SCREEN_SIZE != null) {
            shader.SCREEN_SIZE.set((float) window.getWidth(), (float) window.getHeight());
        }
        Uniform uScreenSize = shader.getUniform("ScreenSize");
        if (uScreenSize != null) {
            uScreenSize.set((float) window.getWidth(), (float) window.getHeight());
        }
        Uniform uMotion = shader.getUniform("MotionVector");
        if (uMotion != null) {
            uMotion.set(motionU, motionV);
        }
        Uniform uForward = shader.getUniform("ForwardIntensity");
        if (uForward != null) {
            uForward.set(forwardIntensity);
        }
        Uniform uCenter = shader.getUniform("FocalCenter");
        if (uCenter != null) {
            uCenter.set(focalCenterX, focalCenterY);
        }
        Uniform uRadius = shader.getUniform("FocalRadius");
        if (uRadius != null) {
            uRadius.set(focalRadiusX, focalRadiusY);
        }
        Uniform uStrength = shader.getUniform("BlurStrength");
        if (uStrength != null) {
            uStrength.set(currentStrength);
        }

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(-1.0f, -1.0f, 0.0f).setUv(0.0f, 0.0f).setColor(1.0f, 1.0f, 1.0f, 1.0f);
        buffer.addVertex(1.0f, -1.0f, 0.0f).setUv(1.0f, 0.0f).setColor(1.0f, 1.0f, 1.0f, 1.0f);
        buffer.addVertex(1.0f, 1.0f, 0.0f).setUv(1.0f, 1.0f).setColor(1.0f, 1.0f, 1.0f, 1.0f);
        buffer.addVertex(-1.0f, 1.0f, 0.0f).setUv(0.0f, 1.0f).setColor(1.0f, 1.0f, 1.0f, 1.0f);

        MeshData mesh = buffer.build();
        if (mesh != null) {
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, capturedTextureId);
            BufferUploader.drawWithShader(mesh);
        }

        modelViewStack.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(previousProjection, previousSorting);

        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
    }
}

