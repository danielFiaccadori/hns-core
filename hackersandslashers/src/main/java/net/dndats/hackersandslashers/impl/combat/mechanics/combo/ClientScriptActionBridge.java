package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonObject;
import net.dndats.hnscript.scripting.execution.HnsClientSchedulerBridge;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public interface ClientScriptActionBridge {

    boolean shouldCancelMovementImpulse(Player player);

    void applyClientImpulseEffects(Player player, Vec3 targetVelocity, boolean canPassThroughTargets);

    default void triggerDashVisuals(Player player, Vec3 impulseVector, boolean canPassThroughTargets) {
    }

    default float[] getClientMovementInput() {
        return new float[]{0.0f, 0.0f};
    }

    void triggerEnvelopment(Player player, JsonObject params);

    void replaceCrosshair(String texture, @Nullable String track);

    boolean triggerCustomAttackStep(Player player, JsonObject stepObj);

    void triggerComboAutoAttack(Player player, int count, boolean isPowerAttack, int comboIndex);

    void spawnClientVfxEntity(Entity anchor, JsonObject params);

    void attachPlayerVfx(Entity anchor, JsonObject params);

    default void triggerTerrainDistortion(@Nullable Entity anchor, JsonObject params) {
    }

    default void triggerAfterimage(Player player, JsonObject params) {
    }

    void playCameraShake(int duration, float intensity);

    void triggerHitStop(@Nullable Entity target, int ticks);

    void scheduleClientTicks(Runnable action, int ticks);

    default void setHoldSlowdown(Player player, float reduction) {
    }

    default boolean isFirstPerson() {
        return false;
    }

    default void playClientAnimation(
            Player player,
            String clientAnimationId,
            @Nullable String serverAnimationId,
            float speed,
            boolean mirror,
            @Nullable String layer
    ) {
        playClientAnimation(player, clientAnimationId, null, serverAnimationId, speed, mirror, layer);
    }

    default void playClientAnimation(
            Player player,
            String thirdPersonAnimationId,
            @Nullable String firstPersonAnimationId,
            @Nullable String serverAnimationId,
            float speed,
            boolean mirror,
            @Nullable String layer
    ) {
    }

    default void cancelClientAnimation(Player player, @Nullable ResourceLocation layerId) {
    }

    final class Holder {
        private static volatile ClientScriptActionBridge instance;

        private Holder() {
        }

        public static void register(ClientScriptActionBridge bridge) {
            instance = bridge;
            HnsClientSchedulerBridge.register(bridge != null ? bridge::scheduleClientTicks : null);
        }

        @Nullable
        public static ClientScriptActionBridge get() {
            return instance;
        }
    }
}

