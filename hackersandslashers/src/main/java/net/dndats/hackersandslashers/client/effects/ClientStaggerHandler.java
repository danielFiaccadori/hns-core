package net.dndats.hackersandslashers.client.effects;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.assets.particles.effects.stun.instance.StaggerIndicator;
import net.dndats.hackersandslashers.assets.particles.effects.stun.providers.StaggerIndicatorProvider;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Client-side handler for {@link ModMobEffects#STAGGER}: disables attack charge recovery
 * for staggered players and automatically attaches/cleans up {@link StaggerIndicator}
 * overhead particles for any staggered entity.
 */
@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ClientStaggerHandler {

    private static final Map<Integer, StaggerIndicator> ACTIVE_INDICATORS = new HashMap<>();
    private static ClientLevel lastTrackedLevel;

    @SubscribeEvent
    public static void disablePlayerActions(ClientTickEvent.Pre event) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.hasEffect(ModMobEffects.STAGGER)) {
            player.resetAttackStrengthTicker();
        }
    }

    @SubscribeEvent
    public static void onClientTickPost(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            if (!ACTIVE_INDICATORS.isEmpty()) {
                ACTIVE_INDICATORS.clear();
            }
            lastTrackedLevel = null;
            return;
        }
        if (level != lastTrackedLevel) {
            ACTIVE_INDICATORS.clear();
            lastTrackedLevel = level;
        }
    }

    @SubscribeEvent
    public static void onClientEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity living) || !(living.level() instanceof ClientLevel clientLevel)) {
            return;
        }

        int entityId = living.getId();
        StaggerIndicator existing = ACTIVE_INDICATORS.get(entityId);
        boolean isStaggered = living.isAlive() && living.hasEffect(ModMobEffects.STAGGER);

        if (!isStaggered) {
            if (existing != null) {
                existing.remove();
                ACTIVE_INDICATORS.remove(entityId);
            }
            return;
        }

        if (existing == null || !existing.isAlive() || StaggerIndicatorProvider.SPRITE_SET == null) {
            if (StaggerIndicatorProvider.SPRITE_SET == null) {
                return;
            }
            StaggerIndicator indicator = new StaggerIndicator(
                    clientLevel,
                    living.getX(),
                    living.getY() + living.getBbHeight() + 0.5,
                    living.getZ(),
                    0, 0, 0,
                    StaggerIndicatorProvider.SPRITE_SET,
                    living
            );
            ACTIVE_INDICATORS.put(entityId, indicator);
            Minecraft.getInstance().particleEngine.add(indicator);
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ACTIVE_INDICATORS.clear();
        lastTrackedLevel = null;
    }
}

