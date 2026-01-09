package net.dndats.hackersandslashers.impl.combat.mechanics.parry;

import net.dndats.api.assets.SoundEffects;
import net.dndats.api.events.PlayerParryEvent;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetPlayerParry;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerPlayerParry;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.impl.manager.stats.StaggerStats;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;

public class ParryManager {

    private static final Random lostHealthComparator = new Random();

    public static int getCooldown(Player player, ItemStack item) {
//        int baseCooldown = getParryStats(item, player).parryCooldown;
//        double reductionPercentage = PlayerHelper.getAttributeValue(player, ModAttributes.PARRY_RECHARGE_REDUCTION);
//        reductionPercentage = Math.max(0, Math.min(100, reductionPercentage));
//        int modifiedDuration = (int) (baseCooldown * (1 - (reductionPercentage / 100)));
//
//        return Math.max(15, modifiedDuration);

        return 20;
    }

    private static final HashSet<ResourceKey<DamageType>> damageSourcesAccepted = new HashSet<>(
            Arrays.asList(
                    DamageTypes.PLAYER_ATTACK,
                    DamageTypes.MOB_ATTACK,
                    DamageTypes.ARROW,
                    DamageTypes.MOB_ATTACK_NO_AGGRO,
                    DamageTypes.EXPLOSION,
                    DamageTypes.MOB_PROJECTILE
            )
    );

    /**
     * This method represents the block mechanic behavior
     *
     * @param damageReduction: the damage damageReduction reduced when blocked an attack
     * @param event: the event that is responsible by applying the block effect
     */

    public static void parryBehavior(float damageReduction, LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (damageSourcesAccepted.stream().noneMatch(event.getSource()::is)) return;
        if (!PlayerHelper.isParrying(player)) return;
        if (!PlayerHelper.isInParryWindow(player)) {
            float cost = 2.0F + (event.getAmount() * 0.2F);
            EnergyHelper.consumeAdditionalEnergy(player, cost);

            SoundEffects.playBlockSound(player);
            ItemHelper.damageBlockWeapon(player, (int) event.getAmount());
            return;
        }

        PlayerParryEvent triggeredEvent = new PlayerParryEvent(
                player, calculateReducedDamage(event.getAmount(), damageReduction),
                event.getSource().getEntity(), damageReduction
        );

        NeoForge.EVENT_BUS.post(triggeredEvent);
        if (triggeredEvent.isCanceled()) return;

        if (isParrySuccessful(player, event) || !HackersAndSlashers.serverConfig.should_parry_fail) {
            handleParryEffects(player, event, triggeredEvent.getDamageReductionPercent());
        } else {
            handleParryFailEffects(player, event);
        }
    }

    // Automatically resets the block duration
    public static void blockHardCap(ServerTickEvent.Post event) {
        var server = event.getServer();
        for (var player : server.getPlayerList().getPlayers()) {
            boolean isParrying = PlayerHelper.isParrying(player);
            if (!isParrying) continue;

            long now = player.level().getGameTime();
            if (now >= player.getData(ModDataAttachments.IS_PARRYING).getGuardHardCapEnd()) {
                PlayerHelper.removeSpeedModifier(player);
                player.getData(ModDataAttachments.IS_PARRYING).setIsParrying(false);
                player.getData(ModDataAttachments.IS_PARRYING).syncData(player);
            }
        }
    }

    public static void projectileDeflectBehavior(ProjectileImpactEvent event) {
        if (HackersAndSlashers.serverConfig.should_parry_deflect_projectiles) {
            Projectile projectile = event.getProjectile();
            if (event.getRayTraceResult() instanceof EntityHitResult entityHitResult) {
                if (entityHitResult.getEntity() instanceof Player player) {
                    if (PlayerHelper.isParrying(player)) {

                        int impactForce = (int) calculateProjectileImpactForce(projectile);
                        ItemHelper.damageBlockWeapon(player, impactForce);

                        deflectProjectile(projectile);
                        SoundEffects.playParrySound(player);
                        event.getProjectile().setOwner(player);
                        event.setCanceled(true);
                    }
                }
            }
        }
    }

    private static float calculateProjectileImpactForce(Projectile projectile) {
        Vec3 motion = projectile.getDeltaMovement();

        double speed = motion.length();
        float forceFactor = 5.0f;

        return (float) (speed * forceFactor);
    }

    private static void deflectProjectile(Projectile projectile) {
        Vec3 motion = projectile.getDeltaMovement();
        Vec3 newMotion = new Vec3(
                -motion.x * (1.2 + (projectile.getRandom().nextDouble() - 0.1)),
                motion.y * (0.5 + (projectile.getRandom().nextDouble() - 0.1)),
                -motion.z * (1.2 + (projectile.getRandom().nextDouble() - 0.1))
        );

        projectile.setDeltaMovement(newMotion);
        projectile.hasImpulse = true;
    }

    private static boolean isParrySuccessful(Player player, LivingIncomingDamageEvent event) {
        float parryWeaponAttackDamage =
                (float) (ItemHelper.getBaseAttack(event.getEntity().getWeaponItem(), player) + player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE));
        return event.getAmount() < parryWeaponAttackDamage + PlayerHelper.getAttributeValue(player, ModAttributes.POSTURE);
    }

    private static void handleParryFailEffects(Player player, LivingIncomingDamageEvent event) {
        EntityHelper.staggerTarget(player, player, (int)
                ((20 + event.getAmount()) - PlayerHelper.getAttributeValue(player, ModAttributes.POSTURE))
        );

        SoundEffects.playParryFailSound(player);
        ItemHelper.damageBlockWeapon(player, (int) event.getAmount());
    }

    private static void handleParryEffects(Player player, LivingIncomingDamageEvent event, float damageReduction) {
        SoundEffects.playParrySound(player);
        ItemHelper.damageBlockWeapon(player, (int) event.getAmount());

        event.setAmount(calculateReducedDamage(event.getAmount(), damageReduction));

        if (shouldStaggerAttacker(event) && event.getSource().getEntity() instanceof LivingEntity entity) {
            EntityHelper.staggerTarget(player, entity, getParryStats(player.getWeaponItem(), player).staggerDuration);
            EnergyHelper.restoreAdditionalEnergy(player, 3.0F);
        }
    }

    public static StaggerStats getParryStats(ItemStack usedWeapon, @Nullable Player player) {
        StaggerStats stats = new StaggerStats();

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(usedWeapon.getItem());
        WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(itemId);

        if (override != null) {
            if (override.stagger != null) {
                stats.staggerDuration = override.stagger;
            }
            if (override.parryCooldown != null) {
                stats.parryCooldown = override.parryCooldown;
            }
        }

        if (stats.staggerDuration == 0 && HackersAndSlashers.serverConfig.enable_autogenerated_stagger_attributes) {
            float attackSpeed = ItemHelper.getAttackSpeed(usedWeapon, player);
            int baseStunDuration = 40;
            int minStunDuration = 5;
            double stunDuration;

            if (player == null) {
                stunDuration = baseStunDuration * Math.pow(0.85, 4 * 2);
            } else {
                stunDuration = baseStunDuration * Math.pow(0.85, attackSpeed * 2);
            }
            stats.staggerDuration = Math.max(minStunDuration, (int) stunDuration);
        }

        if (stats.parryCooldown == 0) {
            stats.parryCooldown = stats.staggerDuration * 2;
        }

        if (stats.staggerDuration == 0) {
            stats.staggerDuration = 20;
            stats.parryCooldown = stats.staggerDuration * 2;
        }

        return stats;
    }

    private static float calculateReducedDamage(float originalDamage, float reductionPercentage) {
        return originalDamage * (reductionPercentage / 100);
    }

    private static boolean shouldStaggerAttacker(LivingIncomingDamageEvent event) {
        if (HackersAndSlashers.serverConfig.parry_stagger_mode.equals("DISABLED")) return false;
        if (!event.getSource().isDirect() || !(event.getSource().getEntity() instanceof LivingEntity)) return false;

        if (HackersAndSlashers.serverConfig.parry_stagger_mode.equals("DEFAULT")) return true;
        if (HackersAndSlashers.serverConfig.parry_stagger_mode.equals("MISSING-HEALTH")) {
            int chance = lostHealthComparator.nextInt(100);

            if (event.getSource().getEntity() instanceof Mob mob) {
                return EntityHelper.getLostHealth(mob) >= chance;
            } else if (event.getSource().getEntity() instanceof Player player) {
                double healthPercentage = (player.getHealth() / player.getMaxHealth()) * 100;
                return (100 - healthPercentage) >= chance;
            }
            return false;
        }
        return false;
    }

    /**
     * This method triggers the defensive mode based on a parameter
     * @param duration: the parameter that controls the amount of time that the player will stay in defensive mode
     */

    public static void triggerDefensive(int duration, Player player, boolean isDefensiveState) {
        if (player == null) return;
        if (canParry(player) && isDefensiveState) {
            var playerData = player.getData(ModDataAttachments.IS_PARRYING);
            playerData.setIsParrying(true);
            PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerParry(playerData, duration));
        } else if (!isDefensiveState) {
            var playerData = player.getData(ModDataAttachments.IS_PARRYING);
            playerData.setIsParrying(false);
            PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerParry(playerData, duration));
        }
    }

    public static boolean canParry(Player player) {
        return  !player.isCrouching()
                && !PlayerHelper.isDodging(player)
                && !player.isPassenger()
                && !PlayerHelper.isParrying(player)
                && !PlayerHelper.isPointingAtInteractable(player)
                && ItemHelper.isHoldingParryItem(player)
                && !player.hasEffect(ModMobEffects.STAGGER)
                && !(player.getOffhandItem().getItem() instanceof ShieldItem)
                && (overrideUsable(player));
    }

    public static void cancel(Player player) {
        if (player == null) return;
        var playerData = player.getData(ModDataAttachments.IS_PARRYING);
        playerData.setIsParrying(false);
        PacketDistributor.sendToServer(new C2S_PacketSetPlayerParry(playerData));
    }

    private static boolean overrideUsable(Player player) {
        if (HackersAndSlashers.serverConfig.should_parry_override_usable_items) {
            return true;
        }
        return !(player.getOffhandItem().getUseDuration(player) > 0);
    }

}
