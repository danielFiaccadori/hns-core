package net.dndats.api.helper;

import net.dndats.api.assets.AbstractCriticalHit;
import net.dndats.api.events.LivingAttackCriticalEvent;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketDamageFlashEffect;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayCameraShake;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnCritParticle;
import net.dndats.hackersandslashers.impl.manager.DamageManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public class DamageHelper {

    /**
     * <b>From value critical damage</b>
     * <p>Gets a flat value with <i>original amount</i> and deals it as a critical damage
     * with the <i>multiplier</i> value. This is specially useful to deal indirect critical damage.</p>
     *
     * @param target: the living to receive the critical damage
     * @param source: the damage source
     * @param type: the type of critical hit to deal
     * @param originalAmount: the original damage value
     * @param multiplier: the multiplier of the damage
     */
    public static void dealCriticalDamageFromFlatValue(LivingEntity target, DamageSource source, float originalAmount, float multiplier, AbstractCriticalHit type) {
        if (DamageManager.isAnyCriticalEnabled() && source.getEntity().level() != null) {

            if (source.getEntity() instanceof LivingEntity sourceEntity) {
                LivingAttackCriticalEvent triggeredEvent = new LivingAttackCriticalEvent(
                        sourceEntity,
                        target,
                        originalAmount * Math.max(1, multiplier),
                        multiplier,
                        originalAmount,
                        type
                );

                NeoForge.EVENT_BUS.register(triggeredEvent);

                if (triggeredEvent.isCanceled()) return;

                if (source.getEntity() instanceof Player player) {
                    PacketDistributor.sendToPlayer((ServerPlayer) player, new S2C_PacketPlayCameraShake(10, 1 + originalAmount / 100));
                }
                PacketDistributor.sendToPlayersTrackingEntity(target, new S2C_PacketSpawnCritParticle(target.getId()));
                PacketDistributor.sendToPlayersTrackingEntity(target, new net.dndats.hackersandslashers.common.network.packets.S2C_PacketDamageFlashEffect(target.getId(), source.toString(), true, net.dndats.hackersandslashers.datapacks.enums.HitType.NONE, 0f, false, 0f, 0f, 0f));

//                PacketDistributor.sendToPlayersInDimension((ServerLevel) sourceEntity.level(),
//                        new S2C_PacketSpawnAttackParticle(target.getId(),
//                                (int) triggeredEvent.getAmount(),
//                                true));

                target.hurt(source, triggeredEvent.getAmount());
            }
        }
    }

    /**
     * <b>From event critical damage</b>
     * <p>Gets an event and applies a critical multiplier based on it.
     * This is specially useful to deal direct critical damage.</p>
     *
     * @param event: the event in context
     * @param type: the type of critical hit to deal
     * @param multiplier: the multiplier of the damage
     */
    public static void dealCriticalDamageFromDamageEvent(LivingIncomingDamageEvent event, float multiplier, AbstractCriticalHit type) {
        if (DamageManager.isAnyCriticalEnabled()) {
            if (event.getSource().getEntity() instanceof LivingEntity sourceEntity) {

                LivingAttackCriticalEvent triggeredEvent = new LivingAttackCriticalEvent(
                        sourceEntity,
                        event.getEntity(),
                        event.getAmount() * Math.max(1, multiplier),
                        multiplier,
                        event.getAmount(),
                        type
                );

                NeoForge.EVENT_BUS.register(triggeredEvent);

                if (event.isCanceled()) return;

                if (sourceEntity instanceof Player player) {
                    PacketDistributor.sendToPlayer((ServerPlayer) player, new S2C_PacketPlayCameraShake(10, 1 + event.getAmount() / 100));
                }
                PacketDistributor.sendToPlayersTrackingEntity(event.getEntity(), new S2C_PacketSpawnCritParticle(event.getEntity().getId()));
                PacketDistributor.sendToPlayersTrackingEntity(event.getEntity(), new net.dndats.hackersandslashers.common.network.packets.S2C_PacketDamageFlashEffect(event.getEntity().getId(), event.getSource().toString(), true, net.dndats.hackersandslashers.datapacks.enums.HitType.NONE, 0f, false, 0f, 0f, 0f));

//                PacketDistributor.sendToPlayersInDimension((ServerLevel) sourceEntity.level(),
//                        new S2C_PacketSpawnAttackParticle(event.getEntity().getId(),
//                                (int) (triggeredEvent.getAmount()),
//                                true));

                event.setAmount(triggeredEvent.getAmount());
            }
        }
    }

}
