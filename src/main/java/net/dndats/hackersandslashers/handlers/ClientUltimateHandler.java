package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketConsumeStyle;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.impl.combat.mechanics.ultimate.UltimateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public class ClientUltimateHandler {

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        if (Minecraft.getInstance().screen == null) {
            handleUltimateInput();
        }
    }

    @SubscribeEvent
    public static void onMouseInput(InputEvent.MouseButton.Pre event) {
        if (Minecraft.getInstance().screen == null) {
            handleUltimateInput();
        }
    }

    private static void handleUltimateInput() {
        while (ModKeybinds.ULTIMATE.consumeClick()) {
            Player player = Minecraft.getInstance().player;
            if (player != null) {
                if (UltimateManager.getStylePoints(player) >= 100) {
                    PacketDistributor.sendToServer(new C2S_PacketConsumeStyle());
                }
            }
        }
    }
}
