package net.dndats.hackersandslashers.api.combat.mechanics.stealth;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.PacketSetSneakSprintModifier;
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
        boolean wantsModifier = isSprinting && isCrouching;

        boolean hasModifier = PlayerHelper.hasSneakSprintModifier(player);

        if (wantsModifier != hasModifier) {
            PacketDistributor.sendToServer(new PacketSetSneakSprintModifier(wantsModifier));
        }
    }

}
