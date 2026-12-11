package net.dndats.hackersandslashers.client.utils;

import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.player.Player;
import net.dndats.hackersandslashers.client.effects.RollVfxManager;
import net.dndats.hackersandslashers.client.effects.SpeedLineRenderer;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;

@OnlyIn(Dist.CLIENT)
public class ClientMovementHelper {

    /**
     * Calculates the frame-interpolated world position where the player should be attached to the target mob.
     * Continuously interpolates mob translation and rotation using partialTick for 60/144+ FPS precision.
     */
    public static Vec3 getInterpolatedGrapplePos(LivingEntity target, Vec3 grappleLocalOffset, float partialTick) {
        if (target == null) return Vec3.ZERO;
        
        double targetX = Mth.lerp(partialTick, target.xo, target.getX());
        double targetY = Mth.lerp(partialTick, target.yo, target.getY());
        double targetZ = Mth.lerp(partialTick, target.zo, target.getZ());
        
        if (grappleLocalOffset != null) {
            float targetYaw = Mth.rotLerp(partialTick, target.yBodyRotO, target.yBodyRot);
            float currentRads = -targetYaw * ((float)Math.PI / 180.0F);
            Vec3 worldOffset = grappleLocalOffset.yRot(currentRads);
            return new Vec3(targetX + worldOffset.x, targetY + worldOffset.y, targetZ + worldOffset.z);
        }
        
        return new Vec3(targetX, targetY + (target.getBbHeight() * 0.6), targetZ);
    }

    /**
     * Calculates the frame-interpolated eye position of the grappled player.
     */
    public static Vec3 getInterpolatedGrappleEyePos(Player player, LivingEntity target, Vec3 grappleLocalOffset, float partialTick) {
        Vec3 pos = getInterpolatedGrapplePos(target, grappleLocalOffset, partialTick);
        return player != null ? pos.add(0, player.getEyeHeight(), 0) : pos;
    }

    /**
     * Applies an impulse to the player and triggers all associated dash visual effects
     * (camera dash tilt, action smoke particles, speed lines, and procedural animation timers).
     *
     * @param player The local player.
     * @param impulse The impulse vector.
     * @param isInvulnerable Whether to grant invulnerability (in ticks).
     * @param invulnDuration Invulnerability duration in ticks.
     * @param spawnSpeedLines Whether to spawn speedlines on screen (first-person only).
     */
    public static void applyDashEffects(Player player, Vec3 impulse, boolean isInvulnerable, int invulnDuration, boolean spawnSpeedLines) {
        if (player == null) return;

        // 1. Apply Impulse
        player.setDeltaMovement(impulse);
        player.hasImpulse = true;

        triggerDashVisuals(player, impulse, isInvulnerable, invulnDuration, spawnSpeedLines);
    }

    /**
     * Triggers camera dash tilt, smoke particles, speed lines, and procedural animation timers
     * without overwriting the player's current velocity vector.
     *
     * @param player The local player.
     * @param impulse The impulse direction vector used for particle trails and sprint dust VFX.
     * @param isInvulnerable Whether to grant invulnerability (in ticks).
     * @param invulnDuration Invulnerability duration in ticks.
     * @param spawnSpeedLines Whether to spawn speedlines on screen (first-person only).
     */
    public static void triggerDashVisuals(Player player, Vec3 impulse, boolean isInvulnerable, int invulnDuration, boolean spawnSpeedLines) {
        if (player == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        // 2. Trigger Procedural Dash Leg Timer
        ClientCombatState state = ComboManager.getState(player);
        if (state != null) {
            state.proceduralDashLegTicks = 8;
            state.proceduralDashLegMaxTicks = 8;
        }

        // 3. Smoke Particles (Explosion simulating momentum/speed)
        for (int i = 0; i < 5; i++) {
            double offsetX = (mc.level.random.nextDouble() - 0.5) * 0.4;
            double offsetY = (mc.level.random.nextDouble() - 0.5) * 0.4;
            double offsetZ = (mc.level.random.nextDouble() - 0.5) * 0.4;
            
            mc.level.addParticle(ModParticles.ACTION_SMOKE.get(),
                    player.getX() + offsetX,
                    player.getY() + 0.1 + offsetY,
                    player.getZ() + offsetZ,
                    impulse.x * 0.2, 0.05, impulse.z * 0.2
            );
        }

        // 4. Speed Lines (If first-person and enabled via parameter)
        if (spawnSpeedLines && mc.options.getCameraType().isFirstPerson()) {
            SpeedLineRenderer.triggerSpeedLines(15);
        }

        // 5. Dash Tilt (Calculate roll and pitch based on player input direction)
        boolean up = mc.options.keyUp.isDown();
        boolean down = mc.options.keyDown.isDown();
        boolean left = mc.options.keyLeft.isDown();
        boolean right = mc.options.keyRight.isDown();

        float forward = up == down ? 0.0F : (up ? 1.0F : -1.0F);
        float strafe = left == right ? 0.0F : (left ? 1.0F : -1.0F);

        float rollDir = -strafe;
        float pitchDir = forward;
        
        // If the player is not pressing directional keys, default to a forward pitch dip
        if (Math.abs(rollDir) < 0.01f && Math.abs(pitchDir) < 0.01f) {
            pitchDir = 1f;
        }
        
        CameraEffects.triggerDashTilt(rollDir, pitchDir);

        // 6. Invulnerability
        if (isInvulnerable && invulnDuration > 0) {
            PlayerHelper.setInvulnerable(player, invulnDuration);
        }

        // 7. Sprint VFX (Spawns ground spikes/dust trail when sprinting)
        if (player.isSprinting()) {
            RollVfxManager.startRoll(player, impulse);
        }
    }

    /**
     * Triggers smooth impulse braking on the player when contacting a target.
     * Cushions initial horizontal momentum immediately and starts an exponential decay timer.
     *
     * @param player The local player.
     * @param state The client combat state.
     */
    public static void triggerImpulseBraking(Player player, ClientCombatState state) {
        if (player == null || state == null) return;
        Vec3 delta = player.getDeltaMovement();
        player.setDeltaMovement(delta.x * 0.35, delta.y, delta.z * 0.35);
        player.hasImpulse = true;
        state.impulseBrakingTicks = 3;
    }
}
