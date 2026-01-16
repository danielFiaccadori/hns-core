package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.entity.player.SweepAttackEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ComboHandler {

    @SubscribeEvent
    public static void onInputUpdate(MovementInputUpdateEvent event) {
        Player player = event.getEntity();

        if (player instanceof LocalPlayer && !player.isPassenger()) {

            float multiplier = ComboManager.getMovementMultiplier(player);

            if (multiplier != 1.0f) {
                var input = event.getInput();

                input.leftImpulse *= multiplier;
                input.forwardImpulse *= multiplier;

                // DICA: Se for um BOOST muito alto (> 1.5), talvez você queira forçar
                // o forwardImpulse para 1.0 se o jogador não estiver andando,
                // para criar um efeito de "dash" automático.
                // Mas multiplicar o input atual dá mais controle pro jogador.
            }
        }
    }

}
