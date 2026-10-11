package net.dndats.hackersandslashers.client.utils;

import net.minecraft.world.entity.player.Player;
import net.dndats.hackersandslashers.client.effects.SpeedLineRenderer;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetInvulnerable;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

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
     * Aplica um impulso ao jogador e aciona todos os efeitos visuais associados a dashes rápidos
     * (Dash Tilt da câmera, partículas POOF, SpeedLines).
     *
     * @param player O jogador local.
     * @param impulse O vetor de impulso.
     * @param isInvulnerable Se deve aplicar invulnerabilidade (em ticks).
     * @param invulnDuration Duração da invulnerabilidade em ticks.
     * @param spawnSpeedLines Se deve spawnar speedlines na tela (apenas em primeira pessoa).
     */
    public static void applyDashEffects(Player player, Vec3 impulse, boolean isInvulnerable, int invulnDuration, boolean spawnSpeedLines) {
        if (player == null) return;
        Minecraft mc = Minecraft.getInstance();

        // 1. Aplica o Impulso
        player.setDeltaMovement(impulse);
        player.hasImpulse = true;

        // 2. Partícula POOF (Explosão de fumaça simulando força/velocidade)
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

        // 3. Speed Lines (Se em primeira pessoa e habilitado via parâmetro)
        if (spawnSpeedLines && mc.options.getCameraType().isFirstPerson()) {
            SpeedLineRenderer.triggerSpeedLines(15);
        }

        // 4. Dash Tilt (Calcula roll e pitch baseado na direção do input do jogador)
        boolean up = mc.options.keyUp.isDown();
        boolean down = mc.options.keyDown.isDown();
        boolean left = mc.options.keyLeft.isDown();
        boolean right = mc.options.keyRight.isDown();

        float forward = up == down ? 0.0F : (up ? 1.0F : -1.0F);
        float strafe = left == right ? 0.0F : (left ? 1.0F : -1.0F);

        float rollDir = -strafe;
        float pitchDir = forward;
        
        // Se o jogador não estiver apertando nada (ex: Bash estacionário ou pulo), força um pitch dip pra frente
        if (Math.abs(rollDir) < 0.01f && Math.abs(pitchDir) < 0.01f) {
            pitchDir = 1f;
        }
        
        CameraEffects.triggerDashTilt(rollDir, pitchDir);

        // 5. Invulnerabilidade
        if (isInvulnerable && invulnDuration > 0) {
            var invData = player.getData(ModDataAttachments.IS_INVULNERABLE);
            invData.setInvulnerable(true);
            PacketDistributor.sendToServer(new C2S_PacketSetInvulnerable(invData, invulnDuration));
        }
    }
}
