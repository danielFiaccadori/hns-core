package net.dndats.hackersandslashers.impl.combat.mechanics.stealth;

import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetSneakSprintModifier;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

@OnlyIn(Dist.CLIENT)
public class CrouchSprint {

    public static void tick() {
        Player player = ClientUtils.getClientPlayer();

        if (player == null) return;

        boolean isSprinting = ClientUtils.getOptions().keySprint.isDown();
        boolean isCrouching = ClientUtils.getOptions().keyShift.isDown();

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
