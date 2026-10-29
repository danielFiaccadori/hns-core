package net.dndats.hackersandslashers.handlers;


import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.compat.events.HealingDoneEvent;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnStaggerParticle;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.neoforge.network.PacketDistributor;


@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class VanillaEventHandler {

    @SubscribeEvent
    public static void onHealing(MobEffectEvent.Added event) {
        if (event.getEffectSource() instanceof Player player) {
            if (event.getEffectInstance() != null) {
                if (event.getEffectInstance().getEffect().equals(MobEffects.HEAL)) {
                    HealingDoneEvent healingEvent = new HealingDoneEvent(
                            (float) event.getEffectInstance().getAmplifier(), player, event.getEntity()
                    );
                    NeoForge.EVENT_BUS.post(healingEvent);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent event) {
        Player player = event.getPlayer();
        if (player.getTags().contains("hns_butterfingers_drop")) {
            player.getTags().remove("hns_butterfingers_drop");
            
            ItemEntity itemEntity = event.getEntity();
            Vec3 look = player.getLookAngle();
            itemEntity.setDeltaMovement(look.scale(0.4));
            itemEntity.hasImpulse = true;

            if (player instanceof ServerPlayer serverPlayer) {
                AdvancementHolder advancement = serverPlayer.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "butterfingers"));
                if (advancement != null) {
                    serverPlayer.getAdvancements().award(advancement, "dropped_weapon");
                }
            }
        }
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity entity) {
            if (!entity.level().isClientSide && entity.hasEffect(ModMobEffects.FLINCH) && entity.horizontalCollision) {
                entity.removeEffect(ModMobEffects.FLINCH);
                entity.addEffect(new MobEffectInstance(ModMobEffects.STAGGER, 30, 0, false, false));
                
                if (entity.level() instanceof ServerLevel serverLevel) {
                    PacketDistributor.sendToPlayersInDimension(serverLevel, new S2C_PacketSpawnStaggerParticle(entity.getId(), 30));
                }
                entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0f, 1.0f);
            }

            if (entity.hasEffect(ModMobEffects.STAGGER) || entity.hasEffect(ModMobEffects.FLINCH)) {
                if (entity.isUsingItem()) {
                    entity.stopUsingItem();
                }
            }
            
            if (entity.level().isClientSide() && entity instanceof Player player) {
                if (player.isSwimming() && PlayerHelper.isClientPlayerInCombatAction(player)) {
                    player.setPose(Pose.STANDING);
                }
            }
        }
    }

}
