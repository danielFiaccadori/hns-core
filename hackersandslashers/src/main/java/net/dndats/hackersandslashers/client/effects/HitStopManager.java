package net.dndats.hackersandslashers.client.effects;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import net.dndats.hackersandslashers.animations.HnSPlayerActionController;
import net.dndats.hackersandslashers.animations.HnSPlayerAttackController;
import net.dndats.hackersandslashers.animations.HnSPlayerDefenseController;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.client.effects.vfx.VisualEffectsManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

@OnlyIn(Dist.CLIENT)
public class HitStopManager {

    @Nullable
    private static Entity frozenTarget = null;

    private static int freezeTicks = 0;

    private static float savedAttackSpeed = 1.0f;
    private static float savedActionSpeed = 1.0f;
    private static float savedDefenseSpeed = 1.0f;

    private static float savedTargetWalkPos = 0.0f;
    private static float savedTargetWalkSpeed = 0.0f;

    public static void trigger(@Nullable Entity target, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        boolean wasAlreadyActive = freezeTicks > 0;

        frozenTarget = target;
        freezeTicks = Math.max(1, ticks);

        // Snapshot target walk animation state to lock pose
        if (target instanceof LivingEntity living) {
            savedTargetWalkPos = living.walkAnimation.position();
            savedTargetWalkSpeed = living.walkAnimation.speed();
        }

        // Freeze player animation layers
        freezePlayerAnimation(mc.player, wasAlreadyActive);

        // Trigger directional motion blur if player was moving
        VisualEffectsManager.triggerHitStopBlur(mc.player, target, freezeTicks);
    }

    public static boolean isActive() {
        return freezeTicks > 0;
    }

    @Nullable
    public static Entity getFrozenTarget() {
        return frozenTarget;
    }

    public static int getRemainingTicks() {
        return freezeTicks;
    }

    public static float getSavedTargetWalkPos() {
        return savedTargetWalkPos;
    }

    public static float getSavedTargetWalkSpeed() {
        return savedTargetWalkSpeed;
    }

    public static void tick() {
        if (freezeTicks <= 0) return;

        freezeTicks--;

        if (freezeTicks <= 0) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                unfreezePlayerAnimation(mc.player);
            }
            frozenTarget = null;
        }
    }

    public static void forceCancel() {
        VisualEffectsManager.clearById("motion_blur");

        if (freezeTicks > 0) {
            freezeTicks = 0;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                unfreezePlayerAnimation(mc.player);
            }
            frozenTarget = null;
        }
    }

    private static void freezePlayerAnimation(AbstractClientPlayer player, boolean wasAlreadyActive) {
        var attackLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);
        if (attackLayer instanceof HnSPlayerAttackController attackCtrl) {
            if (!wasAlreadyActive) savedAttackSpeed = attackCtrl.speedModifier.speed;
            attackCtrl.speedModifier.setDynamicSpeed(0.0f);
        }

        var actionLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ACTION_LAYER);
        if (actionLayer instanceof HnSPlayerActionController actionCtrl) {
            if (!wasAlreadyActive) savedActionSpeed = actionCtrl.speedModifier.speed;
            actionCtrl.speedModifier.setDynamicSpeed(0.0f);
        }

        var defenseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.DEFENSE_LAYER);
        if (defenseLayer instanceof HnSPlayerDefenseController defenseCtrl) {
            if (!wasAlreadyActive) savedDefenseSpeed = defenseCtrl.speedModifier.speed;
            defenseCtrl.speedModifier.setDynamicSpeed(0.0f);
        }
    }

    private static void unfreezePlayerAnimation(AbstractClientPlayer player) {
        var attackLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);
        if (attackLayer instanceof HnSPlayerAttackController attackCtrl) {
            attackCtrl.speedModifier.setDynamicSpeed(savedAttackSpeed);
        }

        var actionLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ACTION_LAYER);
        if (actionLayer instanceof HnSPlayerActionController actionCtrl) {
            actionCtrl.speedModifier.setDynamicSpeed(savedActionSpeed);
        }

        var defenseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.DEFENSE_LAYER);
        if (defenseLayer instanceof HnSPlayerDefenseController defenseCtrl) {
            defenseCtrl.speedModifier.setDynamicSpeed(savedDefenseSpeed);
        }
    }
}
