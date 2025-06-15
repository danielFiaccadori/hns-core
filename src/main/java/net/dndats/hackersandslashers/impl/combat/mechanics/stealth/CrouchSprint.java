package net.dndats.hackersandslashers.impl.combat.mechanics.stealth;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetSneakSprintModifier;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class CrouchSprint {

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null) return;

        boolean isSprinting = mc.options.keySprint.isDown();
        boolean isCrouching = mc.options.keyShift.isDown();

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
