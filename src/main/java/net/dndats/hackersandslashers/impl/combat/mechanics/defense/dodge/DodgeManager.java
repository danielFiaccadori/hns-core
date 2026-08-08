package net.dndats.hackersandslashers.impl.combat.mechanics.defense.dodge;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerPlayerDodge;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public class DodgeManager {

    public static void dodgeBehavior(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if ((PlayerHelper.isDodging(player) || PlayerHelper.isInvulnerable(player)) && shouldDodgeDamage(event.getSource())) {
            event.setCanceled(true);
        }
    }

    public static void triggerDodge(Player player) {
        if (player == null) return;

        if (player instanceof LocalPlayer localPlayer) {
            Vec3 impulse = calculateDodgeVector(localPlayer);

            boolean isGoingBackwards = localPlayer.input.forwardImpulse < 0;
            Animator.playDodgeAnimation(player, isGoingBackwards);

            // O Dodge sempre aplica 5 ticks de invulnerabilidade e spawna speed lines se em primeira pessoa.
            net.dndats.hackersandslashers.client.utils.ClientMovementHelper.applyDashEffects(localPlayer, impulse, false, 0, true);
            // Força a parada do ataque atual, se houver, para evitar hitbox presa
            net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState state = net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager.getState(player);
            if (state.currentMoveId != null || state.attackSlowdownTicks > 0) {
                net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER);
                net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker.forceStopAttack();
                state.currentMoveId = null;
                state.attackSlowdownTicks = 0;
            }

            var playerData = localPlayer.getData(ModDataAttachments.IS_DODGING);
            playerData.setDodging(true);

            PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerDodge(playerData, 5, impulse.x, impulse.y, impulse.z));
        }
    }

    private static boolean shouldDodgeDamage(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;

        if (source.is(DamageTypeTags.BYPASSES_ARMOR) && !source.is(DamageTypes.MAGIC)) {
            if (source.is(DamageTypes.STARVE) || source.is(DamageTypes.DROWN)) return false;
        }

        // Fall damage is dodged/prevented
        // other damage sources if needed

        return true;
    }

    private static Vec3 calculateDodgeVector(LocalPlayer player) {
        float forward = player.input.forwardImpulse;
        float strafe = player.input.leftImpulse;
        float strength = player.isCrouching() ? 2.0F : 0.75F;
        
        boolean isTwoHanded = net.dndats.hackersandslashers.utils.helper.ItemHelper.getHandedness(player.getMainHandItem()) == net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness.TWO_HANDED;
        if (isTwoHanded) {
            strength = 0.45F;
        }

        if (forward == 0 && strafe == 0) {
            forward = 0.0f;
            strength = isTwoHanded ? 0.35F : 0.6f;
        }

        float f = player.getYRot() * ((float) Math.PI / 180F);
        float ax = (float) -Math.sin(f);
        float az = (float) Math.cos(f);
        float sx = (float) Math.cos(f);
        float sz = (float) Math.sin(f);

        double impulseX = (forward * ax * strength) + (strafe * sx * strength);
        double impulseZ = (forward * az * strength) + (strafe * sz * strength);

        double impulseY = player.onGround() ? 0 : 0.25F;

        return new Vec3(impulseX, impulseY, impulseZ);
    }

    public static boolean canDodge(Player player) {
        if (player.level().isClientSide()) {
            net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState state = net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager.getState(player);
            if (state != null) {
                if (state.pressStartTick != -1 || state.isWaitingForPowerAttackHit) {
                    return false;
                }
                // Previne o dodge (esquiva) durante o balanço da arma, antes do attack_window terminar
                if (state.currentMoveId != null && !state.firedInstructions.contains("attack_window_end")) {
                    return false;
                }
            }
        }
        return !PlayerHelper.isDodging(player)
                && !player.isPassenger()
                && !player.hasEffect(ModMobEffects.STAGGER)
                && !(player.getOffhandItem().getItem() instanceof ShieldItem);
    }

}
