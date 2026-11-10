package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.utils.TrailRenderingHelper;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponTrailOverride;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.WeaponMotionMathHelper;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/**
 * Manager handling dynamic, velocity-driven motion trails and weapon spin VFX.
 *
 * <p>Tracks weapon blade displacement and angular velocity in entity-local model space
 * during non-attack animations (such as weapon twirls, inspections, flourishes, sheathing,
 * and rapid draws). Automatically differentiates between pure rotational spin (SLERP around
 * weapon hilt/base) and linear movement (LERP), modulating ribbon opacity smoothly.</p>
 */
public class DynamicMotionTrailManager {

    /** Default fallback motion/spin trail definition. */
    public static final ResourceLocation DEFAULT_SPIN_TRAIL_ID =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "trail_weapon_movement_base");

    private static final WeaponTrailOverride DEFAULT_SPIN_OVERRIDE = new WeaponTrailOverride();
    static {
        DEFAULT_SPIN_OVERRIDE.base_trail = DEFAULT_SPIN_TRAIL_ID;
    }

    /** Minimum tip speed (m/s) in entity local space to begin fading in the motion trail. */
    public static final float DEFAULT_MIN_SPEED = 2.0f;

    /** Tip speed (m/s) in entity local space at which motion trail opacity reaches 100%. */
    public static final float DEFAULT_MAX_SPEED = 6.5f;

    /** Base lifetime for flourish and spin trails in milliseconds. */
    public static final long MOTION_TRAIL_LIFETIME_MS = 200L;

    /** Maximum allowed distance between blade and entity to filter out camera and GUI passes. */
    public static final float MAX_SANITY_DISTANCE = 4.5f;

    /** Per-entity and per-hand motion tracking state. */
    private static final Map<String, HandMotionState> MOTION_STATES = new ConcurrentHashMap<>();

    private static class HandMotionState {
        Vector3f lastLocalBase = null;
        Vector3f lastLocalTip = null;
        long lastTime = 0L;
        float smoothedAlpha = 0.0f;
        boolean hasActiveMotionTrail = false;
    }

    /**
     * Updates weapon motion analysis and records dynamic motion trails if movement velocity
     * exceeds threshold during non-attack animations.
     *
     * @param entity The living entity holding the weapon.
     * @param stack The held item stack.
     * @param isLeftHand True if held in offhand.
     * @param worldTrailStart Blade base in world coordinates.
     * @param worldTrailEnd Blade tip in world coordinates.
     * @param customTrailOverride Optional explicit trail override from script.
     * @param weaponColor Hexadecimal weapon tint color.
     */
    public static void updateWeaponMotion(
            LivingEntity entity,
            ItemStack stack,
            boolean isLeftHand,
            Vector3f worldTrailStart,
            Vector3f worldTrailEnd,
            WeaponTrailOverride customTrailOverride,
            int weaponColor
    ) {
        if (entity == null || stack.isEmpty() || worldTrailStart == null || worldTrailEnd == null) {
            return;
        }

        Vector3f entityPos = new Vector3f((float) entity.getX(), (float) entity.getY(), (float) entity.getZ());
        if (worldTrailStart.distance(entityPos) > MAX_SANITY_DISTANCE) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        float partialTick = mc.getTimer() != null ? mc.getTimer().getGameTimeDeltaPartialTick(true) : 1.0f;
        Vector3f smoothOrigin = TrailRenderingHelper.getSmoothEntityPosition(entity, partialTick);
        float smoothYaw = TrailRenderingHelper.getSmoothEntityYaw(entity, partialTick);

        Vector3f localBase = WeaponMotionMathHelper.toEntityLocalSpace(worldTrailStart, smoothOrigin, smoothYaw);
        Vector3f localTip = WeaponMotionMathHelper.toEntityLocalSpace(worldTrailEnd, smoothOrigin, smoothYaw);

        String key = entity.getId() + "_" + isLeftHand;
        HandMotionState state = MOTION_STATES.computeIfAbsent(key, k -> new HandMotionState());
        long now = Util.getMillis();

        if (state.lastTime <= 0L || (now - state.lastTime) > 200L || state.lastLocalBase == null || state.lastLocalTip == null) {
            state.lastLocalBase = localBase;
            state.lastLocalTip = localTip;
            state.lastTime = now;
            return;
        }

        float deltaSec = (now - state.lastTime) / 1000.0f;
        WeaponMotionMathHelper.MotionAnalysis analysis = WeaponMotionMathHelper.analyze(
                state.lastLocalBase,
                state.lastLocalTip,
                localBase,
                localTip,
                deltaSec,
                DEFAULT_MIN_SPEED,
                DEFAULT_MAX_SPEED
        );

        state.smoothedAlpha = Mth.lerp(0.35f, state.smoothedAlpha, analysis.opacity());

        if (state.smoothedAlpha > 0.05f) {
            WeaponTrailOverride activeOverride = customTrailOverride;
            if (activeOverride == null) {
                CombatItem scriptItem = ItemHelper.resolveScriptStats(stack);
                if (scriptItem != null) {
                    if (scriptItem.handling != null && scriptItem.handling.trailParticle != null) {
                        activeOverride = scriptItem.handling.trailParticle;
                    } else if (scriptItem.spinTrail != null) {
                        activeOverride = scriptItem.spinTrail;
                    }
                }
            }
            if (activeOverride == null) {
                return;
            }

            Vector3f relPivot = new Vector3f(worldTrailStart).sub(smoothOrigin);
            WeaponAnalyzerCache.WeaponAnalysis weaponAnalysis = WeaponAnalyzerCache.getAnalysis(stack);

            TrailSystem.recordGenericPoint(
                    entity.getId(),
                    worldTrailStart,
                    worldTrailEnd,
                    weaponColor,
                    false,
                    isLeftHand,
                    MOTION_TRAIL_LIFETIME_MS,
                    activeOverride,
                    null,
                    HitType.SLASH,
                    smoothOrigin,
                    smoothYaw,
                    0.0f,
                    relPivot,
                    analysis.spinRatio(),
                    state.smoothedAlpha,
                    true,
                    false,
                    weaponAnalysis.colorProfile
            );

            state.hasActiveMotionTrail = true;
        } else {
            if (state.hasActiveMotionTrail) {
                TrailSystem.sealCurrentTrails(entity.getId(), isLeftHand);
                state.hasActiveMotionTrail = false;
            }
        }

        state.lastLocalBase = localBase;
        state.lastLocalTip = localTip;
        state.lastTime = now;
    }

    /**
     * Resets motion tracking state for a specific entity and hand.
     *
     * @param entityId ID of the entity.
     * @param isLeftHand Whether resetting the offhand.
     */
    public static void reset(int entityId, boolean isLeftHand) {
        String key = entityId + "_" + isLeftHand;
        HandMotionState state = MOTION_STATES.remove(key);
        if (state != null && state.hasActiveMotionTrail) {
            TrailSystem.sealCurrentTrails(entityId, isLeftHand);
        }
    }

    /**
     * Resets motion tracking state for both hands of an entity.
     *
     * @param entityId ID of the entity.
     */
    public static void reset(int entityId) {
        reset(entityId, false);
        reset(entityId, true);
    }
}

