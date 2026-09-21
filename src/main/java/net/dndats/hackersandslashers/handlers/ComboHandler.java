package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.RemoteAttackManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ComboHandler {

    @SubscribeEvent
    public static void onInputUpdate(MovementInputUpdateEvent event) {
        Player player = event.getEntity();

        float multiplier = ComboManager.getMovementMultiplier(player);

        if (player instanceof LocalPlayer && !player.isPassenger()) {
            var input = event.getInput();

            if (player.isUsingItem() && net.dndats.hackersandslashers.utils.helper.ItemHelper.isShield(player.getUseItem()) && ComboManager.getState(player).currentMoveId != null) {
                // Remove the 0.2F slowdown that vanilla applies when blocking during an attack
                multiplier *= 5.0f;
            }

            input.leftImpulse *= multiplier;
            input.forwardImpulse *= multiplier;
        }
    }

    @SubscribeEvent
    public static void updateRemoteAttackManager(ClientTickEvent.Post event) {
        RemoteAttackManager.tick();
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof LocalPlayer player) {
            net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState state = ComboManager.getState(player);
            if (state.currentMoveId != null || state.attackSlowdownTicks > 0) {
                net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER);
                net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker.forceStopAttack();
                state.currentMoveId = null;
                state.attackSlowdownTicks = 0;
            }
        }
    }
}
