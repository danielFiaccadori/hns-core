package net.dndats.hackersandslashers.impl.combat.mechanics.defense.break_free;

import net.minecraft.world.entity.player.Player;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketServerBreakFree;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts;

public class BreakFreeManager {

    public static void tryBreakFree(Player player) {
        Minecraft mc = Minecraft.getInstance();

        if (mc.options.keyUse.isDown()) {

            float cost = EnergyCosts.BREAK_FREE;

            if (EnergyHelper.tryConsume(player, cost)) {
                Animator.playBreakFreeAnimation(player);
                PacketDistributor.sendToServer(new C2S_PacketServerBreakFree());
            }
        }
    }

}
