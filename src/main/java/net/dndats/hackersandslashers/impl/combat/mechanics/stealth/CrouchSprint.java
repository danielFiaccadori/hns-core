package net.dndats.hackersandslashers.impl.combat.mechanics.stealth;

import net.minecraft.world.entity.player.Player;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetSneakSprintModifier;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class CrouchSprint {

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        Player player = net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer();

        if (player == null) return;

        boolean isSprinting = net.dndats.hackersandslashers.client.utils.ClientUtils.getOptions().keySprint.isDown();
        boolean isCrouching = net.dndats.hackersandslashers.client.utils.ClientUtils.getOptions().keyShift.isDown();

        boolean isFlying = player.getAbilities().flying;
        boolean isUsingElytra = player.isFallFlying();
        boolean isRiding = player.isPassenger();

        boolean wantsModifier = isSprinting && isCrouching && !isFlying && !isUsingElytra && !isRiding;

        boolean hasModifier = PlayerHelper.hasSneakSprintModifier(player);

        if (wantsModifier != hasModifier) {
            if (wantsModifier) {
                PlayerHelper.addSneakSprintModifier(player);
            } else {
                PlayerHelper.removeSneakSprintModifier(player);
            }

            PacketDistributor.sendToServer(new C2S_PacketSetSneakSprintModifier(wantsModifier));
        }
    }


}
