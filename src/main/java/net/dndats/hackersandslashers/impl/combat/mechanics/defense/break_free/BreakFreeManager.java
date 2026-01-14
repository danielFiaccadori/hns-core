package net.dndats.hackersandslashers.impl.combat.mechanics.defense.break_free;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketServerBreakFree;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public class BreakFreeManager {

    public static void breakFree(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            if (event.getAction() == 1 && event.getButton() == 0) {
                Player player = mc.player;

                if (player.hasEffect(ModMobEffects.STAGGER) && mc.options.keyUse.isDown()) {
                    float cost = (float) player.getAttributeValue(ModAttributes.MAX_ENERGY) / 2;

                    if (EnergyHelper.tryConsume(player, cost)) {
                        Animator.playBreakFreeAnimation(player);

                        PacketDistributor.sendToServer(new C2S_PacketServerBreakFree());
                    }
                }
            }
        }
    }

}
