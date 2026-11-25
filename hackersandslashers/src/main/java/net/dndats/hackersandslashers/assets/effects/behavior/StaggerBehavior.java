package net.dndats.hackersandslashers.assets.effects.behavior;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayMobAnimation;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.scripting.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Handles server/common gameplay and synchronization behavior for {@link ModMobEffects#STAGGER}.
 * Automatically synchronizes stagger state to tracking clients and triggers mob stagger animations
 * regardless of how the effect was applied.
 */
@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class StaggerBehavior {

    @SubscribeEvent
    public static void disableMobActions(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Mob mob && mob.hasEffect(ModMobEffects.STAGGER)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEffectAdded(MobEffectEvent.Added event) {
        MobEffectInstance effectInstance = event.getEffectInstance();
        if (effectInstance == null || !effectInstance.getEffect().equals(ModMobEffects.STAGGER)) {
            return;
        }

        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        serverLevel.getChunkSource().broadcast(
                entity,
                new ClientboundUpdateMobEffectPacket(entity.getId(), effectInstance, false)
        );

        if (entity instanceof Mob mob) {
            ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
            MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);
            if (override != null && override.stances.containsKey("onStaggered")) {
                ResourceLocation animId = ResourceLocation.parse(override.stances.get("onStaggered"));
                PacketDistributor.sendToPlayersTrackingEntity(
                        mob,
                        new S2C_PacketPlayMobAnimation(mob.getId(), animId, 1.0f)
                );
            }
        }
    }

    @SubscribeEvent
    public static void onEffectEnd(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() == null || !event.getEffectInstance().getEffect().equals(ModMobEffects.STAGGER)) {
            return;
        }
        handleStaggerCleared(event.getEntity());
    }

    @SubscribeEvent
    public static void onEffectRemoved(MobEffectEvent.Remove event) {
        if (event.isCanceled() || event.getEffectInstance() == null
                || !event.getEffectInstance().getEffect().equals(ModMobEffects.STAGGER)) {
            return;
        }
        handleStaggerCleared(event.getEntity());
    }

    private static void handleStaggerCleared(LivingEntity entity) {
        if (entity == null) {
            return;
        }
        if (entity instanceof Player player) {
            PlayerHelper.removeStunModifiers(player);
        } else {
            EntityHelper.removeStunModifiers(entity);
        }

        if (entity.level() instanceof ServerLevel serverLevel) {
            serverLevel.getChunkSource().broadcast(
                    entity,
                    new ClientboundRemoveMobEffectPacket(entity.getId(), ModMobEffects.STAGGER)
            );
        }
    }
}
