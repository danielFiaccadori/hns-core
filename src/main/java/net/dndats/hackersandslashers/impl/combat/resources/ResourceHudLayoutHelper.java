package net.dndats.hackersandslashers.impl.combat.resources;

import net.dndats.hackersandslashers.scripting.enums.ResourceHudType;

/**
 * Pure stateless layout calculator for Phase 5 polymorphic resource HUD elements ({@code BAR} and {@code PILLS}).
 * Computes exact pixel positions, 3-slice widths, segment overlaps, inter-pill spacing, and fill ratios.
 */
public final class ResourceHudLayoutHelper {

    public static final int FIXED_BAR_WIDTH = 81;
    public static final int BAR_HEIGHT = 5;
    public static final int BAR_TEX_WIDTH = 7;
    public static final int BAR_LEFT_CAP = 3;
    public static final int BAR_RIGHT_CAP = 3;
    /** Interlocking chevron overlap on 7x5 bar segments (leaves a single 1px divider line). */
    public static final int BAR_OVERLAP = 2;
    public static final int BAR_MAX_DIRECT_SEGMENTS = 10;

    public static final int PILL_HEIGHT = 7;
    public static final int PILL_TEX_WIDTH = 10;
    /** Step between consecutive segments inside the same pill (3px chevron interlock -> 1px divider). */
    public static final int PILL_SEGMENT_STEP = 7;
    /** Horizontal step offset between separate pills so adjacent diagonal outlines preserve a 1px gap. */
    public static final int PILL_GAP_OFFSET = -1;
    public static final int HUD_ROW_GAP = 2;

    /**
     * Precomputed pixel layout for a {@link ResourceHudType#BAR} element.
     */
    public record BarLayout(
            int totalWidth,
            int segmentCount,
            int[] segmentX,
            int[] segmentWidths,
            int filledPixels
    ) {
    }

    /**
     * Precomputed pixel layout for a {@link ResourceHudType#PILLS} element.
     */
    public record PillsLayout(
            int pillCount,
            int segmentsPerPill,
            int pillWidth,
            int totalWidth,
            int[] segmentX,
            double[] segmentFills
    ) {
    }

    private ResourceHudLayoutHelper() {
    }

    /**
     * Computes exact segment geometry and fill width for a fixed-width horizontal {@code BAR}.
     * For {@code max <= 10}, renders {@code ceil(max)} stretched segments spanning {@link #FIXED_BAR_WIDTH};
     * for {@code max > 10}, locks to 10 fixed segments with proportional continuous fill.
     */
    public static BarLayout computeBarLayout(double current, double max) {
        int segments = (max > 0.0 && max <= BAR_MAX_DIRECT_SEGMENTS)
                ? Math.clamp((int) Math.ceil(max), 1, BAR_MAX_DIRECT_SEGMENTS)
                : BAR_MAX_DIRECT_SEGMENTS;

        int rawWidthSum = FIXED_BAR_WIDTH + BAR_OVERLAP * (segments - 1);
        int baseWidth = rawWidthSum / segments;
        int remainder = rawWidthSum % segments;

        int[] segX = new int[segments];
        int[] segW = new int[segments];
        int cursor = 0;
        for (int i = 0; i < segments; i++) {
            int w = baseWidth + (i < remainder ? 1 : 0);
            segX[i] = cursor;
            segW[i] = w;
            cursor += (w - BAR_OVERLAP);
        }

        double clampedRatio = (max > 0.0) ? Math.clamp(current / max, 0.0, 1.0) : 0.0;
        int filledPixels = (int) Math.round(clampedRatio * FIXED_BAR_WIDTH);

        return new BarLayout(FIXED_BAR_WIDTH, segments, segX, segW, filledPixels);
    }

    /**
     * Computes exact segment positions and right-to-left fill ratios for a modular {@code PILLS} bar.
     */
    public static PillsLayout computePillsLayout(double current, double max, int pills, int segmentsPerPill) {
        int safePills = Math.clamp(pills, 1, 20);
        int safeSegs = Math.clamp(segmentsPerPill, 1, 10);

        int pillWidth = PILL_TEX_WIDTH + (safeSegs - 1) * PILL_SEGMENT_STEP;
        int pillStep = pillWidth + PILL_GAP_OFFSET;
        int totalWidth = (safePills - 1) * pillStep + pillWidth;

        int totalSegs = safePills * safeSegs;
        int[] segX = new int[totalSegs];
        double[] segFills = new double[totalSegs];

        double clampedCurrent = Math.max(0.0, max > 0.0 ? Math.min(max, current) : 0.0);
        double unitsPerSegment = max > 0.0 ? (max / totalSegs) : 1.0;

        for (int p = 0; p < safePills; p++) {
            int pillOriginX = p * pillStep;
            for (int s = 0; s < safeSegs; s++) {
                int linearIdx = p * safeSegs + s;
                segX[linearIdx] = pillOriginX + s * PILL_SEGMENT_STEP;

                // Deplete left-to-right (preserve existing HnS Energy right-anchored visual order)
                int reverseIdx = totalSegs - 1 - linearIdx;
                double threshold = reverseIdx * unitsPerSegment;
                double ratio = unitsPerSegment > 0.0
                        ? (clampedCurrent - threshold) / unitsPerSegment
                        : 0.0;
                segFills[linearIdx] = Math.clamp(ratio, 0.0, 1.0);
            }
        }

        return new PillsLayout(safePills, safeSegs, pillWidth, totalWidth, segX, segFills);
    }

    /**
     * Returns the base pixel height for a HUD archetype.
     */
    public static int getHeightForType(ResourceHudType type) {
        if (type == null) {
            return 0;
        }
        return switch (type) {
            case BAR -> BAR_HEIGHT;
            case PILLS -> PILL_HEIGHT;
            case NONE -> 0;
        };
    }

    /**
     * Returns the vertical advance (element height + inter-row spacing) when stacking bars upward.
     */
    public static int getStackStepForType(ResourceHudType type) {
        int h = getHeightForType(type);
        return h > 0 ? h + HUD_ROW_GAP : 0;
    }
}
