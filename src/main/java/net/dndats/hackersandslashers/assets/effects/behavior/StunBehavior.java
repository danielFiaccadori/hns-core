package net.dndats.hackersandslashers.assets.effects.behavior;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class StunBehavior {

    /**
     * These methods are related to stun uncommon behavior
     * @param event: every method takes an event to trigger an action
     */

    @OnlyIn(Dist.CLIENT)
    @SubscribeEvent
    public static void disablePlayerActions(ClientTickEvent.Pre event) {
        Player player = Minecraft.getInstance().player;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.keyAttack.isDown() && player.hasEffect(ModMobEffects.STUN)) {
            mc.options.keyAttack.setDown(false);
            player.resetAttackStrengthTicker();
        }
    }

    @SubscribeEvent
    public static void onEffectEnd(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() == null) return;
        if (event.getEffectInstance().getEffect().equals(ModMobEffects.STUN)) {
            if (event.getEntity() instanceof Mob mob) {
                mob.setNoAi(false);
            } else if (event.getEntity() instanceof Player player) {
                PlayerHelper.removeStunModifiers(player);
            }
        }
    }

    @SubscribeEvent
    public static void onEffectRemoved(MobEffectEvent.Remove event) {
        if (event.getEffectInstance() == null) return;
        if (event.getEffectInstance().getEffect().equals(ModMobEffects.STUN)) {
            if (event.getEntity() instanceof Mob mob) {
                mob.setNoAi(false);
            } else if (event.getEntity() instanceof Player player) {
                PlayerHelper.removeStunModifiers(player);
            }
        }
    }

}
