package net.dndats.hackersandslashers.handlers.patches;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncHealthIndicatorEffects;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncHealthIndicatorInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class VanillaSyncPatches {

    private static void sendToNearbyPlayers(LivingEntity entity) {
        if (entity.level() instanceof ServerLevel serverLevel) {
            List<ResourceLocation> effectIds = new ArrayList<>();

            for (MobEffectInstance instance : entity.getActiveEffects()) {
                ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(instance.getEffect().value());
                if (id != null) effectIds.add(id);
            }

            S2C_PacketSyncHealthIndicatorEffects effects = new S2C_PacketSyncHealthIndicatorEffects(entity.getId(), effectIds);
            S2C_PacketSyncHealthIndicatorInfo healthbarInfo = new S2C_PacketSyncHealthIndicatorInfo(entity.getId(), entity.getHealth(), entity.getAbsorptionAmount());

            for (ServerPlayer player : serverLevel.players()) {
                // Network culling
                // 24 * 24 = 576
                if (player.distanceToSqr(entity) <= 576) {
                    PacketDistributor.sendToPlayer(player, effects);
                    PacketDistributor.sendToPlayer(player, healthbarInfo);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onDamagePost(LivingDamageEvent.Post event) {
        if (!event.getEntity().level().isClientSide()) {
            sendToNearbyPlayers(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        if (!event.getEntity().level().isClientSide()) {
            sendToNearbyPlayers(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onEffectAdded(MobEffectEvent.Added event) {
        LivingEntity entity = event.getEntity();

        if (!entity.level().isClientSide())
            if (entity.level().getServer() != null) {
                entity.level().getServer().execute(() -> {
                    sendToNearbyPlayers(entity);
                });
            }
    }

    @SubscribeEvent
    public static void onEffectRemoved(MobEffectEvent.Remove event) {
        LivingEntity entity = event.getEntity();

        if (!entity.level().isClientSide())
            if (entity.level().getServer() != null) {
                entity.level().getServer().execute(() -> {
                    sendToNearbyPlayers(entity);
                });
            }
    }

    @SubscribeEvent
    public static void onEffectExpired(MobEffectEvent.Expired event) {
        LivingEntity entity = event.getEntity();

        if (!entity.level().isClientSide())
            if (entity.level().getServer() != null) {
                entity.level().getServer().execute(() -> {
                    sendToNearbyPlayers(entity);
                });
            }
    }

}