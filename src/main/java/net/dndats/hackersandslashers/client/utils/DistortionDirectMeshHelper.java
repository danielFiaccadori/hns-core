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
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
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
            float u, float v
    ) {}

    /**
     * Render pass of a recorded quad. DISTORTION quads are drawn first (refracting the captured scene),
     * then TRANSLUCENT/ADDITIVE overlay quads are drawn on top, so layers declared after a distortion
     * layer are not warped by it.
     */
    public enum Pass {
        DISTORTION, SHOCKWAVE_DISTORTION, CRIT_ABERRATION, TRANSLUCENT, ADDITIVE, CORE_GLOW, AFTERIMAGE_GLOW;

        public static Pass fromBlendMode(String blendMode) {
            if ("crit_aberration".equalsIgnoreCase(blendMode)) return CRIT_ABERRATION;
            if ("shockwave_distortion".equalsIgnoreCase(blendMode)) return SHOCKWAVE_DISTORTION;
            if (ModRenderTypes.isDistortionBlendMode(blendMode)) return DISTORTION;
            if (ModRenderTypes.isCoreGlowBlendMode(blendMode)) return CORE_GLOW;
            if ("additive".equalsIgnoreCase(blendMode)) return ADDITIVE;
            return TRANSLUCENT;
        }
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
            String distortionType,
            float distortionIntensity,
            String blendMode,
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
            this(pass, texture, opacity, projection, "haze", 1.0f, "translucent", v0, v1, v2, v3);
        }
    }

    private record GroupKey(
            Pass pass,
            ResourceLocation texture,
            float opacity,
            Matrix4f projection,
            String distortionType,
            float distortionIntensity,
            String blendMode
    ) {
        public GroupKey(Pass pass, ResourceLocation texture, float opacity, Matrix4f projection) {
            this(pass, texture, opacity, projection, "haze", 1.0f, "translucent");
        }
    }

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
     * Creates a recorder for a distortion quad with default parameters.
     */
    public static VertexConsumer createRecordingConsumer(ResourceLocation texture, float opacity) {
        return createRecordingConsumer(texture, opacity, "translucent", null);
    }

    /**
     * Creates a recorder specifically using the shockwave distortion Core Shader.
     */
    public static VertexConsumer createShockwaveRecordingConsumer(ResourceLocation texture, float opacity) {
        return new RecordingConsumer(Pass.SHOCKWAVE_DISTORTION, texture, opacity, snapshotProjection(), "haze", 1.0f, "translucent");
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
     * Creates a recorder whose pass is resolved from the layer blend mode and optional distortion settings.
     */
    public static VertexConsumer createRecordingConsumer(ResourceLocation texture, float opacity, String blendMode, TrailLayer.TrailDistortionConfig distortion) {
        return createRecordingConsumer(texture, opacity, blendMode, distortion, false);
    }

    public static VertexConsumer createRecordingConsumer(ResourceLocation texture, float opacity, String blendMode, TrailLayer.TrailDistortionConfig distortion, boolean cameraSpace) {
        if (distortion != null) {
            return new RecordingConsumer(Pass.DISTORTION, texture, opacity, snapshotProjection(), distortion.getType(), distortion.getIntensity(), blendMode, cameraSpace);
        }
        return new RecordingConsumer(Pass.fromBlendMode(blendMode), texture, opacity, snapshotProjection(), "haze", 1.0f, blendMode, cameraSpace);
    }

    /**
     * Creates a recorder whose pass is resolved from the layer blend mode. Non-distortion layers
     * recorded here are drawn on top of the distortion pass at AFTER_LEVEL.
     */
    public static VertexConsumer createRecordingConsumer(ResourceLocation texture, float opacity, String blendMode) {
        return createRecordingConsumer(texture, opacity, blendMode, null, false);
    }

    public static VertexConsumer createRecordingConsumer(ResourceLocation texture, float opacity, String blendMode, boolean cameraSpace) {
        return createRecordingConsumer(texture, opacity, blendMode, null, cameraSpace);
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
            float keyOpacity = (isDistort || q.pass() == Pass.CORE_GLOW || q.pass() == Pass.ADDITIVE || q.pass() == Pass.AFTERIMAGE_GLOW) ? q.opacity() : 1.0f;
            target.computeIfAbsent(new GroupKey(q.pass(), q.texture(), keyOpacity, q.projection(), q.distortionType(), q.distortionIntensity(), q.blendMode()), k -> new ArrayList<>()).add(q);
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
            RenderSystem.setShaderTexture(1, capturedTexId);
            RenderSystem.setShaderTexture(2, DistortionFrameBufferHelper.getCapturedDepthTextureId());
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, key.opacity());
            var cfgUniform = shader.safeGetUniform("DistortionConfig");
            if (cfgUniform != null) {
                cfgUniform.set(
                        ModRenderTypes.toDistortionTypeVal(key.distortionType()),
                        key.distortionIntensity(),
                        ModRenderTypes.toBlendModeVal(key.blendMode()),
                        0.0f
                );
            }
            BufferUploader.drawWithShader(mesh);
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

        if (key.pass() == Pass.CORE_GLOW) {
            ShaderInstance coreGlowShader = ModShaders.getTrailCoreGlowShader();
            if (coreGlowShader != null) {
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
                    RenderSystem.setShader(() -> coreGlowShader);
                    RenderSystem.setShaderTexture(0, key.texture());
                    mc.getTextureManager().getTexture(key.texture()).setFilter(true, false);
                    RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, key.opacity());
                    BufferUploader.drawWithShader(mesh);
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
            if (key.pass() == Pass.ADDITIVE) {
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            } else {
                RenderSystem.defaultBlendFunc();
            }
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
                .setOverlay(OverlayTexture.NO_OVERLAY)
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
        private final String distortionType;
        private final float distortionIntensity;
        private final String blendMode;
        private final Vector3f scratch = new Vector3f();

        private final VertexRecord[] tempVertices = new VertexRecord[4];
        private int count = 0;
        private boolean vertexPending = false;

        private float curX, curY, curZ;
        private float curR = 1.0f, curG = 1.0f, curB = 1.0f, curA = 1.0f;
        private float curU = 0.0f, curV = 0.0f;

        private final boolean cameraSpace;

        public RecordingConsumer(Pass pass, ResourceLocation texture, float opacity, Matrix4f projection, String distortionType, float distortionIntensity, String blendMode, boolean cameraSpace) {
            this.pass = pass;
            this.texture = texture;
            this.opacity = opacity;
            this.projection = projection;
            this.distortionType = distortionType != null ? distortionType : "haze";
            this.distortionIntensity = distortionIntensity > 0.0f ? distortionIntensity : 1.0f;
            this.blendMode = blendMode != null ? blendMode : "translucent";
            this.cameraSpace = cameraSpace;
        }

        public RecordingConsumer(Pass pass, ResourceLocation texture, float opacity, Matrix4f projection, String distortionType, float distortionIntensity, String blendMode) {
            this(pass, texture, opacity, projection, distortionType, distortionIntensity, blendMode, false);
        }

        public RecordingConsumer(Pass pass, ResourceLocation texture, float opacity, Matrix4f projection) {
            this(pass, texture, opacity, projection, "haze", 1.0f, "translucent", false);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            commitPendingVertex();
            if (this.cameraSpace) {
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
            return this;
        }

        private void commitPendingVertex() {
            if (vertexPending) {
                if (count < 4) {
                    tempVertices[count] = new VertexRecord(curX, curY, curZ, curR, curG, curB, curA, curU, curV);
                    count++;
                    if (count == 4) {
                        QUEUED_QUADS.add(new QuadRecord(pass, texture, opacity, projection, distortionType, distortionIntensity, blendMode, tempVertices[0], tempVertices[1], tempVertices[2], tempVertices[3]));
                        count = 0;
                    }
                }
                vertexPending = false;
            }
        }
    }
}
