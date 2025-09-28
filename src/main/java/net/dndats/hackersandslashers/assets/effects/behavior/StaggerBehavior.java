package net.dndats.hackersandslashers.assets.effects.behavior;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class StaggerBehavior {

    /**
     * These methods are related to stun uncommon behavior
     * @param event: every method takes an event to trigger an action
     */

    @OnlyIn(Dist.CLIENT)
    @SubscribeEvent
    public static void disablePlayerActions(ClientTickEvent.Pre event) {
        Player player = Minecraft.getInstance().player;
        if (player != null) {
            if (player.hasEffect(ModMobEffects.STAGGER)) {
                player.resetAttackStrengthTicker();
            }
        }
    }

    @SubscribeEvent
    public static void disableMobActions(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Mob mob) {
            if (mob.hasEffect(ModMobEffects.STAGGER)) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onEffectEnd(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() == null) return;
        if (event.getEffectInstance().getEffect().equals(ModMobEffects.STAGGER)) {
            if (event.getEntity() instanceof Player player) {
                PlayerHelper.removeStunModifiers(player);
            } else {
                EntityHelper.removeStunModifiers(event.getEntity());
            }
        }
    }

    @SubscribeEvent
    public static void onEffectRemoved(MobEffectEvent.Remove event) {
        if (event.getEffectInstance() == null) return;
        if (event.getEffectInstance().getEffect().equals(ModMobEffects.STAGGER)) {
            if (event.getEntity() instanceof Player player) {
                PlayerHelper.removeStunModifiers(player);
            } else {
                EntityHelper.removeStunModifiers(event.getEntity());
            }
        }
    }

}
