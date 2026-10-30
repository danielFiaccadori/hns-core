package net.dndats.hackersandslashers.client.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;

@OnlyIn(Dist.CLIENT)
public class RollVfxManager {

    private static final long LIFETIME_MS = 300L;
    private static final float BASE_WIDTH = 1.6f;
    private static final float MIN_HEIGHT = 1.5f;
    private static final float MAX_HEIGHT = 2.5f;
    private static final double LATERAL_OFFSET = 0.6;
    private static final double ANGLE_RAD = Math.toRadians(30.0);
    private static final double MIN_INTERVAL = 1.3;
    private static final double MAX_INTERVAL = 1.6;
    private static final double EXPECTED_ROLL_DISTANCE = 3.0;

    private static boolean activeRoll = false;
    private static double accumulatedDistance = 0.0;
    private static double totalDistanceTraveled = 0.0;
    private static double currentInterval = 1.4;
    private static Vec3 lastRollPos = null;
    private static Vec3 rollDirection = null;
    private static final Random RANDOM = new Random();
    private static final List<SpikeInstance> activeSpikes = new CopyOnWriteArrayList<>();

    public static class SpikeInstance {
        public final Vec3 center;
        public final Vec3 tangent;
        public final double groundY;
        public final float width;
        public final float height;
        public final float r;
        public final float g;
        public final float b;
        public final boolean mirrored;
        public final long startTime;
        public final long lifetimeMs;

        public SpikeInstance(Vec3 center, Vec3 tangent, double groundY, float width, float height, float r, float g, float b, boolean mirrored, long startTime, long lifetimeMs) {
            this.center = center;
            this.tangent = tangent;
            this.groundY = groundY;
            this.width = width;
            this.height = height;
            this.r = r;
            this.g = g;
            this.b = b;
            this.mirrored = mirrored;
            this.startTime = startTime;
            this.lifetimeMs = lifetimeMs;
        }
    }

    /**
     * Initializes the roll VFX tracker for the player, resetting distance accumulation
     * and spawning the first pair of spikes immediately at the roll origin.
     *
     * @param player  The player initiating the dodge roll.
     * @param impulse The initial movement impulse vector applied to the player.
     */
    public static void startRoll(Player player, Vec3 impulse) {
        if (player == null ||
            !player.isSprinting() ||
            player.isUnderWater() ||
            !player.onGround()) return;

        activeRoll = true;
        accumulatedDistance = 0.0;
        totalDistanceTraveled = 0.0;
        currentInterval = MIN_INTERVAL + RANDOM.nextDouble() * (MAX_INTERVAL - MIN_INTERVAL);
        lastRollPos = player.position();

        Vec3 dir = new Vec3(impulse.x, 0.0, impulse.z);
        if (dir.lengthSqr() > 0.0001) {
            rollDirection = dir.normalize();
        } else {
            float yawRad = (float) Math.toRadians(player.getYRot());
            rollDirection = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad)).normalize();
        }

        spawnPair(player.level(), player.position(), rollDirection, 0.0f);
    }

    /**
     * Updates the displacement distance for an ongoing roll and spawns new spike pairs
     * whenever the accumulated horizontal movement exceeds the randomized interval.
     *
     * @param player The rolling player.
     */
    public static void tickRoll(Player player) {
        if (!activeRoll || player == null || rollDirection == null) return;

        Vec3 currentPos = player.position();
        if (lastRollPos != null) {
            double dx = currentPos.x - lastRollPos.x;
            double dz = currentPos.z - lastRollPos.z;
            double dist = Math.sqrt(dx * dx + dz * dz);
            accumulatedDistance += dist;
            totalDistanceTraveled += dist;

            while (accumulatedDistance >= currentInterval) {
                accumulatedDistance -= currentInterval;
                currentInterval = MIN_INTERVAL + RANDOM.nextDouble() * (MAX_INTERVAL - MIN_INTERVAL);
                float progress = Math.clamp((float) (totalDistanceTraveled / EXPECTED_ROLL_DISTANCE), 0.0f, 1.0f);
                spawnPair(player.level(), currentPos, rollDirection, progress);
            }

            if (totalDistanceTraveled >= EXPECTED_ROLL_DISTANCE) {
                endRoll();
                return;
            }
        }
        lastRollPos = currentPos;
    }

    /**
     * Checks if a ground spike VFX sequence is actively tracking.
     *
     * @return true if currently active
     */
    public static boolean isActive() {
        return activeRoll;
    }

    /**
     * Concludes the active roll state tracking for the player.
     */
    public static void endRoll() {
        activeRoll = false;
        lastRollPos = null;
        rollDirection = null;
        accumulatedDistance = 0.0;
        totalDistanceTraveled = 0.0;
    }

    /**
     * Spawns a synchronized pair of ground spikes flanking the player's movement line,
     * rotated outward at 45 degrees, sized according to the roll trajectory curve,
     * and tinted by the underlying terrain map color.
     *
     * @param level        The client world level.
     * @param playerPos    The center position of the player on the path.
     * @param moveDir      The horizontal direction of the roll.
     * @param rollProgress Normalized progress of the roll from 0.0 to 1.0.
     */
    public static void spawnPair(Level level, Vec3 playerPos, Vec3 moveDir, float rollProgress) {
        if (level == null || moveDir == null) return;

        Vec3 perp = new Vec3(moveDir.z, 0.0, -moveDir.x).normalize();
        Vec3 leftPos = playerPos.add(perp.scale(LATERAL_OFFSET));
        Vec3 rightPos = playerPos.subtract(perp.scale(LATERAL_OFFSET));

        Vec3 leftTangent = moveDir.scale(Math.cos(ANGLE_RAD)).subtract(perp.scale(Math.sin(ANGLE_RAD))).normalize();
        Vec3 rightTangent = moveDir.scale(Math.cos(ANGLE_RAD)).add(perp.scale(Math.sin(ANGLE_RAD))).normalize();

        double leftGroundY = snapToGround(level, leftPos.x, leftPos.y, leftPos.z);
        double rightGroundY = snapToGround(level, rightPos.x, rightPos.y, rightPos.z);

        float height = MIN_HEIGHT + (MAX_HEIGHT - MIN_HEIGHT) * (float) Math.sin(rollProgress * Math.PI);
        float width = BASE_WIDTH;

        float[] leftColor = sampleTerrainColor(level, leftPos.x, leftPos.y, leftPos.z);
        float[] rightColor = sampleTerrainColor(level, rightPos.x, rightPos.y, rightPos.z);

        long now = Util.getMillis();
        activeSpikes.add(new SpikeInstance(leftPos, leftTangent, leftGroundY, width, height, leftColor[0], leftColor[1], leftColor[2], false, now, LIFETIME_MS));
        activeSpikes.add(new SpikeInstance(rightPos, rightTangent, rightGroundY, width, height, rightColor[0], rightColor[1], rightColor[2], false, now, LIFETIME_MS));
    }

    /**
     * Renders all active ground spike quads with the animated 3-frame flipbook progression,
     * linear opacity fade-out, terrain color tinting, and double-sided translucency.
     *
     * @param poseStack    The current pose stack.
     * @param bufferSource The multi buffer source.
     * @param camera       The main camera.
     * @param partialTick  The frame partial tick.
     */
    public static void render(PoseStack poseStack, MultiBufferSource bufferSource, Camera camera, float partialTick) {
        if (activeSpikes.isEmpty()) return;

        long now = Util.getMillis();
        activeSpikes.removeIf(spike -> (now - spike.startTime) >= spike.lifetimeMs);
        if (activeSpikes.isEmpty()) return;

        Vec3 cameraPos = camera.getPosition();
        RenderType renderType = ModRenderTypes.ROLL_SPIKES;
        VertexConsumer consumer = bufferSource.getBuffer(renderType);

        poseStack.pushPose();
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        Matrix4f matrix = poseStack.last().pose();

        for (SpikeInstance spike : activeSpikes) {
            float progress = Math.clamp((now - spike.startTime) / (float) spike.lifetimeMs, 0.0f, 1.0f);
            float alpha = 1.0f - progress;
            if (alpha <= 0.001f) continue;

            int frame = Math.min(5, (int) (progress * 6.0f));
            int col = frame % 3;
            int row = frame / 3;

            float u0 = col / 3.0f;
            float u1 = (col + 1) / 3.0f;
            float v0 = row / 2.0f;
            float v1 = (row + 1) / 2.0f;

            if (spike.mirrored) {
                float tmp = u0;
                u0 = u1;
                u1 = tmp;
            }

            float halfWidth = spike.width * 0.5f;
            double cx = spike.center.x;
            double cz = spike.center.z;
            double gy = spike.groundY;
            double tx = spike.tangent.x * halfWidth;
            double tz = spike.tangent.z * halfWidth;
            float h = spike.height;

            float nx = (float) spike.tangent.z;
            float nz = (float) -spike.tangent.x;

            float x0 = (float) (cx - tx - cameraPos.x);
            float y0 = (float) (gy - cameraPos.y);
            float z0 = (float) (cz - tz - cameraPos.z);

            float x1 = (float) (cx - tx - cameraPos.x);
            float y1 = (float) (gy + h - cameraPos.y);
            float z1 = (float) (cz - tz - cameraPos.z);

            float x2 = (float) (cx + tx - cameraPos.x);
            float y2 = (float) (gy + h - cameraPos.y);
            float z2 = (float) (cz + tz - cameraPos.z);

            float x3 = (float) (cx + tx - cameraPos.x);
            float y3 = (float) (gy - cameraPos.y);
            float z3 = (float) (cz + tz - cameraPos.z);

            int light = level != null ? LevelRenderer.getLightColor(level, BlockPos.containing(cx, gy + 0.2, cz)) : 15728880;

            consumer.addVertex(matrix, x0, y0, z0)
                    .setColor(spike.r, spike.g, spike.b, alpha)
                    .setUv(u0, v1)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(poseStack.last(), nx, 0.0f, nz);

            consumer.addVertex(matrix, x1, y1, z1)
                    .setColor(spike.r, spike.g, spike.b, alpha)
                    .setUv(u0, v0)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(poseStack.last(), nx, 0.0f, nz);

            consumer.addVertex(matrix, x2, y2, z2)
                    .setColor(spike.r, spike.g, spike.b, alpha)
                    .setUv(u1, v0)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(poseStack.last(), nx, 0.0f, nz);

            consumer.addVertex(matrix, x3, y3, z3)
                    .setColor(spike.r, spike.g, spike.b, alpha)
                    .setUv(u1, v1)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(poseStack.last(), nx, 0.0f, nz);
        }

        if (bufferSource instanceof MultiBufferSource.BufferSource bs) {
            bs.endBatch(renderType);
        }

        poseStack.popPose();
    }

    /**
     * Determines the surface ground height at the specified coordinates by querying block collision shapes.
     *
     * @param level  The world level.
     * @param x      Target X position.
     * @param startY Approximate starting Y level.
     * @param z      Target Z position.
     * @return Snapped Y coordinate on top of the supporting block surface.
     */
    public static double snapToGround(Level level, double x, double startY, double z) {
        if (level == null) return startY + 0.02;

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(startY + 0.5), Mth.floor(z));
        for (int i = 0; i < 4; i++) {
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (!shape.isEmpty()) {
                return pos.getY() + shape.max(Direction.Axis.Y) + 0.02;
            }
            pos.move(Direction.DOWN);
        }
        return startY + 0.02;
    }

    /**
     * Samples the supporting terrain color at the given location and applies desaturation and tone adjustments.
     *
     * @param level  The world level.
     * @param x      X coordinate of the spike.
     * @param startY Starting Y coordinate.
     * @param z      Z coordinate of the spike.
     * @return Normalized RGB array [r, g, b].
     */
    public static float[] sampleTerrainColor(Level level, double x, double startY, double z) {
        if (level == null) return new float[]{1.0F, 1.0F, 1.0F};

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(startY + 0.5), Mth.floor(z));
        BlockState state = level.getBlockState(pos);

        for (int i = 0; i < 3; i++) {
            if (!state.isAir()) break;
            pos.move(Direction.DOWN);
            state = level.getBlockState(pos);
        }

        if (!state.isAir()) {
            int mapColor = state.getMapColor(level, pos).col;
            float r = (float) ((mapColor >> 16) & 255) / 255.0F;
            float g = (float) ((mapColor >> 8) & 255) / 255.0F;
            float b = (float) (mapColor & 255) / 255.0F;

            float luminance = 0.2126F * r + 0.7152F * g + 0.0722F * b;
            float desatAmount = 0.6F;
            r = r + desatAmount * (luminance - r);
            g = g + desatAmount * (luminance - g);
            b = b + desatAmount * (luminance - b);

            float darkenAmount = 0.7F;
            return new float[]{r * darkenAmount, g * darkenAmount, b * darkenAmount};
        }
        return new float[]{1.0F, 1.0F, 1.0F};
    }
}
