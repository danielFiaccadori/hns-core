package net.dndats.hackersandslashers.handlers.movement;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.RollVfxManager;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.impl.combat.mechanics.movement.dodge.CombatDodgeManager;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class CombatDodgeHandler {

    @SubscribeEvent
    public static void handleDodgeBehavior(LivingIncomingDamageEvent event) {
        try {
            CombatDodgeManager.dodgeBehavior(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
    public static class Client {

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Pre event) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null) return;

            CombatDodgeManager.tickClientPre(
                    player,
                    mc.options.keyJump.isDown(),
                    ModKeybinds.ROLL.consumeClick()
            );
        }

        @SubscribeEvent
        public static void onClientTickPost(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null) return;

            CombatDodgeManager.tickClientPost(player, mc.options.keyJump.isDown());
        }

        @SubscribeEvent
        public static void onMovementInput(MovementInputUpdateEvent event) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) return;

            CombatDodgeManager.handleMovementInput(player, event.getInput(), ModKeybinds.ROLL.isDown());
        }

        @SubscribeEvent
        public static void onRenderLevel(RenderLevelStageEvent event) {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;

            RollVfxManager.render(
                    event.getPoseStack(),
                    mc.renderBuffers().bufferSource(),
                    event.getCamera(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(true)
            );
        }
    }
}
