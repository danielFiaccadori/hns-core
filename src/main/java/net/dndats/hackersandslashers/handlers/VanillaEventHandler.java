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
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;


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
            net.dndats.hackersandslashers.impl.combat.mechanics.bash.BashManager.checkWallCollision(entity);

            if (entity.hasEffect(net.dndats.hackersandslashers.common.setup.ModMobEffects.STAGGER) || entity.hasEffect(net.dndats.hackersandslashers.common.setup.ModMobEffects.FLINCH)) {
                if (entity.isUsingItem()) {
                    entity.stopUsingItem();
                }
                if (entity.level().isClientSide() && entity instanceof LocalPlayer localPlayer) {
                    var state = net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager.getState(localPlayer);
                    if (state.isPowerAttackCharging || state.currentMoveId != null || state.pressStartTick != -1) {
                        net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(localPlayer, net.dndats.api.animations.PlayerAnimator.ACTION_LAYER);
                        net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(localPlayer, net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER);
                        net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker.forceStopAttack();
                        state.resetCharge();
                        state.currentMoveId = null;
                        state.attackSlowdownTicks = 0;
                    }
                }
            }
            
            if (entity.level().isClientSide() && entity instanceof Player player) {
                if (player.isSwimming() && net.dndats.hackersandslashers.utils.helper.PlayerHelper.isClientPlayerInCombatAction(player)) {
                    player.setPose(Pose.STANDING);
                }
            }
        }
    }

}
