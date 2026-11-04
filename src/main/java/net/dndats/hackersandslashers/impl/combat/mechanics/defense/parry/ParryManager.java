package net.dndats.hackersandslashers.impl.combat.mechanics.defense.parry;

import net.dndats.api.animations.PlayerAnimator;
import net.dndats.api.assets.SoundEffects;
import net.dndats.api.events.PlayerParryEvent;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetPlayerParry;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerPlayerParry;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketClientCancelAnimation;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnParryVFX;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.scripting.script_classes.StancesData;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;

// ░█▀█░█▀█░█▀▄░█▀▄░█░█░░░█▄█░█▀█░█▀█░█▀█░█▀▀░█▀▀░█▀▄
// ░█▀▀░█▀█░█▀▄░█▀▄░░█░░░░█░█░█▀█░█░█░█▀█░█░█░█▀▀░█▀▄
// ░▀░░░▀░▀░▀░▀░▀░▀░░▀░░░░▀░▀░▀░▀░▀░▀░▀░▀░▀▀▀░▀▀▀░▀░▀

public class ParryManager {

    private static final Random lostHealthComparator = new Random();

    public static int getCooldown(Player player, ItemStack item) {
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
     * @param damageReduction: the damage damageReduction reduced when blocked an ohAttack
     * @param event: the event that is responsible by applying the block effect
     */

    public static void parryBehavior(float damageReduction, LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (damageSourcesAccepted.stream().noneMatch(event.getSource()::is)) return;
        if (!PlayerHelper.isParrying(player)) return;

        if (!PlayerHelper.isInParryWindow(player)) {
            float damageIncoming = event.getAmount();
            float damageAbsorbed = damageIncoming * (damageReduction / 100.0f);

            float damageAfterArmor = CombatRules.getDamageAfterAbsorb(
                    player,
                    event.getAmount(), 
                    event.getSource(),
                    (float) player.getArmorValue(), 
                    (float) player.getAttributeValue(Attributes.ARMOR_TOUGHNESS)
            );
            
            float cost = (damageAfterArmor >= player.getHealth()) 
                    ? EnergyCosts.BLOCK_FATAL 
                    : EnergyCosts.BLOCK_MISS;

            if (EnergyHelper.tryConsume(player, cost)) {
                SoundEffects.playBlockSound(player);
                ItemHelper.damageBlockWeapon(player, (int) event.getAmount());

                event.setAmount(damageIncoming - damageAbsorbed);
            } else {
                handleParryFailEffects(player, event);
            }
            return;
        }

        PlayerParryEvent triggeredEvent = new PlayerParryEvent(
                player, calculateReducedDamage(event.getAmount(), damageReduction),
                event.getSource().getEntity(), damageReduction
        );

        NeoForge.EVENT_BUS.post(triggeredEvent);
        if (triggeredEvent.isCanceled()) return;

        if (isParrySuccessful(player, event)) {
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
        if (ServerConfig.SHOULD_PARRY_DEFLECT_PROJECTILES.get()) {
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
        return true;
    }

    private static void handleParryFailEffects(Player player, LivingIncomingDamageEvent event) {
        EntityHelper.staggerTarget(player, player, (int)
                ((20 + event.getAmount()) - PlayerHelper.getAttributeValue(player, ModAttributes.POSTURE))
        );

        cancel(player);
        SoundEffects.playParryFailSound(player);
        ItemHelper.damageBlockWeapon(player, (int) event.getAmount());
    }

    private static void handleParryEffects(Player player, LivingIncomingDamageEvent event, float damageReduction) {
        SoundEffects.playParrySound(player);
        ItemHelper.damageBlockWeapon(player, (int) event.getAmount());

        event.setCanceled(true);
        EnergyHelper.restoreAdditionalEnergy(player, EnergyCosts.PERFECT_PARRY_RECOVERY);

        if (shouldStaggerAttacker(event) && event.getSource().getEntity() instanceof LivingEntity entity) {
            EntityHelper.staggerTarget(player, entity, 30);
        }

        // Cancel active guard/parry state upon a perfect parry
        PlayerHelper.removeSpeedModifier(player);
        var parryData = player.getData(ModDataAttachments.IS_PARRYING);
        parryData.setIsParrying(false);
        parryData.syncData(player);

        Entity attacker = event.getSource().getEntity();
        int attackerId = attacker != null ? attacker.getId() : -1;

        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new S2C_PacketSpawnParryVFX(player.getId(), attackerId));
    }

    private static float calculateReducedDamage(float originalDamage, float reductionPercentage) {
        return originalDamage * (reductionPercentage / 100);
    }

    private static boolean shouldStaggerAttacker(LivingIncomingDamageEvent event) {
        if (ServerConfig.PARRY_STAGGER_MODE.get().equals("DISABLED")) return false;
        if (!event.getSource().isDirect() || !(event.getSource().getEntity() instanceof LivingEntity)) return false;

        if (ServerConfig.PARRY_STAGGER_MODE.get().equals("DEFAULT")) return true;
        if (ServerConfig.PARRY_STAGGER_MODE.get().equals("MISSING-HEALTH")) {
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
     * @param parryWindowDuration: the parameter that controls the amount of time that the player will stay in defensive mode
     */

    public static void triggerDefensive(int parryWindowDuration, Player player, boolean isDefensiveState) {
        if (player == null) return;
        if (canParry(player) && isDefensiveState) {
            var playerData = player.getData(ModDataAttachments.IS_PARRYING);
            playerData.setIsParrying(true);
            PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerParry(playerData, parryWindowDuration));
        } else if (!isDefensiveState) {
            var playerData = player.getData(ModDataAttachments.IS_PARRYING);
            playerData.setIsParrying(false);
            PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerParry(playerData, parryWindowDuration));
        }
    }

    /**
     * Determines whether the player can initiate a parry.
     * Prevents parrying while inside an active attack damage window.
     *
     * @param player The target player.
     * @return True if eligible to parry.
     */
    public static boolean canParry(Player player) {
        StancesData stances = ItemHelper.getStances(player.getMainHandItem());
        if (stances == null || stances.getOnParry(player) == null) return false;

        if (PlayerHelper.isGrappling(player)) return false;
        if (player.level().isClientSide()) {
            if (CombatHelper.isInActiveHitbox(player)) {
                return false;
            }
        }
        return  !player.isCrouching()
                && !PlayerHelper.isDodging(player)
                && !player.isPassenger()
                && !PlayerHelper.isParrying(player)
                && !PlayerHelper.isPointingAtInteractable(player)
                && ItemHelper.isHoldingParryItem(player)
                && !player.hasEffect(ModMobEffects.STAGGER)
                && canParryWithOffhandItem(player);
    }
    
    /**
     * Verifies if the offhand item permits parrying with the main hand weapon.
     *
     * @param player The target player.
     * @return True if offhand does not obstruct parry.
     */
    private static boolean canParryWithOffhandItem(Player player) {
        ItemStack offhand = player.getOffhandItem();
        
        if (offhand.isEmpty()) return true;
        if (offhand.getItem() instanceof ShieldItem || ItemHelper.isShield(offhand)) return false;
        
        if (offhand.getItem() instanceof BlockItem) {
            HitResult hit = player.pick(5.0d, 0.0f, false);
            return hit == null || hit.getType() != HitResult.Type.BLOCK;
        }
        
        return overrideUsable(player);
    }

    public static void cancel(Player player) {
        if (player == null) return;
        var playerData = player.getData(ModDataAttachments.IS_PARRYING);
        playerData.setIsParrying(false);

        if (player instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketClientCancelAnimation(player.getId(), PlayerAnimator.DEFENSE_LAYER));
        }

        PacketDistributor.sendToServer(new C2S_PacketSetPlayerParry(playerData));
    }

    private static boolean overrideUsable(Player player) {
        if (ServerConfig.SHOULD_PARRY_OVERRIDE_USABLE_ITEMS.get()) {
            return true;
        }
        return !(player.getOffhandItem().getUseDuration(player) > 0);
    }

}
