package net.dndats.hackersandslashers.handlers.stealth;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.stealth.StealthPvp;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderHandEvent;


import static net.dndats.hackersandslashers.debug.DebugManager.drawTextureBillboard;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ClientStealthHandler {

    @SubscribeEvent
    public static void updateSenseStatus(ClientTickEvent.Pre event) {
        StealthClientManager.updateActiveSense();
    }

    @SubscribeEvent
    public static void renderShadowForm(RenderPlayerEvent.Pre event) {
        StealthPvp.renderShadowForm(event);
    }

    @SubscribeEvent
    public static void updateShadowFormStatus(ClientTickEvent.Pre event) {
        StealthPvp.updateShadowFormStatus(event);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        // Updates PvP alert level
        StealthPvp.updatePvpAlertLevel();
    }

    @SubscribeEvent
    public static void removeShadowFormTimeout(ClientTickEvent.Pre event) {
        Player observer = Minecraft.getInstance().player;
        if (observer == null) {
            return;
        }

        Set<UUID> timedOutUuids = StealthPvp.getTimeoutsForObserver(observer);
        if (timedOutUuids == null || timedOutUuids.isEmpty()) {
            return;
        }

        Set<UUID> uuidsToRemove = new HashSet<>();

        for (UUID timedOutUuid : new HashSet<>(timedOutUuids)) {
            Player timedOutPlayer = observer.level().getPlayerByUUID(timedOutUuid);

            if (timedOutPlayer == null || !observer.hasLineOfSight(timedOutPlayer)) {
                uuidsToRemove.add(timedOutUuid);
            }
        }

        if (!uuidsToRemove.isEmpty()) {
            for (UUID uuidToRemove : uuidsToRemove) {
                StealthPvp.removeShadowFormTimeout(observer, uuidToRemove);
            }
        }
    }

    @SubscribeEvent
    public static void renderCustomEffects(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            Minecraft mc = Minecraft.getInstance();
            Level level = mc.level;
            if (level == null) return;

            Map<Integer, Integer> effectsToRender = StealthClientManager.getActiveEffects();
            if (effectsToRender.isEmpty()) return;

            PoseStack poseStack = event.getPoseStack();
            MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
            Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();

            poseStack.pushPose();
            poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

            ResourceLocation senseTexture = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/entity/mob_alert.png");

            effectsToRender.forEach((mobId, ticksLeft) -> {
                Entity entity = level.getEntity(mobId);
                if (entity instanceof Mob mob) {

                    poseStack.pushPose();

                    poseStack.translate(mob.getX(), mob.getY() - 0.2 + mob.getBbHeight(), mob.getZ());
                    poseStack.mulPose(mc.gameRenderer.getMainCamera().rotation());
                    float progress = StealthClientManager.getActiveEffects().get(mobId);

                    drawTextureBillboard(poseStack, bufferSource, senseTexture, 1.5f - progress / 20, progress / 10);

                    poseStack.popPose();
                }
            });

            poseStack.popPose();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void forceRenderHandInShadowForm(RenderHandEvent event) {
        Player player = Minecraft.getInstance().player;
        if (player != null && event.isCanceled()) {
            float alpha = StealthClientManager.getShadowFormIntensity(player.getUUID());
            if (alpha > 0.0f && alpha < 1.0f) {
                event.setCanceled(false);
            }
        }
    }

}
