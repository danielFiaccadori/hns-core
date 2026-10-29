package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.RemoteAttackManager;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Event handler responsible for intercepting client-side combat and combo input events.
 */
@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ComboHandler {

    /**
     * Updates movement input impulses during combat actions and attacks.
     *
     * @param event The movement input update event.
     */
    @SubscribeEvent
    public static void onInputUpdate(MovementInputUpdateEvent event) {
        Player player = event.getEntity();

        float multiplier = ComboManager.getMovementMultiplier(player);

        if (player instanceof LocalPlayer && !player.isPassenger()) {
            var input = event.getInput();

            if (player.isUsingItem() && ItemHelper.isShield(player.getUseItem()) && ComboManager.getState(player).currentMoveId != null) {
                multiplier *= 5.0f;
            }

            input.leftImpulse *= multiplier;
            input.forwardImpulse *= multiplier;
        }
    }

    /**
     * Updates remote attack managers on client post tick.
     *
     * @param event The client tick post event.
     */
    @SubscribeEvent
    public static void updateRemoteAttackManager(ClientTickEvent.Post event) {
        RemoteAttackManager.tick();
    }

    /**
     * Intercepts left-click block interactions to prevent block breaking during combat or grappling.
     *
     * @param event The left-click block interaction event.
     */
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof LocalPlayer player) {
            if (ComboManager.handleLeftClickBlock(player)) {
                event.setCanceled(true);
            }
        }
    }

    /**
     * Intercepts jump events on the client to flag that the player jumped from the ground.
     *
     * @param event The living jump event.
     */
    @SubscribeEvent
    public static void onLivingJump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof LocalPlayer player) {
            ComboManager.getState(player).hasJumpedFromGround = true;
        }
    }
}
