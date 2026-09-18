package net.dndats.hackersandslashers.impl.combat.mechanics.bash;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.api.events.PlayerBashEvent;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerPlayerBash;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.monster.Creeper;


public class BashManager {

    public static int getCooldown(Player player) {
//        int baseCooldown = 120;
//        double reductionPercentage = player.getMaxHealth() + player.getAbsorptionAmount();
//        reductionPercentage = Math.max(0, Math.min(100, reductionPercentage));
//        int modifiedDuration = (int) (baseCooldown * (1 - (reductionPercentage / 100)));
//
//        return Math.max(20, modifiedDuration);

        return 20;
    }

    public static double getBashStrength() {
        return ServerConfig.BASE_BASH_STRENGTH.get();
    }

    public static void triggerBashing(int duration, Player player) {
        if (player == null) return;
        if (!canBash(player)) return;

        if (player.level().isClientSide()) {
            applyDash(player);

            var playerData = player.getData(ModDataAttachments.IS_BASHING);
            playerData.setBashing(true);
            
            PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerBash(playerData, duration));
            PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketServerBashExecute());
        }
    }

    public static void handleBashHit(Player player, LivingEntity target) {
        PlayerBashEvent triggeredEvent = new PlayerBashEvent(
                player,
                target,
                getBashStrength()
        );
        NeoForge.EVENT_BUS.post(triggeredEvent);
        if (triggeredEvent.isCanceled()) return;

        double dx = target.getX() - player.getX();
        double dz = target.getZ() - player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance == 0) return;

        dx /= distance;
        dz /= distance;

        target.hurtMarked = true;

        Float customMultiplier = null;
        net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride offhandStats = ItemHelper.resolvePresetStats(player.getOffhandItem());
        if (offhandStats != null && offhandStats.stances != null && offhandStats.stances.getOnBash(player) != null) {
            if (offhandStats.weaponAttributes != null && offhandStats.weaponAttributes.bashKnockbackMultiplier != null) {
                customMultiplier = offhandStats.weaponAttributes.bashKnockbackMultiplier;
            }
        }
        if (customMultiplier == null) {
            net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride mainhandStats = ItemHelper.resolvePresetStats(player.getMainHandItem());
            if (mainhandStats != null && mainhandStats.stances != null && mainhandStats.stances.getOnBash(player) != null) {
                if (mainhandStats.weaponAttributes != null && mainhandStats.weaponAttributes.bashKnockbackMultiplier != null) {
                    customMultiplier = mainhandStats.weaponAttributes.bashKnockbackMultiplier;
                }
            }
        }

        double multiplier = customMultiplier != null ? customMultiplier : 0.8;
        boolean isShield = ItemHelper.isShield(player.getMainHandItem()) || ItemHelper.isShield(player.getOffhandItem());

        double baseBash = getBashStrength() * multiplier;
        double scaling = (player.getHealth() + player.getAbsorptionAmount()) * (isShield ? 0.002 : 0.005);
        double strength = baseBash + scaling;
        
        target.knockback(strength, -dx, -dz);

        if (target instanceof Player targetPlayer) {
            if (targetPlayer.isBlocking()) {
                targetPlayer.disableShield();
            }
            if (net.dndats.hackersandslashers.utils.helper.PlayerHelper.isParrying(targetPlayer)) {
                net.dndats.hackersandslashers.impl.combat.mechanics.defense.parry.ParryManager.cancel(targetPlayer);
            }
        } else {
            // Controle de grupo extra para Mobs: Flinch
            target.addEffect(new MobEffectInstance(ModMobEffects.FLINCH, 20, 0, false, false));
            target.stopUsingItem();
            
            // Se for um Creeper, interrompe a explosão e zera o tempo
            if (target instanceof Creeper creeper) {
                creeper.setSwellDir(-1);
                ((net.dndats.hackersandslashers.mixin.accessor.CreeperAccessor) creeper).setSwell(0);
            }
        }

        if (ServerConfig.SHOULD_BASH_APPLY_SLOWNESS.get()) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                    ServerConfig.BASH_SLOWNESS_DURATION_TICKS.get(), 0, false, false));
        }
    }

    public static void applyDash(Player player) {
        if (player instanceof Player localPlayer) {
            Vec3 lookDirection = player.getLookAngle();
            Vec3 dashVector = lookDirection.scale(getBashStrength());
            net.dndats.hackersandslashers.client.utils.ClientMovementHelper.applyDashEffects(localPlayer, player.getDeltaMovement().add(dashVector), false, 0, true);
        }
    }

    public static boolean canBash(Player player) {
        net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride.WeaponStancesData offhandStances = net.dndats.hackersandslashers.utils.helper.ItemHelper.getStances(player.getOffhandItem());
        net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride.WeaponStancesData mainhandStances = net.dndats.hackersandslashers.utils.helper.ItemHelper.getStances(player.getMainHandItem());

        boolean hasBash = false;
        if (offhandStances != null && offhandStances.getOnBash(player) != null) hasBash = true;
        else if (mainhandStances != null && mainhandStances.getOnBash(player) != null) hasBash = true;

        if (!hasBash) return false;

        if (player.hasEffect(ModMobEffects.STAGGER)) return false;
        if (net.dndats.hackersandslashers.utils.helper.PlayerHelper.isGrappling(player)) return false;

        boolean isGuarding = player.isBlocking() || net.dndats.hackersandslashers.utils.helper.PlayerHelper.isParrying(player);
        if (!isGuarding) return false;

        return true;
    }

    public static void checkWallCollision(LivingEntity entity) {
        if (entity.level().isClientSide) return;
        if (entity.hasEffect(ModMobEffects.FLINCH) && entity.horizontalCollision) {
            // Check if hurtTime is recent or we can just apply it anytime horizontalCollision happens during Flinch
            entity.removeEffect(ModMobEffects.FLINCH);
            entity.addEffect(new MobEffectInstance(ModMobEffects.STAGGER, 30, 0, false, false));
            
            if (entity.level() instanceof ServerLevel serverLevel) {
                PacketDistributor.sendToPlayersInDimension(serverLevel, new net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnStaggerParticle(entity.getId(), 30));
            }
            entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0f, 1.0f);
        }
    }

}
