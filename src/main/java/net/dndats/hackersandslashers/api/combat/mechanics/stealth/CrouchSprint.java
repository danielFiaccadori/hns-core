package net.dndats.hackersandslashers.api.combat.mechanics.stealth;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class CrouchSprint {

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null) return;

        boolean isSprinting = mc.options.keySprint.isDown();
        boolean isCrouching = mc.options.keyShift.isDown();

        if (isSprinting && isCrouching && player.onGround()) {
            double sprintWhileCrouchingSpeed = 1.10;

            player.setDeltaMovement(
                    player.getDeltaMovement().x * sprintWhileCrouchingSpeed,
                    player.getDeltaMovement().y,
                    player.getDeltaMovement().z * sprintWhileCrouchingSpeed
            );
            player.setSprinting(true);
        } else if (!isSprinting) {
            player.setSprinting(false);
        }
    }
}
