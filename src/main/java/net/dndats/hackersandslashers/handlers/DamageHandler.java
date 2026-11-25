package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.hackersandslashers.events.LivingAttackCriticalEvent;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.critical.logic.HeadshotLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.RiposteLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.SneakAttackLogic;
import net.dndats.hackersandslashers.impl.manager.CombatCadenceManager;
import net.dndats.hackersandslashers.impl.manager.DamageManager;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.impl.manager.TemporaryAttributeManager;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class DamageHandler {

    @SubscribeEvent
    public static void disableCritical(LivingAttackCriticalEvent event) {
        if (event.getCriticalLogic() instanceof SneakAttackLogic && !ServerConfig.ENABLE_SNEAK_ATTACK.get()) {
            event.setCanceled(true);
        }
        if (event.getCriticalLogic() instanceof RiposteLogic && !ServerConfig.ENABLE_RIPOSTE.get()) {
            event.setCanceled(true);
        }
        if (event.getCriticalLogic() instanceof HeadshotLogic && !ServerConfig.ENABLE_HEADSHOT.get()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void applyDamageModifiers(LivingIncomingDamageEvent event) {
        try {
            DamageManager.modifyIncomingDamage(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void applyKnockbackModifiers(LivingKnockBackEvent event) {
        try {
            DamageManager.modifyAttackKnockback(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        try {
            DamageManager.handlePostDamage(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void setInstakillPvpFlag(LivingDeathEvent event) {
        try {
            if (event.getEntity() instanceof Player victim && event.getSource().getEntity() instanceof Player) {
                CompoundTag data = victim.getPersistentData();
                if (!data.contains("last_sneak_attack_time")) return;

                long hitTime = data.getLong("last_sneak_attack_time");
                long now = victim.level().getGameTime();

                if (now - hitTime <= 2) {
                    data.putBoolean("was_assassinated", true);
                }
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void setInstakillPveFlag(LivingIncomingDamageEvent event) {
        try {
//            if (event.getEntity() instanceof Mob victim && event.getSource().getEntity() instanceof Player attacker) {
//                boolean isLethal = event.getAmount() >= victim.getMaxHealth();
//                if (isLethal) {
//                    victim.getPersistentData().putBoolean("was_assassinated", true);
//                }
//            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void removeSneakAttackFlag(PlayerEvent.PlayerRespawnEvent event) {
        try {
            if (!(event.getEntity() instanceof ServerPlayer player)) return;
            CompoundTag data = player.getPersistentData();
            data.remove("last_sneak_attack_time");
            data.remove("was_assassinated");
            player.getData(ModDataAttachments.PLAYER_RUNE_DATA).syncToClient(player);
            RuneManager.refreshPlayerRuneAttributes(player);
            TemporaryAttributeManager.clearPlayer(player);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            CombatCadenceManager.clearPlayer(event.getEntity().getUUID());
            TemporaryAttributeManager.clearPlayer(event.getEntity());
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
