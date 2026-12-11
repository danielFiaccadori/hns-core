package net.dndats.hackersandslashers.handlers.movement;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.movement.jump.JumpStateManager;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Intercepts player jump, tick, knockback, and external impact events and delegates
 * jump-origin lifecycle transitions cleanly to {@link JumpStateManager}.
 */
@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class JumpStateHandler {

    @SubscribeEvent
    public static void onLivingJump(LivingEvent.LivingJumpEvent event) {
        try {
            if (event.getEntity() instanceof Player player) {
                JumpStateManager.onPlayerJump(player);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        try {
            JumpStateManager.tickJumpState(event.getEntity());
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingKnockBack(LivingKnockBackEvent event) {
        try {
            if (!event.isCanceled() && event.getEntity() instanceof Player player) {
                JumpStateManager.interruptJump(player);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onIncomingExternalImpact(LivingIncomingDamageEvent event) {
        try {
            if (event.isCanceled() || !(event.getEntity() instanceof Player player) || player.level().isClientSide()) {
                return;
            }
            DamageSource source = event.getSource();
            if (source.is(DamageTypes.FALL)) {
                return;
            }
            if (source.getEntity() != null
                    || source.is(DamageTypeTags.IS_EXPLOSION)
                    || source.is(DamageTypeTags.IS_PROJECTILE)) {
                JumpStateManager.interruptJump(player);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }
}
