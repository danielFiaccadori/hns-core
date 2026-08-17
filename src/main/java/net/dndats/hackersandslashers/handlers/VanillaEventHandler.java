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
    public static void onItemToss(net.neoforged.neoforge.event.entity.item.ItemTossEvent event) {
        Player player = event.getPlayer();
        if (player.getTags().contains("hns_butterfingers_drop")) {
            player.getTags().remove("hns_butterfingers_drop");
            
            net.minecraft.world.entity.item.ItemEntity itemEntity = event.getEntity();
            net.minecraft.world.phys.Vec3 look = player.getLookAngle();
            itemEntity.setDeltaMovement(look.scale(0.4));
            itemEntity.hasImpulse = true;

            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                net.minecraft.advancements.AdvancementHolder advancement = serverPlayer.server.getAdvancements().get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "butterfingers"));
                if (advancement != null) {
                    serverPlayer.getAdvancements().award(advancement, "dropped_weapon");
                }
            }
        }
    }

    @SubscribeEvent
    public static void onEntityTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.LivingEntity entity) {
            net.dndats.hackersandslashers.impl.combat.mechanics.bash.BashManager.checkWallCollision(entity);

            if (entity.hasEffect(net.dndats.hackersandslashers.common.setup.ModMobEffects.STAGGER)) {
                if (entity.isUsingItem()) {
                    entity.stopUsingItem();
                }
            }
        }
    }

}
