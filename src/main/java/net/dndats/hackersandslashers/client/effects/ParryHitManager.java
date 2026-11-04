package net.dndats.hackersandslashers.client.effects;

import net.dndats.api.animations.PlayerAnimator;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.scripting.script_classes.StancesData;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.TreeMap;

/**
 * Client-side manager for parry hit reaction animations and timeline hitstop synchronization.
 */
@OnlyIn(Dist.CLIENT)
public class ParryHitManager {

    private static class ParryHitState {
        final String animationId;
        final int attackerId;
        final float totalDurationSeconds;
        float currentTimeSeconds = 0.0f;
        boolean hitStopTriggered = false;

        ParryHitState(String animationId, int attackerId, float totalDurationSeconds) {
            this.animationId = animationId;
            this.attackerId = attackerId;
            this.totalDurationSeconds = totalDurationSeconds;
        }
    }

    @Nullable
    private static ParryHitState activeParryHit = null;

    /**
     * Triggers the onParryHit reaction on a player.
     *
     * @param defender The player that performed the parry.
     * @param attackerId The entity ID of the attacker, or -1 if none.
     */
    public static void onParrySuccess(Player defender, int attackerId) {
        // Cancel active defensive stance
        Animator.cancelAnimation(defender, PlayerAnimator.DEFENSE_LAYER);
        defender.getData(ModDataAttachments.IS_PARRYING).setIsParrying(false);
        PlayerHelper.removeSpeedModifier(defender);

        StancesData stances = ItemHelper.getStances(defender.getMainHandItem());
        if (stances == null) return;

        String onParryHitAnim = stances.getOnParryHit(defender);
        if (onParryHitAnim == null || onParryHitAnim.isEmpty()) return;

        // Play the clash animation on the attack layer so first person mode renders weapon and arms
        Animator.playAttackAnimation(defender, onParryHitAnim, 1.0f, false);

        // Only track timeline hitstop if this is the local client player
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getId() == defender.getId()) {
            float duration = AnimationTimelineCache.getAnimationLength(onParryHitAnim);
            activeParryHit = new ParryHitState(onParryHitAnim, attackerId, duration);
        }
    }

    /**
     * Ticks active parry hit timeline. Called by ClientHandler on client tick.
     */
    public static void tick() {
        if (activeParryHit == null) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer localPlayer = mc.player;
        if (localPlayer == null) {
            activeParryHit = null;
            return;
        }

        // Do not advance timeline time while hitstop frame freeze is active
        if (HitStopManager.isActive()) {
            return;
        }

        activeParryHit.currentTimeSeconds += 0.05f;

        if (!activeParryHit.hitStopTriggered) {
            TreeMap<Float, String> timeline = AnimationTimelineCache.getTimeline(activeParryHit.animationId);
            boolean hasMomentTag = timeline != null && timeline.values().stream().anyMatch(s -> s.contains("parry_hit_moment"));

            boolean shouldTriggerHitStop = false;
            if (hasMomentTag) {
                for (var entry : timeline.entrySet()) {
                    if (activeParryHit.currentTimeSeconds >= entry.getKey() && entry.getValue().contains("parry_hit_moment")) {
                        shouldTriggerHitStop = true;
                        break;
                    }
                }
            } else if (activeParryHit.currentTimeSeconds >= 0.1f) {
                // Graceful fallback if animation json does not define parry_hit_moment
                shouldTriggerHitStop = true;
            }

            if (shouldTriggerHitStop) {
                activeParryHit.hitStopTriggered = true;
                Entity attacker = null;
                if (activeParryHit.attackerId != -1 && mc.level != null) {
                    attacker = mc.level.getEntity(activeParryHit.attackerId);
                }
                HitStopManager.trigger(attacker, 6);
                CameraEffects.triggerCameraShake(5, 1.2f);
            }
        }

        if (activeParryHit.currentTimeSeconds >= activeParryHit.totalDurationSeconds + 0.1f) {
            activeParryHit = null;
        }
    }

    /**
     * Resets the active parry hit state.
     */
    public static void reset() {
        activeParryHit = null;
    }
}
