package net.dndats.hackersandslashers.handlers;

import net.dndats.api.animations.PlayerAnimator;
import net.dndats.api.helper.AnimationHelper;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.parry.ParryManager;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Objects;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class ParryHandler {

    @SubscribeEvent
    public static void updateLostHealth(LivingIncomingDamageEvent event) {
        try {
            if (event.getEntity() instanceof Mob target && event.getSource().getEntity() instanceof Player) {
                EntityHelper.updateLostHealth(target);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void onParryReduceKnockback(LivingKnockBackEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        if (player.getData(ModDataAttachments.IS_PARRYING).getIsParrying()) {
            event.setStrength(0.2F);
        }
    }

    @SubscribeEvent
    public static void autoCancelParry(ServerTickEvent.Post event) {
        try {
            ParryManager.blockHardCap(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void handleParryBehavior(LivingIncomingDamageEvent event) {
        try {
            ParryManager.parryBehavior(50, event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void handleProjectileDeflectBehavior(ProjectileImpactEvent event) {
        try {
            ParryManager.projectileDeflectBehavior(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
