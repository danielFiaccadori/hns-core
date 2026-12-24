package net.dndats.hackersandslashers.impl.extras.rework.groundslam;

import com.mojang.math.Transformation;
import net.dndats.hackersandslashers.mixin.accessor.BlockDisplayAccessor;
import net.dndats.hackersandslashers.mixin.accessor.DisplayAccessor;
import net.dndats.hnscript.utils.TickScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Brightness;
import net.minecraft.world.level.LightLayer;

public class GroundSlamManager {

    private static final int RADIUS = 2; // 5x5 = radius 2 from center
    private static final int DISTORTION_INTERPOLATION_TICKS = 5;
    private static final int HOLD_TICKS = 15;
    private static final int RESTORE_INTERPOLATION_TICKS = 8;

    // Center block sinks down
    private static final float CENTER_Y_OFFSET = -0.35f;
    // Adjacent blocks (distance 1) rise slightly
    private static final float ADJACENT_Y_OFFSET = 0.15f;
    private static final float ADJACENT_ROTATION_DEG = 6.0f;
    // Diagonal/edge blocks (distance > 1) rise more and tilt more
    private static final float EDGE_Y_OFFSET = 0.25f;
    private static final float EDGE_ROTATION_DEG = 10.0f;

    public static void triggerSlamEffect(ServerLevel level, BlockPos center) {
        if (true) return; // TODO: Re-enable ground slam terrain distortion later

        List<SlamEntry> entries = new ArrayList<>();

        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                BlockPos pos = center.offset(dx, 0, dz);
                BlockState state = level.getBlockState(pos);

                // Skip air
                if (state.isAir()) continue;

                // Skip indestructible blocks
                if (state.getDestroySpeed(level, pos) < 0) continue;

                // Skip obsidian
                if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN)) continue;

                // Skip portal blocks
                if (state.is(Blocks.NETHER_PORTAL) || state.is(Blocks.END_PORTAL) || state.is(Blocks.END_GATEWAY)) continue;

                // Skip BlockEntities (chests, furnaces, etc.)
                BlockEntity blockEntity = level.getBlockEntity(pos);
                if (blockEntity != null) continue;

                // Spawn a BlockDisplay with the saved state
                Display.BlockDisplay display = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
                display.setPos(pos.getX(), pos.getY(), pos.getZ());
                ((BlockDisplayAccessor) display).HnS$setBlockState(state);

                // Set identity transformation initially
                ((DisplayAccessor) display).HnS$setTransformation(new Transformation(
                        new Vector3f(0, 0, 0),
                        new Quaternionf(),
                        new Vector3f(1, 1, 1),
                        new Quaternionf()
                ));

                // Sample light from the block above to get the actual surface lighting
                int blockLight = level.getBrightness(LightLayer.BLOCK, pos.above());
                int skyLight = level.getBrightness(LightLayer.SKY, pos.above());
                ((DisplayAccessor) display).HnS$setBrightnessOverride(new Brightness(blockLight, skyLight));

                level.addFreshEntity(display);

                // Replace block with Barrier (invisible collision)
                level.setBlock(pos, Blocks.BARRIER.defaultBlockState(),
                        3 | 64); // UPDATE_ALL | UPDATE_SUPPRESS_DROPS

                entries.add(new SlamEntry(pos, state, display, dx, dz));
            }
        }

        if (entries.isEmpty()) return;

        // Wait 1 tick so display entities sync to clients before animating distortion
        TickScheduler.schedule(() -> {
            for (SlamEntry entry : entries) {
                if (entry.display.isRemoved()) continue;

                Transformation distortion = calculateDistortion(entry.dx, entry.dz);
                entry.display.getEntityData().set(DisplayAccessor.HnS$getInterpolationDurationAccessor(), DISTORTION_INTERPOLATION_TICKS);
                entry.display.getEntityData().set(DisplayAccessor.HnS$getInterpolationDelayAccessor(), 0);
                ((DisplayAccessor) entry.display).HnS$setTransformation(distortion);
            }
        }, 1);

        // Reverse back to identity
        int reverseDelay = 1 + DISTORTION_INTERPOLATION_TICKS + HOLD_TICKS;
        TickScheduler.schedule(() -> {
            Transformation identity = new Transformation(
                    new Vector3f(0, 0, 0),
                    new Quaternionf(),
                    new Vector3f(1, 1, 1),
                    new Quaternionf()
            );
            for (SlamEntry entry : entries) {
                if (entry.display.isRemoved()) continue;

                entry.display.getEntityData().set(DisplayAccessor.HnS$getInterpolationDurationAccessor(), RESTORE_INTERPOLATION_TICKS);
                entry.display.getEntityData().set(DisplayAccessor.HnS$getInterpolationDelayAccessor(), 0);
                ((DisplayAccessor) entry.display).HnS$setTransformation(identity);
            }
        }, reverseDelay);

        // Restore original blocks while displays are still visible
        int restoreDelay = reverseDelay + RESTORE_INTERPOLATION_TICKS;
        TickScheduler.schedule(() -> {
            for (SlamEntry entry : entries) {
                BlockState currentState = level.getBlockState(entry.pos);
                if (currentState.is(Blocks.BARRIER)) {
                    level.setBlock(entry.pos, entry.originalState, 3);
                }
            }
        }, restoreDelay);

        // Flatten displays into the ground surface to fade out
        int fadeOutDelay = restoreDelay + 3; // 3 ticks after blocks are restored
        int fadeOutDuration = 12; // longer fade-out
        TickScheduler.schedule(() -> {
            // Shrink to Y=0 (flat), and translate slightly up (Y=1.01) so it sits on top of the solid block
            // X and Z are 1.02 to avoid Z-fighting on the edges
            Transformation fadeOut = new Transformation(
                    new Vector3f(-0.01f, 1.01f, -0.01f),
                    new Quaternionf(),
                    new Vector3f(1.02f, 0.001f, 1.02f),
                    new Quaternionf()
            );
            for (SlamEntry entry : entries) {
                if (entry.display.isRemoved()) continue;
                
                entry.display.getEntityData().set(DisplayAccessor.HnS$getInterpolationDurationAccessor(), fadeOutDuration);
                entry.display.getEntityData().set(DisplayAccessor.HnS$getInterpolationDelayAccessor(), 0);
                ((DisplayAccessor) entry.display).HnS$setTransformation(fadeOut);
            }
        }, fadeOutDelay);

        int discardDelay = fadeOutDelay + fadeOutDuration + 1;
        TickScheduler.schedule(() -> {
            for (SlamEntry entry : entries) {
                if (!entry.display.isRemoved()) {
                    entry.display.discard();
                }
            }
        }, discardDelay);
    }

    private static Transformation calculateDistortion(int dx, int dz) {
        float distance = (float) Math.sqrt(dx * dx + dz * dz);

        if (distance < 0.5f) {
            // Center block: sink down
            return new Transformation(
                    new Vector3f(0, CENTER_Y_OFFSET, 0),
                    new Quaternionf(),
                    new Vector3f(1, 1, 1),
                    new Quaternionf()
            );
        }

        // Determine Y offset and rotation intensity based on distance
        float yOffset;
        float rotationDeg;

        if (distance <= 1.5f) {
            // Adjacent (cardinal neighbors)
            yOffset = ADJACENT_Y_OFFSET;
            rotationDeg = ADJACENT_ROTATION_DEG;
        } else {
            // Edge/diagonal blocks
            yOffset = EDGE_Y_OFFSET;
            rotationDeg = EDGE_ROTATION_DEG;
        }

        // Calculate rotation axes: tilt outward from center
        float rotRadians = (float) Math.toRadians(rotationDeg);

        // For a block at (dx, dz), it should rotate around the Z axis proportionally to dx,
        // and around the X axis proportionally to dz (cross product logic).
        float normFactor = 1.0f / Math.max(1.0f, distance);
        float rotX = dz * normFactor * rotRadians; // Tilt around X based on Z offset
        float rotZ = -dx * normFactor * rotRadians; // Tilt around Z based on X offset (inverted)

        Quaternionf rotation = new Quaternionf().rotateXYZ(rotX, 0, rotZ);

        return new Transformation(
                new Vector3f(0, yOffset, 0),
                rotation,
                new Vector3f(1, 1, 1),
                new Quaternionf()
        );
    }

    private record SlamEntry(BlockPos pos, BlockState originalState, Display.BlockDisplay display, int dx, int dz) {}
}
