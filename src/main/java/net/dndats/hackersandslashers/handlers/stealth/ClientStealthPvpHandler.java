package net.dndats.hackersandslashers.handlers.stealth;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.stealth.StealthPvp;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.event.entity.living.EffectParticleModificationEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ClientStealthPvpHandler {

    @SubscribeEvent
    public static void renderShadowForm(RenderPlayerEvent.Pre event) {
        StealthPvp.renderShadowForm(event);
    }

    @SubscribeEvent
    public static void updateShadowFormStatus(ClientTickEvent.Pre event) {
        StealthPvp.updateShadowFormStatus(event);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        // Updates PvP alert level
        StealthPvp.updatePvpAlertLevel();
    }

    @SubscribeEvent
    public static void removeShadowFormTimeout(ClientTickEvent.Pre event) {
        Player observer = Minecraft.getInstance().player;
        if (observer == null) {
            return;
        }

        Set<UUID> timedOutUuids = StealthPvp.getTimeoutsForObserver(observer);
        if (timedOutUuids == null || timedOutUuids.isEmpty()) {
            return;
        }

        Set<UUID> uuidsToRemove = new HashSet<>();

        for (UUID timedOutUuid : new HashSet<>(timedOutUuids)) {
            Player timedOutPlayer = observer.level().getPlayerByUUID(timedOutUuid);

            if (timedOutPlayer == null || !observer.hasLineOfSight(timedOutPlayer)) {
                uuidsToRemove.add(timedOutUuid);
            }
        }

        if (!uuidsToRemove.isEmpty()) {
            for (UUID uuidToRemove : uuidsToRemove) {
                StealthPvp.removeShadowFormTimeout(observer, uuidToRemove);
            }
        }
    }

}
