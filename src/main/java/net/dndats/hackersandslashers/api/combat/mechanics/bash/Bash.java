package net.dndats.hackersandslashers.api.combat.mechanics.bash;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.events.PlayerBashEvent;
import net.dndats.hackersandslashers.common.network.packets.PacketTriggerPlayerBash;
import net.dndats.hackersandslashers.common.setup.ModData;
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

public class Bash {

    public static int getCooldown(Player player) {

        int baseCooldown = 120;
        double reductionPercentage = player.getMaxHealth() + player.getAbsorptionAmount();
        reductionPercentage = Math.max(0, Math.min(100, reductionPercentage));
        int modifiedDuration = (int) (baseCooldown * (1 - (reductionPercentage / 100)));

        return Math.max(20, modifiedDuration);
    }

    public static double getBashStrength() {
        return HackersAndSlashers.serverConfig.base_bash_strength;
    }

    public static void triggerBashing(int duration, Player player) {
        if (player == null) return;
        if (!canBash(player)) return;

        Vec3 start = player.position();
        Vec3 direction = player.getLookAngle().normalize();
        double strength = getBashStrength() + player.getMaxHealth() + player.getAbsorptionAmount();
        Vec3 end = start.add(direction.scale(strength));

        var aabb = player.getBoundingBox().expandTowards(direction.scale(strength)).inflate(1.0);
        var targets = player.level().getEntitiesOfClass(LivingEntity.class, aabb,
                e -> e != player && e.isAlive());

        for (LivingEntity target : targets) {
            handleBashHit(player, target);
        }

        applyDash(player);

        var playerData = player.getData(ModData.IS_BASHING);
        playerData.setBashing(true);
        PacketDistributor.sendToServer(new PacketTriggerPlayerBash(playerData, duration));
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

        double strength = getBashStrength() + (player.getMaxHealth() + player.getAbsorptionAmount()) * 0.01;
        target.knockback(strength, -dx, -dz);

        if (HackersAndSlashers.serverConfig.should_bash_apply_slowness) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                    HackersAndSlashers.serverConfig.bash_slowness_duration_ticks, 0, false, false));
        }

        if (HackersAndSlashers.serverConfig.should_bash_deal_damage) {
            target.hurt(new DamageSource(player.level().holderOrThrow(DamageTypes.PLAYER_ATTACK), player),
                    (float) ((player.getArmorValue() * 0.25)));
        }
    }

    public static void applyDash(Player player) {
        Vec3 lookDirection = player.getLookAngle();
        Vec3 dashVector = lookDirection.scale(getBashStrength());
        player.setDeltaMovement(player.getDeltaMovement().add(dashVector));
    }

    public static boolean canBash(Player player) {
        return player.isBlocking()
                && !player.hasEffect(ModMobEffects.STAGGER)
                && ItemHelper.isHoldingBashItem(player);
    }

}
