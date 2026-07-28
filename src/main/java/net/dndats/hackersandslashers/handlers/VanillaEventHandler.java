package net.dndats.hackersandslashers.handlers;


import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.compat.events.HealingDoneEvent;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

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
    public static void onPlayerJoin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        event.getEntity().sendSystemMessage(
                net.minecraft.network.chat.Component.literal("This is an experimental patch of HnS and should not be distributed!")
                        .withStyle(net.minecraft.ChatFormatting.RED, net.minecraft.ChatFormatting.BOLD)
        );
    }

}
