package net.dndats.hackersandslashers.assets.effects.behavior;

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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

public class StaggerBehavior {

    public static boolean shouldCancelAttackerDamage(Entity attacker) {
        return attacker instanceof Mob mob && mob.hasEffect(ModMobEffects.STAGGER);
    }

    public static void onStaggerAdded(LivingEntity entity, MobEffectInstance effectInstance) {
        if (entity == null || effectInstance == null || !effectInstance.getEffect().equals(ModMobEffects.STAGGER)) {
            return;
        }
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

    public static void onStaggerCleared(LivingEntity entity, MobEffectInstance effectInstance) {
        if (entity == null || effectInstance == null || !effectInstance.getEffect().equals(ModMobEffects.STAGGER)) {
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
