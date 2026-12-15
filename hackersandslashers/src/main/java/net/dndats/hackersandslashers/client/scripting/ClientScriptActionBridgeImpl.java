package net.dndats.hackersandslashers.client.scripting;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.client.effects.HitStopManager;
import net.dndats.hackersandslashers.client.effects.afterimage.AfterimageManager;
import net.dndats.hackersandslashers.client.effects.vfx.PlayerVfxManager;
import net.dndats.hackersandslashers.client.effects.vfx.TerrainDistortionManager;
import net.dndats.hackersandslashers.client.utils.ClientMovementHelper;
import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.client.viewport.CrosshairClientManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientScriptActionBridge;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.EnvelopmentManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.vfx.DummyVfxEntity;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hackersandslashers.utils.helper.AnimationHelper;
import net.dndats.hackersandslashers.utils.helper.ClientTickScheduler;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Client-only implementation of {@link ClientScriptActionBridge} safely encapsulating all
 * {@code @OnlyIn(Dist.CLIENT)} combat state, movement VFX, envelopment, and HUD calls.
 */
@OnlyIn(Dist.CLIENT)
public class ClientScriptActionBridgeImpl implements ClientScriptActionBridge {

    private static final AtomicInteger NEXT_CLIENT_VFX_ID = new AtomicInteger(-100_000);

    @Override
    public void spawnClientVfxEntity(Entity anchor, JsonObject params) {
        ClientLevel clientLevel = Minecraft.getInstance().level;
        if (clientLevel == null || anchor == null) {
            return;
        }
        DummyVfxEntity vfx = ActionExecutor.createVfxEntity(anchor, params);
        if (vfx != null) {
            vfx.setClientLocal(true);
            vfx.setId(NEXT_CLIENT_VFX_ID.decrementAndGet());
            clientLevel.addEntity(vfx);
        }
    }

    @Override
    public boolean shouldCancelMovementImpulse(Player player) {
        if (player == ClientUtils.getClientPlayer()) {
            return ClientUtils.getForwardImpulse() == 0 && ClientUtils.getLeftImpulse() == 0;
        }
        return player.getDeltaMovement().horizontalDistanceSqr() < 0.0001;
    }

    @Override
    public void applyClientImpulseEffects(Player player, Vec3 targetVelocity, boolean canPassThroughTargets) {
        ClientMovementHelper.applyDashEffects(player, targetVelocity, false, 0, true);
        ClientCombatState state = ComboManager.getState(player);
        if (state != null) {
            state.canPassThroughTargets = canPassThroughTargets;
            state.activeImpulseBrakeOnHit = !canPassThroughTargets;
            state.impulseBrakingTicks = 0;
        }
    }

    @Override
    public void triggerDashVisuals(Player player, Vec3 impulseVector, boolean canPassThroughTargets) {
        ClientMovementHelper.triggerDashVisuals(player, impulseVector, false, 0, true);
        ClientCombatState state = ComboManager.getState(player);
        if (state != null) {
            state.canPassThroughTargets = canPassThroughTargets;
            state.activeImpulseBrakeOnHit = !canPassThroughTargets;
            state.impulseBrakingTicks = 0;
        }
    }

    @Override
    public float[] getClientMovementInput() {
        if (Minecraft.getInstance().player == null) {
            return new float[]{0.0f, 0.0f};
        }
        return new float[]{ClientUtils.getForwardImpulse(), ClientUtils.getLeftImpulse()};
    }

    @Override
    public void triggerEnvelopment(Player player, JsonObject params) {
        EnvelopmentManager.triggerEnvelopment(player, params);
    }

    @Override
    public void replaceCrosshair(String texture, @Nullable String track) {
        CrosshairClientManager.setActiveProfile(texture, track);
    }

    @Override
    public boolean triggerCustomAttackStep(Player player, JsonObject stepObj) {
        try {
            WeaponComboStep step = HnsComponentSchema.of(WeaponComboStep.class).instantiateAndPopulate(stepObj, null);
            return ComboManager.executeCustomAttackStep(player, step);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Failed to parse custom attack step in triggerAutoAttack: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public void triggerComboAutoAttack(Player player, int count, boolean isPowerAttack, int comboIndex) {
        if (comboIndex >= 0) {
            PlayerHelper.setComboIndex(player, comboIndex);
        }
        ComboManager.triggerAutoAttack(player, count, isPowerAttack);
    }

    @Override
    public void attachPlayerVfx(Entity anchor, JsonObject params) {
        PlayerVfxManager.spawn(anchor, params);
    }

    @Override
    public void triggerTerrainDistortion(@Nullable Entity anchor, JsonObject params) {
        TerrainDistortionManager.trigger(anchor, params);
    }

    @Override
    public void triggerAfterimage(Player player, JsonObject params) {
        AfterimageManager.triggerFromScript(player, params);
    }

    @Override
    public void playCameraShake(int duration, float intensity) {
        CameraEffects.triggerCameraShake(duration, intensity);
    }

    @Override
    public void triggerHitStop(@Nullable Entity target, int ticks) {
        HitStopManager.trigger(target, ticks);
    }

    @Override
    public void scheduleClientTicks(Runnable action, int ticks) {
        ClientTickScheduler.schedule(action, ticks);
    }

    @Override
    public void setHoldSlowdown(Player player, float reduction) {
        if (player == null) {
            return;
        }
        ClientCombatState state = ComboManager.getState(player);
        if (state != null) {
            state.holdMovespeedReduction = Mth.clamp(reduction, 0.0f, 1.0f);
        }
    }

    @Override
    public boolean isFirstPerson() {
        return Minecraft.getInstance().options.getCameraType().isFirstPerson();
    }

    @Override
    public void playClientAnimation(
            Player player,
            String thirdPersonAnimationId,
            @Nullable String firstPersonAnimationId,
            @Nullable String serverAnimationId,
            float speed,
            boolean mirror,
            @Nullable String layer
    ) {
        if (player == null || thirdPersonAnimationId == null || thirdPersonAnimationId.isBlank()) {
            return;
        }
        ResourceLocation explicitLayer = null;
        if (layer != null && !layer.isBlank()) {
            String normalized = layer.trim().toUpperCase(Locale.ROOT);
            explicitLayer = switch (normalized) {
                case "ACTION", "ACTION_LAYER" -> PlayerAnimator.ACTION_LAYER;
                case "ATTACK", "ATTACK_LAYER" -> PlayerAnimator.ATTACK_LAYER;
                case "DEFENSE", "DEFENSE_LAYER" -> PlayerAnimator.DEFENSE_LAYER;
                case "DODGE", "DODGE_LAYER" -> PlayerAnimator.DODGE_LAYER;
                case "POSE", "POSE_ACTION", "POSE_ACTION_LAYER" -> PlayerAnimator.POSE_ACTION_LAYER;
                default -> null;
            };
        }
        String serverAnim = (serverAnimationId != null && !serverAnimationId.isBlank()) ? serverAnimationId : thirdPersonAnimationId;
        AnimationHelper.playAnimation(player, thirdPersonAnimationId, firstPersonAnimationId, serverAnim, speed, mirror, explicitLayer);
    }
}

