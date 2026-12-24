package net.dndats.hackersandslashers.impl.combat.mechanics.unarmed;

import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class UnarmedCombatManager {

    private static final String PUNCH_ANIMATION = "hackersandslashers:hnsattack_punch";
    private static final String FIRST_PERSON_PUNCH_ANIMATION = "hackersandslashers:hnsattack_punch_fp";
    private static final String PUNCH_TIMELINE_ID = "hnsattack_punch";
    private static final String PUNCH_SWING_SOUND = "hackersandslashers:punch_swing";
    private static final float TICK_SECONDS = 0.05f;
    private static final float TIMELINE_EPSILON = 1.0e-4f;

    private static final Map<UUID, Boolean> NEXT_LEFT_HAND = new ConcurrentHashMap<>();
    private static final Map<UUID, ActivePunchState> ACTIVE_PUNCHES = new ConcurrentHashMap<>();
    private static volatile UUID pendingVanillaSwingSuppressionPlayer = null;

    private UnarmedCombatManager() {
    }

    public record PunchWindowTimings(float windowStartSeconds, float windowEndSeconds, float animationLengthSeconds) {
        public int windupTicks() {
            return computeWindupTicks(this.windowStartSeconds);
        }

        public float fadeOutTriggerSeconds() {
            float clipEnd = Math.min(this.windowEndSeconds, this.animationLengthSeconds);
            return Math.max(this.windowStartSeconds, clipEnd - TICK_SECONDS);
        }
    }

    private static final class ActivePunchState {
        private final float windowStartSeconds;
        private final float windowEndSeconds;
        private final float fadeOutTriggerSeconds;
        private float elapsedSeconds;
        private boolean windowStarted;
        private boolean hitLanded;
        private boolean fadeTriggered;

        private ActivePunchState(float windowStartSeconds, float windowEndSeconds, float animationLengthSeconds) {
            this.windowStartSeconds = windowStartSeconds;
            this.windowEndSeconds = windowEndSeconds;
            float clipEnd = Math.min(windowEndSeconds, animationLengthSeconds);
            this.fadeOutTriggerSeconds = Math.max(windowStartSeconds, clipEnd - TICK_SECONDS);
        }
    }

    public static boolean isEligibleForBareHandPunch(@Nullable Player player, @Nullable HitResult hitResult) {
        if (!hasValidBareHandActorState(player)) {
            return false;
        }
        if (hitResult != null) {
            if (hitResult.getType() == HitResult.Type.BLOCK) {
                return false;
            }
            if (hitResult instanceof EntityHitResult entityHit
                    && EntityHelper.isDecorativeOrNonCombatEntity(entityHit.getEntity())) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasValidBareHandActorState(@Nullable Player player) {
        if (player == null || !player.isAlive() || player.isSpectator() || !player.getMainHandItem().isEmpty()) {
            return false;
        }
        if (ItemHelper.canComboSystemHandleAttack(player)) {
            return false;
        }
        return !player.isUsingItem()
                && !PlayerHelper.isGuarding(player)
                && !PlayerHelper.isParrying(player)
                && !CombatHelper.isPerformingDodge(player)
                && !player.hasEffect(ModMobEffects.STAGGER);
    }

    public static int computeWindupTicks(float windowStartSeconds) {
        if (!Float.isFinite(windowStartSeconds) || windowStartSeconds <= 0.0f) {
            return 0;
        }
        return Math.round(windowStartSeconds * 20.0f);
    }

    public static boolean isHurtTimeClearAtImpact(int hurtTimeTicks, int windupTicks) {
        return hurtTimeTicks <= Math.max(0, windupTicks);
    }

    public static boolean canEntityReceiveDamageAtWindow(
            @Nullable Player player,
            @Nullable Entity target,
            int windupTicks
    ) {
        if (player == null || target == null) {
            return false;
        }
        if (!target.isAlive() || !target.isAttackable() || EntityHelper.isDecorativeOrNonCombatEntity(target)) {
            return false;
        }
        if (target.isInvulnerableTo(player.damageSources().playerAttack(player))) {
            return false;
        }
        if (target instanceof LivingEntity livingTarget) {
            return isHurtTimeClearAtImpact(livingTarget.hurtTime, windupTicks);
        }
        return true;
    }

    public static PunchWindowTimings resolveWindowTimings() {
        Float rawStart = AnimationTimelineCache.getInstructionTime(PUNCH_TIMELINE_ID, "attack_window_start");
        Float rawEnd = AnimationTimelineCache.getInstructionTime(PUNCH_TIMELINE_ID, "attack_window_end");
        float animLength = AnimationTimelineCache.getAnimationLength(PUNCH_TIMELINE_ID);
        float start = rawStart != null && Float.isFinite(rawStart) && rawStart >= 0.0f ? rawStart : 0.0f;
        float fallbackEnd = animLength > 0.0f ? animLength : Math.max(start, TICK_SECONDS);
        float end = rawEnd != null && Float.isFinite(rawEnd) && rawEnd >= start ? rawEnd : Math.max(start, fallbackEnd);
        float safeLength = animLength > 0.0f ? animLength : end;
        return new PunchWindowTimings(start, end, safeLength);
    }

    public static boolean isBareHandPunchActive(@Nullable UUID uuid) {
        return uuid != null && ACTIVE_PUNCHES.containsKey(uuid);
    }

    public static boolean consumeNextPunchIsLeft(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        if (!player.getOffhandItem().isEmpty()) {
            NEXT_LEFT_HAND.put(player.getUUID(), false);
            return false;
        }
        UUID id = player.getUUID();
        boolean useLeft = NEXT_LEFT_HAND.getOrDefault(id, false);
        NEXT_LEFT_HAND.put(id, !useLeft);
        return useLeft;
    }

    public static boolean handleClientStartAttack(@Nullable Player player, @Nullable HitResult hitResult) {
        if (!isEligibleForBareHandPunch(player, hitResult)) {
            return false;
        }

        UUID playerId = player.getUUID();
        if (isBareHandPunchActive(playerId)) {
            return true;
        }

        PunchWindowTimings timings = resolveWindowTimings();
        if (hitResult instanceof EntityHitResult entityHit
                && !canEntityReceiveDamageAtWindow(player, entityHit.getEntity(), timings.windupTicks())) {
            return true;
        }

        boolean useLeft = consumeNextPunchIsLeft(player);
        // Unmirrored hnsattack_punch strikes with left_arm; mirror it for right-hand punches.
        boolean shouldMirror = !useLeft;

        pendingVanillaSwingSuppressionPlayer = playerId;
        ACTIVE_PUNCHES.put(playerId, new ActivePunchState(
                timings.windowStartSeconds(), timings.windowEndSeconds(), timings.animationLengthSeconds()));
        Animator.playAttackAnimation(player, PUNCH_ANIMATION, FIRST_PERSON_PUNCH_ANIMATION, 1.0f, shouldMirror);
        return true;
    }

    static void startPunchWindowTracking(@Nullable UUID playerId, float windowStartSeconds, float windowEndSeconds) {
        if (playerId == null) {
            return;
        }
        float safeStart = Math.max(0.0f, windowStartSeconds);
        float safeEnd = Math.max(safeStart, windowEndSeconds);
        ACTIVE_PUNCHES.put(playerId, new ActivePunchState(safeStart, safeEnd, safeEnd));
    }

    public static void tick(
            @Nullable Player player,
            @Nullable HitResult hitResult,
            boolean isPaused,
            @Nullable Consumer<Entity> attackExecutor
    ) {
        if (player == null) {
            ACTIVE_PUNCHES.clear();
            return;
        }
        UUID playerId = player.getUUID();
        ActivePunchState state = ACTIVE_PUNCHES.get(playerId);
        if (state == null || isPaused) {
            return;
        }

        if (!hasValidBareHandActorState(player)) {
            ACTIVE_PUNCHES.remove(playerId);
            if (player.level().isClientSide()
                    && player.getMainHandItem().isEmpty()
                    && !ItemHelper.canComboSystemHandleAttack(player)) {
                Animator.cancelAnimation(player, PlayerAnimator.ATTACK_LAYER);
            }
            return;
        }

        state.elapsedSeconds += TICK_SECONDS;

        if (!state.windowStarted && state.elapsedSeconds + TIMELINE_EPSILON >= state.windowStartSeconds) {
            state.windowStarted = true;
            if (player.level().isClientSide()) {
                float pitch = 1.0f + (player.getRandom().nextFloat() - 0.5f) * 0.2f;
                PlayerHelper.playSoundById(player, PUNCH_SWING_SOUND, 0.75f, pitch);
            }
        }

        if (state.windowStarted && !state.hitLanded && hitResult instanceof EntityHitResult entityHit) {
            Entity target = entityHit.getEntity();
            if (canEntityReceiveDamageAtWindow(player, target, 0)) {
                if (attackExecutor != null) {
                    attackExecutor.accept(target);
                }
                state.hitLanded = true;
            }
        }

        if (!state.fadeTriggered && state.elapsedSeconds + TIMELINE_EPSILON >= state.fadeOutTriggerSeconds) {
            state.fadeTriggered = true;
            if (player.level().isClientSide()) {
                Animator.cancelAnimation(player, PlayerAnimator.ATTACK_LAYER);
            }
        }

        if (state.elapsedSeconds + TIMELINE_EPSILON >= state.windowEndSeconds) {
            ACTIVE_PUNCHES.remove(playerId);
            if (!state.hitLanded) {
                player.resetAttackStrengthTicker();
            }
        }
    }

    public static boolean consumeVanillaSwingSuppression(@Nullable Player player) {
        if (player == null || pendingVanillaSwingSuppressionPlayer == null) {
            return false;
        }
        if (pendingVanillaSwingSuppressionPlayer.equals(player.getUUID())) {
            pendingVanillaSwingSuppressionPlayer = null;
            return true;
        }
        return false;
    }

    public static void clearPlayer(@Nullable UUID uuid) {
        if (uuid != null) {
            NEXT_LEFT_HAND.remove(uuid);
            ACTIVE_PUNCHES.remove(uuid);
            if (uuid.equals(pendingVanillaSwingSuppressionPlayer)) {
                pendingVanillaSwingSuppressionPlayer = null;
            }
        }
    }
}
