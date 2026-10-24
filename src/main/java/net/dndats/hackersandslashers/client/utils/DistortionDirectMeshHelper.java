package net.dndats.hackersandslashers.client.utils;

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
import net.minecraft.client.Minecraft;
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
     * A recorded quad. Vertices are stored in camera (view) space, and {@code projection}
     * holds the projection matrix that was active when the quad was recorded
     * (e.g. the custom first-person FOV projection).
     */
    public record QuadRecord(
            ResourceLocation texture,
            float opacity,
            Matrix4f projection,
            VertexRecord v0,
            VertexRecord v1,
            VertexRecord v2,
            VertexRecord v3
    ) {}

    private record GroupKey(ResourceLocation texture, Matrix4f projection) {}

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

    public static VertexConsumer createRecordingConsumer(ResourceLocation texture, float opacity) {
        return new RecordingConsumer(texture, opacity, snapshotProjection());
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
     * Renders all collected distortion quads directly via BufferUploader and ModShaders.
     * This bypasses Iris's GBuffer pipeline and draws directly over the composited scene.
     */
    public static void renderAll() {
        if (QUEUED_QUADS.isEmpty()) {
            return;
        }

        ShaderInstance shader = ModShaders.getTrailDistortionShader();
        if (shader == null) {
            QUEUED_QUADS.clear();
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        DistortionFrameBufferHelper.captureScreen(mc.getMainRenderTarget());
        int capturedTexId = DistortionFrameBufferHelper.getCapturedTextureId();
        if (capturedTexId <= 0) {
            QUEUED_QUADS.clear();
            return;
        }

        // Group quads by texture and projection to minimize state switches
        Map<GroupKey, List<QuadRecord>> grouped = new LinkedHashMap<>();
        for (QuadRecord q : QUEUED_QUADS) {
            grouped.computeIfAbsent(new GroupKey(q.texture(), q.projection()), k -> new ArrayList<>()).add(q);
        }

        // Save matrices. At AFTER_LEVEL the ModelView stack has already been popped (identity)
        // and the projection may differ from the one used when recording.
        Matrix4f previousProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting previousSorting = RenderSystem.getVertexSorting();
        Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
        modelViewStack.pushMatrix();
        modelViewStack.identity(); // Vertices are already in view space
        RenderSystem.applyModelViewMatrix();

        // Configure GL states
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        var window = mc.getWindow();
        if (shader.SCREEN_SIZE != null) {
            shader.SCREEN_SIZE.set((float) window.getWidth(), (float) window.getHeight());
        }

        for (Map.Entry<GroupKey, List<QuadRecord>> entry : grouped.entrySet()) {
            ResourceLocation texture = entry.getKey().texture();
            RenderSystem.setProjectionMatrix(entry.getKey().projection(), VertexSorting.DISTANCE_TO_ORIGIN);
            List<QuadRecord> quads = entry.getValue();
            float opacity = quads.get(0).opacity();

            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);

            for (QuadRecord q : quads) {
                addQuadVertex(buffer, q.v0());
                addQuadVertex(buffer, q.v1());
                addQuadVertex(buffer, q.v2());
                addQuadVertex(buffer, q.v3());
            }

            MeshData mesh = buffer.build();
            if (mesh != null) {
                RenderSystem.setShader(() -> shader);
                RenderSystem.setShaderTexture(0, texture);
                RenderSystem.setShaderTexture(1, capturedTexId);
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, opacity);

                BufferUploader.drawWithShader(mesh);
            }
        }

        // Restore matrices
        modelViewStack.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(previousProjection, previousSorting);

        // Restore GL states
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.setShaderTexture(1, 0);

        QUEUED_QUADS.clear();
    }

    private static void addQuadVertex(BufferBuilder buffer, VertexRecord v) {
        buffer.addVertex(v.x(), v.y(), v.z())
                .setColor(v.r(), v.g(), v.b(), v.a())
                .setUv(v.u(), v.v())
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(15728880)
                .setNormal(0.0f, 1.0f, 0.0f);
    }

    private static class RecordingConsumer implements VertexConsumer {
        private final ResourceLocation texture;
        private final float opacity;
        private final Matrix4f projection;
        private final Vector3f scratch = new Vector3f();

        private final VertexRecord[] tempVertices = new VertexRecord[4];
        private int count = 0;
        private boolean vertexPending = false;

        private float curX, curY, curZ;
        private float curR = 1.0f, curG = 1.0f, curB = 1.0f, curA = 1.0f;
        private float curU = 0.0f, curV = 0.0f;

        public RecordingConsumer(ResourceLocation texture, float opacity, Matrix4f projection) {
            this.texture = texture;
            this.opacity = opacity;
            this.projection = projection;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            commitPendingVertex();
            // Bake the camera rotation so the vertex is stored in view space
            FRAME_MODEL_VIEW.transformPosition(x, y, z, scratch);
            this.curX = scratch.x;
            this.curY = scratch.y;
            this.curZ = scratch.z;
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
                        QUEUED_QUADS.add(new QuadRecord(texture, opacity, projection, tempVertices[0], tempVertices[1], tempVertices[2], tempVertices[3]));
                        count = 0;
                    }
                }
                vertexPending = false;
            }
        }
    }
}
