package net.dndats.hackersandslashers.client.utils;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.dndats.hackersandslashers.client.effects.ModShaders;
import net.dndats.hackersandslashers.scripting.enums.VfxTransparencyModifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Helper utility responsible for capturing distortion trail meshes during level render stages
 * and directly dispatching them via raw Blaze3D BufferUploader at AFTER_LEVEL.
 * This completely bypasses external shaderpack (Iris/Oculus) RenderType overrides,
 * ensuring custom screen-space refraction Core Shaders execute faithfully.
 */
@OnlyIn(Dist.CLIENT)
public class DistortionDirectMeshHelper {

    public record VertexRecord(
            float x, float y, float z,
            float r, float g, float b, float a,
            float u, float v,
            int uv1U, int uv1V
    ) {}

    /**
     * Render pass of a recorded quad. DISTORTION quads are drawn first (refracting the captured scene),
     * then VFX_DYNAMIC overlay quads are drawn on top, so layers declared after a distortion
     * layer are not warped by it.
     */
    public enum Pass {
        DISTORTION, SHOCKWAVE_DISTORTION, CRIT_ABERRATION, VFX_DYNAMIC, AFTERIMAGE_GLOW
    }

    /**
     * A recorded quad. Vertices are stored in camera (view) space, and {@code projection}
     * holds the projection matrix that was active when the quad was recorded
     * (e.g. the custom first-person FOV projection).
     */
    public record QuadRecord(
            Pass pass,
            ResourceLocation texture,
            float opacity,
            Matrix4f projection,
            VfxTransparencyModifier transparencyModifier,
            VertexRecord v0,
            VertexRecord v1,
            VertexRecord v2,
            VertexRecord v3
    ) {
        public QuadRecord(
                Pass pass,
                ResourceLocation texture,
                float opacity,
                Matrix4f projection,
                VertexRecord v0,
                VertexRecord v1,
                VertexRecord v2,
                VertexRecord v3
        ) {
            this(pass, texture, opacity, projection, VfxTransparencyModifier.NONE, v0, v1, v2, v3);
        }
    }

    private record GroupKey(
            Pass pass,
            ResourceLocation texture,
            float opacity,
            Matrix4f projection,
            VfxTransparencyModifier transparencyModifier
    ) {}

    private static final List<QuadRecord> QUEUED_QUADS = new ArrayList<>();

    /** View (camera rotation) matrix of the current frame, captured at the recording stage. */
    private static final Matrix4f FRAME_MODEL_VIEW = new Matrix4f();

    /** Cached projection snapshot, reused while the active projection does not change. */
    private static Matrix4f cachedProjection = null;

    public static void clear() {
        QUEUED_QUADS.clear();
        cachedProjection = null;
    }

    public static boolean hasQueuedQuads() {
        return !QUEUED_QUADS.isEmpty();
    }

    /**
     * Sets the view matrix for the current frame. Must be called at the recording stage
     * (AFTER_TRANSLUCENT_BLOCKS) with {@code RenderLevelStageEvent#getModelViewMatrix()},
     * because in 1.21.1 the event PoseStack does not contain the camera rotation.
     */
    public static void setFrameModelView(Matrix4f modelView) {
        FRAME_MODEL_VIEW.set(modelView);
    }

    /**
     * Creates a recorder for a dynamic VFX quad with default transparency.
     */
    public static VertexConsumer createRecordingConsumer(ResourceLocation texture, float opacity) {
        return createRecordingConsumer(texture, opacity, VfxTransparencyModifier.NONE, false);
    }

    /**
     * Creates a recorder specifically using the shockwave distortion Core Shader.
     */
    public static VertexConsumer createShockwaveRecordingConsumer(ResourceLocation texture, float opacity) {
        return new RecordingConsumer(Pass.SHOCKWAVE_DISTORTION, texture, opacity, snapshotProjection(), VfxTransparencyModifier.HAZE, false);
    }


    /**
     * Creates a recorder specifically using the critical hit icon chromatic aberration Core Shader.
     */
    public static VertexConsumer createCritAberrationRecordingConsumer(ResourceLocation texture, float opacity) {
        return new RecordingConsumer(Pass.CRIT_ABERRATION, texture, opacity, snapshotProjection());
    }

    /**
     * Creates a recorder specifically using the afterimage incandescent glow Core Shader.
     */
    public static VertexConsumer createAfterimageRecordingConsumer(ResourceLocation texture, float opacity) {
        return new RecordingConsumer(Pass.AFTERIMAGE_GLOW, texture, opacity, snapshotProjection());
    }

    /**
     * Determines whether a VFX layer should be recorded into the multi-pass direct mesh queue.
     * Used when external shaderpacks (Iris/Oculus) override RenderType shaders so distortion,
     * emissive, and post-distortion layers execute cleanly at AFTER_LEVEL.
     */
    public static boolean shouldRecordDirect(
            boolean shadersActive,
            boolean hasTransparencyModifier,
            boolean hasAnyEmissive,
            boolean afterDistortion
    ) {
        return shadersActive && (hasTransparencyModifier || hasAnyEmissive || afterDistortion);
    }

    /**
     * Creates a recorder whose pass is resolved from the optional {@link VfxTransparencyModifier}.
     */
    public static VertexConsumer createRecordingConsumer(ResourceLocation texture, float opacity, VfxTransparencyModifier transparencyModifier) {
        return createRecordingConsumer(texture, opacity, transparencyModifier, false);
    }

    /**
     * Creates a recorder whose pass is resolved from the optional {@link VfxTransparencyModifier} and view-space mode.
     *
     * @param viewSpace True only when vertices are already in view space (skipping {@code FRAME_MODEL_VIEW});
     *                  false for world-relative or camera-relative world coordinates (including {@code THIRD_PERSON_MODEL}).
     */
    public static VertexConsumer createRecordingConsumer(ResourceLocation texture, float opacity, VfxTransparencyModifier transparencyModifier, boolean viewSpace) {
        VfxTransparencyModifier resolved = transparencyModifier != null ? transparencyModifier : VfxTransparencyModifier.NONE;
        Pass pass = resolved.isActive() ? Pass.DISTORTION : Pass.VFX_DYNAMIC;
        return new RecordingConsumer(pass, texture, opacity, snapshotProjection(), resolved, viewSpace);
    }

    /**
     * Snapshots the currently active projection matrix, reusing the previous snapshot
     * when unchanged to avoid allocating a matrix per consumer.
     */
    private static Matrix4f snapshotProjection() {
        Matrix4f current = RenderSystem.getProjectionMatrix();
        if (cachedProjection == null || !cachedProjection.equals(current)) {
            cachedProjection = new Matrix4f(current);
        }
        return cachedProjection;
    }

    /**
     * Renders all collected quads directly via BufferUploader.
     * Distortion quads are dispatched first to refract the composited scene,
     * followed by overlay quads drawn on top to prevent visual warping.
     */
    public static void renderAll() {
        if (QUEUED_QUADS.isEmpty()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();

        Map<GroupKey, List<QuadRecord>> distortionGroups = new LinkedHashMap<>();
        Map<GroupKey, List<QuadRecord>> overlayGroups = new LinkedHashMap<>();
        for (QuadRecord q : QUEUED_QUADS) {
            boolean isDistort = (q.pass() == Pass.DISTORTION || q.pass() == Pass.SHOCKWAVE_DISTORTION);
            Map<GroupKey, List<QuadRecord>> target = isDistort ? distortionGroups : overlayGroups;
            float keyOpacity = (isDistort || q.pass() == Pass.AFTERIMAGE_GLOW) ? q.opacity() : 1.0f;
            target.computeIfAbsent(new GroupKey(q.pass(), q.texture(), keyOpacity, q.projection(), q.transparencyModifier()), k -> new ArrayList<>()).add(q);
        }

        ShaderInstance distortionShader = ModShaders.getTrailDistortionShader();
        ShaderInstance shockwaveShader = ModShaders.getShockwaveDistortionShader();
        int capturedTexId = -1;
        if (!distortionGroups.isEmpty() && (distortionShader != null || shockwaveShader != null)) {
            DistortionFrameBufferHelper.captureScreen(mc.getMainRenderTarget());
            capturedTexId = DistortionFrameBufferHelper.getCapturedTextureId();
        }

        Matrix4f previousProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting previousSorting = RenderSystem.getVertexSorting();
        Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
        modelViewStack.pushMatrix();
        modelViewStack.identity();
        RenderSystem.applyModelViewMatrix();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        if (capturedTexId > 0) {
            var window = mc.getWindow();
            if (distortionShader != null && distortionShader.SCREEN_SIZE != null) {
                distortionShader.SCREEN_SIZE.set((float) window.getWidth(), (float) window.getHeight());
            }
            if (shockwaveShader != null && shockwaveShader.SCREEN_SIZE != null) {
                shockwaveShader.SCREEN_SIZE.set((float) window.getWidth(), (float) window.getHeight());
            }
            for (Map.Entry<GroupKey, List<QuadRecord>> entry : distortionGroups.entrySet()) {
                ShaderInstance activeShader;
                if (entry.getKey().pass() == Pass.SHOCKWAVE_DISTORTION) {
                    activeShader = shockwaveShader != null ? shockwaveShader : distortionShader;
                } else {
                    activeShader = distortionShader;
                }
                if (activeShader != null) {
                    drawDistortionGroup(entry.getKey(), entry.getValue(), activeShader, capturedTexId);
                }
            }
            RenderSystem.setShaderTexture(1, 0);
        }

        for (Map.Entry<GroupKey, List<QuadRecord>> entry : overlayGroups.entrySet()) {
            drawOverlayGroup(mc, entry.getKey(), entry.getValue());
        }

        modelViewStack.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(previousProjection, previousSorting);

        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        QUEUED_QUADS.clear();
    }

    /**
     * Draws a grouped batch of distortion quads using the specified distortion shader and captured screen texture.
     *
     * @param key The rendering configuration group key.
     * @param quads The list of recorded distortion quads to render.
     * @param shader The active distortion shader instance.
     * @param capturedTexId The OpenGL texture identifier for the captured scene framebuffer.
     */
    private static void drawDistortionGroup(GroupKey key, List<QuadRecord> quads, ShaderInstance shader, int capturedTexId) {
        RenderSystem.setProjectionMatrix(key.projection(), VertexSorting.DISTANCE_TO_ORIGIN);

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        for (QuadRecord q : quads) {
            addEntityVertex(buffer, q.v0());
            addEntityVertex(buffer, q.v1());
            addEntityVertex(buffer, q.v2());
            addEntityVertex(buffer, q.v3());
        }

        MeshData mesh = buffer.build();
        if (mesh != null) {
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, key.texture());
            Minecraft.getInstance().getTextureManager().getTexture(key.texture()).setFilter(true, false);
            RenderSystem.setShaderTexture(1, capturedTexId);
            RenderSystem.setShaderTexture(2, DistortionFrameBufferHelper.getCapturedDepthTextureId());
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, key.opacity());
            var cfgUniform = shader.safeGetUniform("DistortionConfig");
            if (cfgUniform != null) {
                VfxTransparencyModifier mod = key.transparencyModifier() != null && key.transparencyModifier().isActive()
                        ? key.transparencyModifier()
                        : VfxTransparencyModifier.HAZE;
                cfgUniform.set(mod.getShaderTypeVal(), mod.getFixedIntensity(), 0.0f, 0.0f);
            }
            var paramsUniform = shader.safeGetUniform("VfxParams");
            if (paramsUniform != null) {
                paramsUniform.set(0.0f, 0.0f, 1.0f, 0.0f);
            }
            BufferUploader.drawWithShader(mesh);
            if (paramsUniform != null) {
                paramsUniform.set(0.0f, 0.0f, 0.0f, 0.0f);
            }
            RenderSystem.setShaderTexture(2, 0);
        }
    }

    /**
     * Dispatches an overlay quad group using appropriate Core Shaders or blend pipelines.
     * Core glow and additive passes utilize the custom core glow shader when available
     * to preserve incandescent emissive radiance across external shader environments.
     *
     * @param mc The Minecraft client instance.
     * @param key The rendering configuration group key.
     * @param quads The list of recorded overlay quads to render.
     */
    private static void drawOverlayGroup(Minecraft mc, GroupKey key, List<QuadRecord> quads) {
        RenderSystem.setProjectionMatrix(key.projection(), VertexSorting.DISTANCE_TO_ORIGIN);

        if (key.pass() == Pass.CRIT_ABERRATION) {
            ShaderInstance critAberrationShader = ModShaders.getCritGlowShader();
            if (critAberrationShader != null) {
                BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
                for (QuadRecord q : quads) {
                    addEntityVertex(buffer, q.v0());
                    addEntityVertex(buffer, q.v1());
                    addEntityVertex(buffer, q.v2());
                    addEntityVertex(buffer, q.v3());
                }

                MeshData mesh = buffer.build();
                if (mesh != null) {
                    RenderSystem.defaultBlendFunc();
                    RenderSystem.setShader(() -> critAberrationShader);
                    RenderSystem.setShaderTexture(0, key.texture());
                    mc.getTextureManager().getTexture(key.texture()).setFilter(true, false);
                    RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, key.opacity());
                    BufferUploader.drawWithShader(mesh);
                }
                return;
            }
        }

        if (key.pass() == Pass.VFX_DYNAMIC) {
            ShaderInstance vfxDynamicShader = ModShaders.getVfxDynamicShader();
            if (vfxDynamicShader != null) {
                BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
                for (QuadRecord q : quads) {
                    addEntityVertex(buffer, q.v0());
                    addEntityVertex(buffer, q.v1());
                    addEntityVertex(buffer, q.v2());
                    addEntityVertex(buffer, q.v3());
                }

                MeshData mesh = buffer.build();
                if (mesh != null) {
                    RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                    RenderSystem.setShader(() -> vfxDynamicShader);
                    RenderSystem.setShaderTexture(0, key.texture());
                    mc.getTextureManager().getTexture(key.texture()).setFilter(true, false);
                    RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
                    var paramsUniform = vfxDynamicShader.safeGetUniform("VfxParams");
                    if (paramsUniform != null) {
                        paramsUniform.set(0.0f, 0.0f, 1.0f, 0.0f);
                    }
                    BufferUploader.drawWithShader(mesh);
                    if (paramsUniform != null) {
                        paramsUniform.set(0.0f, 0.0f, 0.0f, 0.0f);
                    }
                }
                return;
            }
        }

        if (key.pass() == Pass.AFTERIMAGE_GLOW) {
            ShaderInstance afterimageGlowShader = ModShaders.getAfterimageGlowShader();
            if (afterimageGlowShader != null) {
                BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
                for (QuadRecord q : quads) {
                    addEntityVertex(buffer, q.v0());
                    addEntityVertex(buffer, q.v1());
                    addEntityVertex(buffer, q.v2());
                    addEntityVertex(buffer, q.v3());
                }

                MeshData mesh = buffer.build();
                if (mesh != null) {
                    RenderSystem.enablePolygonOffset();
                    RenderSystem.polygonOffset(-1.0f, -10.0f);
                    RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                    RenderSystem.setShader(() -> afterimageGlowShader);
                    RenderSystem.setShaderTexture(0, key.texture());
                    mc.getTextureManager().getTexture(key.texture()).setFilter(true, false);
                    RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, key.opacity());
                    BufferUploader.drawWithShader(mesh);
                    RenderSystem.disablePolygonOffset();
                }
                return;
            }
        }

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (QuadRecord q : quads) {
            addOverlayVertex(buffer, q.v0());
            addOverlayVertex(buffer, q.v1());
            addOverlayVertex(buffer, q.v2());
            addOverlayVertex(buffer, q.v3());
        }

        MeshData mesh = buffer.build();
        if (mesh != null) {
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, key.texture());
            mc.getTextureManager().getTexture(key.texture()).setFilter(true, false);
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            BufferUploader.drawWithShader(mesh);
        }
    }

    private static void addEntityVertex(BufferBuilder buffer, VertexRecord v) {
        buffer.addVertex(v.x(), v.y(), v.z())
                .setColor(v.r(), v.g(), v.b(), v.a())
                .setUv(v.u(), v.v())
                .setUv1(v.uv1U(), v.uv1V())
                .setLight(15728880)
                .setNormal(0.0f, 1.0f, 0.0f);
    }

    private static void addOverlayVertex(BufferBuilder buffer, VertexRecord v) {
        buffer.addVertex(v.x(), v.y(), v.z())
                .setUv(v.u(), v.v())
                .setColor(v.r(), v.g(), v.b(), v.a());
    }

    private static class RecordingConsumer implements VertexConsumer {
        private final Pass pass;
        private final ResourceLocation texture;
        private final float opacity;
        private final Matrix4f projection;
        private final VfxTransparencyModifier transparencyModifier;
        private final Vector3f scratch = new Vector3f();

        private final VertexRecord[] tempVertices = new VertexRecord[4];
        private int count = 0;
        private boolean vertexPending = false;

        private float curX, curY, curZ;
        private float curR = 1.0f, curG = 1.0f, curB = 1.0f, curA = 1.0f;
        private float curU = 0.0f, curV = 0.0f;
        private int curUv1U = OverlayTexture.NO_OVERLAY & 0xFFFF;
        private int curUv1V = (OverlayTexture.NO_OVERLAY >>> 16) & 0xFFFF;

        private final boolean viewSpace;

        public RecordingConsumer(Pass pass, ResourceLocation texture, float opacity, Matrix4f projection, VfxTransparencyModifier transparencyModifier, boolean viewSpace) {
            this.pass = pass;
            this.texture = texture;
            this.opacity = opacity;
            this.projection = projection;
            this.transparencyModifier = transparencyModifier != null ? transparencyModifier : VfxTransparencyModifier.NONE;
            this.viewSpace = viewSpace;
        }

        public RecordingConsumer(Pass pass, ResourceLocation texture, float opacity, Matrix4f projection) {
            this(pass, texture, opacity, projection, VfxTransparencyModifier.NONE, false);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            commitPendingVertex();
            if (this.viewSpace) {
                this.curX = x;
                this.curY = y;
                this.curZ = z;
            } else {
                FRAME_MODEL_VIEW.transformPosition(x, y, z, scratch);
                this.curX = scratch.x;
                this.curY = scratch.y;
                this.curZ = scratch.z;
            }
            this.vertexPending = true;
            return this;
        }

        @Override
        public VertexConsumer addVertex(Matrix4f pose, float x, float y, float z) {
            float tx = pose.m00() * x + pose.m10() * y + pose.m20() * z + pose.m30();
            float ty = pose.m01() * x + pose.m11() * y + pose.m21() * z + pose.m31();
            float tz = pose.m02() * x + pose.m12() * y + pose.m22() * z + pose.m32();
            return this.addVertex(tx, ty, tz);
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            this.curR = r / 255.0f;
            this.curG = g / 255.0f;
            this.curB = b / 255.0f;
            this.curA = a / 255.0f;
            return this;
        }

        public VertexConsumer setColor(float r, float g, float b, float a) {
            this.curR = r;
            this.curG = g;
            this.curB = b;
            this.curA = a;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.curU = u;
            this.curV = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            this.curUv1U = u;
            this.curUv1V = v;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            commitPendingVertex();
            return this;
        }

        @Override
        public VertexConsumer setLight(int light) {
            return this;
        }

        @Override
        public VertexConsumer setOverlay(int overlay) {
            this.curUv1U = overlay & 0xFFFF;
            this.curUv1V = (overlay >>> 16) & 0xFFFF;
            return this;
        }

        private void commitPendingVertex() {
            if (vertexPending) {
                if (count < 4) {
                    tempVertices[count] = new VertexRecord(curX, curY, curZ, curR, curG, curB, curA, curU, curV, curUv1U, curUv1V);
                    count++;
                    if (count == 4) {
                        QUEUED_QUADS.add(new QuadRecord(pass, texture, opacity, projection, transparencyModifier, tempVertices[0], tempVertices[1], tempVertices[2], tempVertices[3]));
                        count = 0;
                    }
                }
                vertexPending = false;
            }
        }
    }
}
