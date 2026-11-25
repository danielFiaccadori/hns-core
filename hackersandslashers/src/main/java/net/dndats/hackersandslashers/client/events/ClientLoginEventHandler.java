package net.dndats.hackersandslashers.client.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ClientLoginEventHandler {

    @SubscribeEvent
    public static void onClientLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        String version = ModList.get().getModContainerById(HackersAndSlashers.MODID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("");
        String greetings = ModList.get().getModContainerById(HackersAndSlashers.MODID)
                .map(container -> (String) container.getModInfo().getModProperties().get("snapshot_greetings"))
                .orElse("This is an experimental patch and should not be distributed!");

        if (version.contains("SNAPSHOT")) {
            if (event.getPlayer() != null) {
                event.getPlayer().sendSystemMessage(Component.literal(greetings).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            }
            
            Minecraft mc = Minecraft.getInstance();
            mc.gui.setTimes(10, 70, 20);
            mc.gui.setTitle(Component.literal("Hackers 'n Slashers " + version).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            mc.gui.setSubtitle(Component.literal(greetings).withStyle(ChatFormatting.RED));
        }
    }
}
