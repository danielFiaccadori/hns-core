package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Utility helper class for combat states, attack phase evaluation, and action locks.
 * Centralizes state queries across handlers and managers according to AAA combat principles.
 */
public class CombatHelper {

    /**
     * Number of post-window recovery ticks during which walking/sprinting will not cancel
     * the attack animation, allowing combo chains to blend smoothly while moving.
     */
    public static final int POST_WINDOW_MOVEMENT_CANCEL_GRACE_TICKS = 4;

    /**
     * Checks if the player is currently executing an active combat attack move on the client.
     *
     * @param player The target player.
     * @return True if a combat attack move is currently executing.
     */
    public static boolean isAttacking(Player player) {
        if (player == null || !player.level().isClientSide()) return false;
        ClientCombatState state = ComboManager.getState(player);
        return state != null && state.currentMoveId != null;
    }

    /**
     * Resolves the effective {@link HitType} for an attack, prioritizing an explicit step override
     * over the move definition.
     *
     * @param step The active combo step (may be null).
     * @param move The move definition (may be null).
     * @return The resolved hit type, or null if neither specifies one.
     */
    @Nullable
    public static HitType resolveHitType(@Nullable WeaponComboStep step, @Nullable MoveDefinition move) {
        if (step != null && step.hitType != null) {
            return step.hitType;
        }
        return move != null ? move.hitType : null;
    }

    /**
     * Resolves the effective {@link HitType} of the player's currently executing client-side attack move,
     * prioritizing the active combo step's {@code hitType} over the {@link MoveDefinition} fallback.
     *
     * @param player The target player.
     * @return The active attack's hit type, or null when no attack move is executing.
     */
    @Nullable
    public static HitType resolveActiveAttackHitType(@Nullable Player player) {
        if (player == null) {
            return null;
        }
        ClientCombatState state = ComboManager.getState(player);
        if (state == null || state.currentMoveId == null) {
            return null;
        }
        WeaponComboStep step = PlayerHelper.lastComboStep(player);
        MoveDefinition currentMove = MoveDefinitionLoader.getMove(state.currentMoveId);
        return resolveHitType(step, currentMove);
    }

    /**
     * Evaluates if the player is currently in the startup phase (windup/anticipation) of an attack.
     * During this phase, attacks can be feinted or canceled into defensive maneuvers.
     *
     * @param player The target player.
     * @return True if an attack is active and has not yet triggered its damage window start.
     */
    public static boolean isInAttackStartup(Player player) {
        if (player == null || !player.level().isClientSide()) return false;
        ClientCombatState state = ComboManager.getState(player);
        if (state == null || state.currentMoveId == null) return false;
        return !state.firedInstructions.contains("attack_window_start");
    }

    /**
     * Evaluates if the player is currently in the active hitbox window of an attack.
     * During this phase, all canceling and conflicting actions are locked to ensure deterministic collision calculation.
     *
     * @param player The target player.
     * @return True if the attack window has opened and has not yet closed.
     */
    public static boolean isInActiveHitbox(Player player) {
        if (player == null || !player.level().isClientSide()) return false;
        ClientCombatState state = ComboManager.getState(player);
        if (state == null || state.currentMoveId == null) return false;
        return state.firedInstructions.contains("attack_window_start")
                && !state.firedInstructions.contains("attack_window_end");
    }

    /**
     * Evaluates if the player is currently in the recovery phase (follow-through) of an attack.
     * During this phase, damage has finished and early cancels (such as dodge cancels) are permitted.
     *
     * @param player The target player.
     * @return True if the attack window has closed while the move is still active.
     */
    public static boolean isInAttackRecovery(Player player) {
        if (player == null || !player.level().isClientSide()) return false;
        ClientCombatState state = ComboManager.getState(player);
        if (state == null || state.currentMoveId == null) return false;
        return state.firedInstructions.contains("attack_window_end");
    }

    /**
     * Evaluates if the player is currently charging a heavy or power attack.
     *
     * @param player The target player.
     * @return True if the player is holding down attack or charging a power attack.
     */
    public static boolean isChargingAttack(Player player) {
        if (player == null || !player.level().isClientSide()) return false;
        ClientCombatState state = ComboManager.getState(player);
        if (state == null) return false;
        return state.isPowerAttackCharging || state.pressStartTick != -1;
    }

    /**
     * Evaluates if the player is hard-locked from initiating actions or cancels.
     *
     * @param player The target player.
     * @return True if inside an active attack damage window.
     */
    public static boolean isActionLocked(Player player) {
        return isInActiveHitbox(player);
    }

    /**
     * Checks if the player is actively executing a roll maneuver.
     *
     * @param player The target player.
     * @return True if actively rolling.
     */
    public static boolean isPerformingDodge(Player player) {
        if (player == null) return false;

        if (player.level().isClientSide()) {
            ClientCombatState state = ComboManager.getState(player);
            if (state != null) {
                return state.isRolling;
            }
        }

        return PlayerHelper.isDodging(player);
    }

    /**
     * Checks specifically if the player is actively rolling on the ground or in the air.
     *
     * @param player The target player.
     * @return True if the roll state is active.
     */
    public static boolean isPerformingRoll(Player player) {
        if (player == null) return false;
        if (player.level().isClientSide()) {
            ClientCombatState state = ComboManager.getState(player);
            if (state != null) {
                return state.isRolling;
            }
        }
        return PlayerHelper.isDodging(player);
    }

    /**
     * Evaluates if the player is within the late buffer window of a roll.
     * Prevents button spam during early roll frames from buffering unwanted attacks.
     *
     * @param player The target player.
     * @return True if past the dead zone and eligible to buffer an attack.
     */
    public static boolean canBufferRollAttack(Player player) {
        if (player == null || !player.level().isClientSide()) return false;
        ClientCombatState state = ComboManager.getState(player);
        if (state == null) return false;
        if (state.isRolling) {
            if (state.rollStartTick == -1) return false;
            int elapsed = player.tickCount - state.rollStartTick;
            return elapsed >= 5;
        }
        return true;
    }

    /**
     * Evaluates if the player can buffer the next step of an attack combo during an ongoing move.
     * Enforces late buffering by only permitting inputs once the active attack window has begun.
     *
     * @param player The target player.
     * @return True if eligible to buffer a follow-up combo attack.
     */
    public static boolean canBufferComboAttack(Player player) {
        if (player == null || !player.level().isClientSide()) return false;
        ClientCombatState state = ComboManager.getState(player);
        if (state == null || state.currentMoveId == null) return true;
        return state.firedInstructions.contains("attack_window_start");
    }

    /**
     * Computes scaled effective attack speed using the {@code attackSpeed^0.75 * haste} curve.
     */
    public static float computeScaledAttackSpeed(float rawAttackSpeed, float hasteFactor) {
        float scaledBase = (float) Math.pow(Math.max(0.1, rawAttackSpeed), 0.75);
        return scaledBase * Math.max(0.1f, hasteFactor);
    }

    /**
     * Computes attack slowdown/window duration in ticks from the scaled attack speed.
     */
    public static int computeAttackDurationTicks(float scaledAttackSpeed) {
        return Math.max(2, Math.round(20.0f / Math.max(0.1f, scaledAttackSpeed)));
    }

    /**
     * Determines whether player movement should cancel the remaining follow-through of an attack.
     * Always waits until {@code attack_window_end} has fired, slowdown has finished, no queued
     * follow-up attack is pending, and the post-window grace period has elapsed.
     */
    public static boolean canCancelAttackByMovement(
            boolean hasRootMotion,
            boolean isMovingOrSprinting,
            int attackSlowdownTicks,
            boolean hasAttackWindowEnded,
            int attackWindowEndTick,
            int currentTickCount,
            boolean hasPendingFollowUp
    ) {
        if (hasRootMotion || !isMovingOrSprinting || attackSlowdownTicks > 0 || !hasAttackWindowEnded || hasPendingFollowUp) {
            return false;
        }
        return attackWindowEndTick != -1
                && (currentTickCount - attackWindowEndTick) >= POST_WINDOW_MOVEMENT_CANCEL_GRACE_TICKS;
    }

    /**
     * Determines whether an attack animation has reached its end safely without truncating an
     * attack window before {@code attack_window_end} has fired.
     */
    public static boolean canFinishAttackByLength(
            boolean hasAttackWindowEnded,
            float currentAnimTimeSec,
            float animLengthSec
    ) {
        if (hasAttackWindowEnded && currentAnimTimeSec >= animLengthSec) {
            return true;
        }
        return currentAnimTimeSec >= (animLengthSec + 0.5f);
    }

    /**
     * Computes attack fade-in duration in ticks inversely scaled by playback speed so fast
     * strikes reach their active swing pose promptly without hiding trail motion behind slow blends.
     */
    public static int resolveAttackFadeInTicks(float animSpeed) {
        if (animSpeed >= 2.5f) {
            return 1;
        }
        if (animSpeed >= 1.5f) {
            return 2;
        }
        return 3;
    }

    /**
     * Calculates the vertical distance from the player's position to the nearest ground block directly underneath.
     *
     * @param player The target player.
     * @param maxDistance The maximum downward distance to search.
     * @return The distance in blocks to the ground, or maxDistance if no solid block was detected.
     */
    public static double getDistanceToGround(Player player, double maxDistance) {
        if (player == null || player.level() == null) return 0.0;
        Vec3 start = player.position();
        Vec3 end = new Vec3(start.x, start.y - maxDistance, start.z);
        ClipContext context = new ClipContext(
            start,
            end,
            ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,
            player
        );
        BlockHitResult hit = player.level().clip(context);
        if (hit.getType() == HitResult.Type.BLOCK) {
            return Math.max(0.0, start.y - hit.getLocation().y);
        }
        return maxDistance;
    }

    /**
     * Computes the playback speed multiplier for the jump takeoff animation phase so it stretches
     * proportionally when Jump Boost or elevated {@code JUMP_STRENGTH} attributes increase ascent time.
     *
     * @param jumpStrength   Base jump strength attribute value (vanilla default is {@code 0.42}).
     * @param jumpBoostLevel 1-based Jump Boost level ({@code amplifier + 1}), or {@code 0} when inactive.
     * @return Clamped playback speed factor in {@code [0.25, 1.0]}.
     */
    public static float computeJumpTakeoffSpeed(float jumpStrength, int jumpBoostLevel) {
        final float vanillaBaseJump = 0.42f;
        float clampedBase = Math.max(vanillaBaseJump, jumpStrength);
        float boostBonus = Math.max(0, jumpBoostLevel) * 0.1f;
        float effectiveJumpPower = clampedBase + boostBonus;
        return Mth.clamp(vanillaBaseJump / effectiveJumpPower, 0.25f, 1.0f);
    }

    /**
     * Resets accumulated fall distance on {@code entity} so fall-based combat impacts do not trigger
     * vanilla fall damage on landing.
     *
     * @param entity Entity whose fall distance should be cleared.
     */
    public static void resetFallDistance(@Nullable Entity entity) {
        if (entity != null) {
            entity.resetFallDistance();
        }
    }

    /**
     * Executes a Wind Burst impulse: launches {@code attacker} upward, repels nearby living entities
     * within {@code radius}, and plays wind burst sound and particles on the server.
     *
     * @param attacker       Entity triggering the burst.
     * @param radius         Horizontal/3D AoE knockback radius in blocks.
     * @param launchStrength Base upward launch velocity applied to {@code attacker}.
     * @param level          Wind Burst level scaling upward launch and knockback strength.
     */
    public static void triggerWindBurst(
            @Nullable LivingEntity attacker,
            double radius,
            double launchStrength,
            int level
    ) {
        if (attacker == null || !(attacker.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        int safeLevel = Math.max(1, level);
        double upward = Math.max(0.2, launchStrength + (safeLevel - 1) * 0.25);

        Vec3 currentVel = attacker.getDeltaMovement();
        attacker.setDeltaMovement(currentVel.x, Math.max(currentVel.y, upward), currentVel.z);
        attacker.hasImpulse = true;
        attacker.hurtMarked = true;
        if (attacker instanceof ServerPlayer sp) {
            sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
        }

        if (radius > 0.0) {
            double maxDistSq = radius * radius;
            AABB bounds = attacker.getBoundingBox().inflate(radius);
            List<LivingEntity> nearby = serverLevel.getEntitiesOfClass(
                    LivingEntity.class,
                    bounds,
                    candidate -> candidate != attacker
                            && candidate.isAlive()
                            && !candidate.isSpectator()
                            && !attacker.isAlliedTo(candidate)
                            && candidate.distanceToSqr(attacker) <= maxDistSq
            );

            double pushStrength = 0.55 + (safeLevel - 1) * 0.2;
            double pushLift = 0.35 + (safeLevel - 1) * 0.1;
            for (LivingEntity target : nearby) {
                double dx = target.getX() - attacker.getX();
                double dz = target.getZ() - attacker.getZ();
                double horizSq = dx * dx + dz * dz;
                double invLen = horizSq > 1.0E-5 ? (1.0 / Math.sqrt(horizSq)) : 0.0;
                Vec3 impulse = new Vec3(dx * invLen * pushStrength, pushLift, dz * invLen * pushStrength);
                target.setDeltaMovement(target.getDeltaMovement().add(impulse));
                target.hasImpulse = true;
                target.hurtMarked = true;
                if (target instanceof ServerPlayer spTarget) {
                    spTarget.connection.send(new ClientboundSetEntityMotionPacket(spTarget));
                }
            }
        }

        serverLevel.playSound(
                null,
                attacker.getX(), attacker.getY(), attacker.getZ(),
                SoundEvents.WIND_CHARGE_BURST,
                SoundSource.PLAYERS,
                1.0F,
                1.0F
        );
        serverLevel.sendParticles(
                ParticleTypes.GUST_EMITTER_SMALL,
                attacker.getX(), attacker.getY() + 0.5, attacker.getZ(),
                1, 0.0, 0.0, 0.0, 0.0
        );
    }
}
