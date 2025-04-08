package net.dndats.hackersandslashers.api.combat.mechanics.bash;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.events.PlayerBashEvent;
import net.dndats.hackersandslashers.client.effects.SoundEffects;
import net.dndats.hackersandslashers.common.network.packets.PacketTriggerPlayerBash;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.TickPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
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

    public static void bashBehavior(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!PlayerHelper.isBashing(player)) return;
        handleBashEffects(player, event);
    }

    private static void handleBashEffects(Player player, LivingIncomingDamageEvent event) {
        SoundEffects.playBashSound(player);
        Entity target = event.getSource().getEntity();

        PlayerBashEvent triggeredEvent = new PlayerBashEvent(
                player,
                target,
                getBashStrength()
        );

        NeoForge.EVENT_BUS.post(triggeredEvent);

        if (triggeredEvent.isCanceled()) return;

        if (event.getSource().getEntity() instanceof LivingEntity source) {
            applyKnockback(player, source, triggeredEvent.getKnockbackPower());
        }
    }

    private static void applyKnockback(Player player, LivingEntity attacker, double strength) {
        double dx = player.getX() - attacker.getX();
        double dz = player.getZ() - attacker.getZ();

        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance == 0) return;

        dx /= distance;
        dz /= distance;

        attacker.hurtMarked = true;
        attacker.knockback(strength + (player.getMaxHealth() + player.getAbsorptionAmount()) * 0.01, dx, dz);

//        attacker.addEffect(new MobEffectInstance(ModMobEffects.AIRBORNE, 60, 1, false, false));

        if (HackersAndSlashers.serverConfig.should_bash_apply_slowness) {
            attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, HackersAndSlashers.serverConfig.bash_slowness_duration_ticks, 0, false, false));
        }

        // Damage 10% of armor if configured
        if (HackersAndSlashers.serverConfig.should_bash_deal_damage) {
            attacker.hurt(new DamageSource(player.level().holderOrThrow(DamageTypes.PLAYER_ATTACK), player),
                    (float) ((player.getArmorValue() * 0.25)));
        }
    }

    public static void triggerBashing(int duration, Player player) {
        if (player == null) return;
        if (canBash(player)) {
            applyDash(player);
            var playerData = player.getData(ModData.IS_BASHING);
            playerData.setBashing(true);
            PacketDistributor.sendToServer(new PacketTriggerPlayerBash(playerData, duration));
        }
    }

    public static void applyDash(Player player) {
        Vec3 lookDirection = player.getLookAngle();
        Vec3 dashVector = lookDirection.scale(getBashStrength());
        player.setDeltaMovement(player.getDeltaMovement().add(dashVector));
    }

    public static boolean canBash(Player player) {
        return player.isBlocking()
                && !player.hasEffect(ModMobEffects.STUN)
                && ItemHelper.isHoldingBashItem(player);
    }

}
