package net.dndats.hackersandslashers.client.viewport;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.stealth.StealthPvp;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@OnlyIn(Dist.CLIENT)
public class StealthClientManager {

    private static final ConcurrentHashMap<UUID, Float> shadowFormIntensity = new ConcurrentHashMap<>();
    private static final Map<Integer, Integer> activeSenseEffect = new ConcurrentHashMap<>();

    private static double currentAnimatedValue = 0.0;
    private static double targetPveValue = 0.0;
    private static double targetPvpValue = 0.0;

    private static class MobStealthUIState {
        int lastWhiteBolts = 0;
        int lastRedBolts = 0;
        long[] animStart = new long[3];
        float currentAlpha = 0.0f;
        long maxAlertStartTime = 0;
        boolean combatFadeOut = false;

        long lastGrowthTime = 0;
        double lastSightLevel = 0;
        long lastSeenTime = 0;
        boolean wasSearching = false;

        float[] stingScale = {0.8f, 0.8f, 0.8f};
        long[] rippleStart = new long[3];
    }

    private static final Map<Integer, MobStealthUIState> UI_STATES = new ConcurrentHashMap<>();

    public static Map<Integer, MobStealthUIState> getUiStates() {
        return UI_STATES;
    }

    public static float getStingAlpha(int entityId) {
        StealthClientManager.MobStealthUIState state = getUiStates().get(entityId);
        return state != null ? state.currentAlpha : 0.0f;
    }

    // Manages active sense effect

    public static void addEffect(int entityId, int durationTicks) {
        activeSenseEffect.put(entityId, durationTicks);
    }

    public static void updateActiveSense() {
        if (activeSenseEffect.isEmpty()) {
            return;
        }
        activeSenseEffect.replaceAll((entityId, ticksLeft) -> ticksLeft - 1);
        activeSenseEffect.entrySet().removeIf(entry -> entry.getValue() <= 0);
    }

    public static Map<Integer, Integer> getActiveEffects() {
        return activeSenseEffect;
    }

    // Manages shadow form

    public static float getShadowFormIntensity(UUID uuid) {
        return shadowFormIntensity.getOrDefault(uuid, 1.0f);
    }

    public static void updateShadowFormIntensity(UUID uuid, float newValue) {
        shadowFormIntensity.put(uuid, newValue);
    }

    public static void clearId(UUID uuid) {
        shadowFormIntensity.remove(uuid);
    }

    // Manages stealth'o meter (with easing)

    public static void setTargetPveVisibility(double newTarget) {
        targetPveValue = newTarget;
    }

    public static void setTargetPvpVisibility(double newTarget) {
        targetPvpValue = newTarget;
    }

    public static void updateAnimation() {
        final double SMOOTHING_FACTOR = 0.1;
        double finalTarget = Math.max(targetPveValue, targetPvpValue);
        currentAnimatedValue += (finalTarget - currentAnimatedValue) * SMOOTHING_FACTOR;
    }

    public static double getCurrentAnimatedValue() {
        return currentAnimatedValue;
    }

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

    public static void renderCustomEffects(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            Minecraft mc = Minecraft.getInstance();
            Level level = mc.level;
            Player localPlayer = mc.player;
            if (level == null || localPlayer == null)
                return;

            PoseStack poseStack = event.getPoseStack();
            MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
            Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();

            poseStack.pushPose();
            poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

            ResourceLocation stingTexture = ResourceLocation.fromNamespaceAndPath("hackersandslashers",
                    "textures/entity/aggro_sting.png");
            ResourceLocation stingEmptyTexture = ResourceLocation.fromNamespaceAndPath("hackersandslashers",
                    "textures/entity/aggro_sting_empty.png");

            level.getEntitiesOfClass(Mob.class, localPlayer.getBoundingBox().inflate(64)).forEach(mob -> {
                if (mob.isAlive()) {
                    var data = mob.getData(ModDataAttachments.MOB_DATA);
                    double sightLevel = data.getAlertForPlayer(localPlayer);

                    if (sightLevel > 0 || getUiStates().containsKey(mob.getId())) {
                        MobStealthUIState state = getUiStates().computeIfAbsent(mob.getId(), k -> new MobStealthUIState());

                        int whiteBolts = 0;
                        int grayBolts = 0;
                        int redBolts = 0;

                        java.util.List<Integer> targetIds = net.dndats.hackersandslashers.debug.DebugManager.getTargetsForMob(mob.getId());
                        boolean isTargetingMe = !targetIds.isEmpty() && targetIds.contains(localPlayer.getId());

                        if (isTargetingMe) {
                            redBolts = 3;
                        } else if (sightLevel > 60) {
                            whiteBolts = 3;
                        } else if (sightLevel > 20) {
                            whiteBolts = 2;
                            grayBolts = 1;
                        } else if (sightLevel > 0) {
                            whiteBolts = 1;
                            grayBolts = 2;
                        } else {
                            grayBolts = 3;
                        }

                        long currentTime = System.currentTimeMillis();
                        if (whiteBolts > state.lastWhiteBolts) {
                            for (int i = state.lastWhiteBolts; i < whiteBolts && i < 3; i++) {
                                state.animStart[i] = currentTime;
                            }
                        }
                        if (whiteBolts == 3 && state.lastWhiteBolts < 3) {
                            state.maxAlertStartTime = currentTime;
                        }
                        if (redBolts == 3 && state.lastRedBolts < 3) {
                            for (int i = 0; i < 3; i++) {
                                if (i >= state.lastWhiteBolts) {
                                    state.animStart[i] = currentTime;
                                }
                                state.rippleStart[i] = currentTime;
                            }
                            state.maxAlertStartTime = currentTime;
                        }
                        state.lastWhiteBolts = whiteBolts;
                        state.lastRedBolts = redBolts;

                        double visionRange = DatapackHelper.getMobVisionRange(mob);
                        double hearingRange = DatapackHelper.getMobListeningRange(mob);
                        double maxRange = Math.max(visionRange, hearingRange) + 2.0;
                        boolean inRange = localPlayer.distanceToSqr(mob) <= (maxRange * maxRange);

                        boolean isHostile = mob instanceof net.minecraft.world.entity.monster.Enemy;

                        if (mc.crosshairPickEntity == mob) {
                            state.lastSeenTime = currentTime;
                        }
                        boolean recentlySeen = (currentTime - state.lastSeenTime) < 2000;

                        if (sightLevel > state.lastSightLevel) {
                            state.lastGrowthTime = currentTime;
                        }
                        if (sightLevel >= 40) {
                            state.wasSearching = true;
                        }
                        if (sightLevel <= 0) {
                            state.wasSearching = false;
                        }

                        boolean shouldRender = false;

                        if (!isHostile) {
                            if (localPlayer.isCrouching() && recentlySeen) {
                                shouldRender = true;
                            }
                        } else {
                            boolean growingRecently = (currentTime - state.lastGrowthTime) < 1000;
                            if (redBolts > 0 || state.wasSearching || growingRecently || recentlySeen) {
                                shouldRender = true;
                            }
                        }

                        state.lastSightLevel = sightLevel;

                        float targetAlpha = 0.0f;
                        if (shouldRender && sightLevel > 0 && inRange) {
                            targetAlpha = 0.75f;

                            state.combatFadeOut = (redBolts == 3 || whiteBolts == 3) && (currentTime - state.maxAlertStartTime > 3000);

                            if (state.combatFadeOut) {
                                targetAlpha = 0.0f;
                            }
                        }

                        state.currentAlpha = net.minecraft.util.Mth.lerp(0.1f, state.currentAlpha, targetAlpha);

                        if (state.currentAlpha < 0.01f) {
                            if (!state.combatFadeOut) {
                                state.lastWhiteBolts = 0;
                                state.lastRedBolts = 0;
                            }
                            if (sightLevel <= 0) {
                                getUiStates().remove(mob.getId());
                            }
                            return;
                        }

                        poseStack.pushPose();

                        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
                        double lerpX = net.minecraft.util.Mth.lerp(pt, mob.xo, mob.getX());
                        double lerpY = net.minecraft.util.Mth.lerp(pt, mob.yo, mob.getY());
                        double lerpZ = net.minecraft.util.Mth.lerp(pt, mob.zo, mob.getZ());

                        poseStack.translate(lerpX, lerpY + mob.getBbHeight() - 0.2, lerpZ);
                        poseStack.mulPose(mc.gameRenderer.getMainCamera().rotation());

                        float size = 0.5f;

                        // Update sting scaling for active/inactive transitions
                        for (int i = 0; i < 3; i++) {
                            boolean isGray = i >= redBolts + whiteBolts;
                            state.stingScale[i] = net.minecraft.util.Mth.lerp(0.15f, state.stingScale[i], isGray ? 0.7f : 1.0f);
                        }

                        // Draw right side
                        for (int i = 0; i < 3; i++) {
                            float r = 0, g = 0, b = 0;
                            boolean shouldDraw = false;

                            if (i < redBolts) {
                                r = 1.0f;
                                g = 0f;
                                b = 0f;
                                shouldDraw = true;
                            } else if (i < redBolts + whiteBolts) {
                                r = 1.0f;
                                g = 1.0f;
                                b = 1.0f;
                                shouldDraw = true;
                            } else if (i < redBolts + whiteBolts + grayBolts) {
                                r = 0.65f;
                                g = 0.65f;
                                b = 0.65f;
                                shouldDraw = true;
                            }

                            if (shouldDraw) {
                                float angleDeg = 75f - (i * 25f);
                                float angleRad = (float) Math.toRadians(angleDeg);
                                float rDist = 0.8f;
                                float currentSize = size * (1.0f - (i * 0.15f)) * state.stingScale[i];
                                float stingAlpha = 1.0f;

                                long timeSincePop = currentTime - state.animStart[i];
                                if (timeSincePop < 250) {
                                    float progress = timeSincePop / 250.0f;

                                    // Fade in
                                    stingAlpha = progress;

                                    // Slide de fora para dentro (começa mais longe e vai até 0.8)
                                    rDist = 0.8f + (0.5f * (1.0f - progress));

                                    // Pop scale (levemente reduzido)
                                    float popScale = 1.0f + (float) Math.sin(progress * Math.PI) * 0.3f;
                                    currentSize *= popScale;
                                }

                                float posX = (float) (rDist * Math.sin(angleRad));
                                float posY = (float) (rDist * Math.cos(angleRad));

                                poseStack.pushPose();
                                poseStack.translate(posX, posY, 0);
                                poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-angleDeg));

                                boolean mirrorX = (i == 0);
                                boolean isGray = i >= redBolts + whiteBolts;
                                ResourceLocation tex = isGray ? stingEmptyTexture : stingTexture;

                                // Efeito de Ripple (Echo Pulse) para stings vermelhas
                                long timeSinceRipple = currentTime - state.rippleStart[i];
                                if (i < redBolts && timeSinceRipple < 1500) {
                                    float rippleDuration = 500.0f;
                                    float rippleProgress = (timeSinceRipple % rippleDuration) / rippleDuration;

                                    float rippleSize = currentSize * (1.0f + rippleProgress * 0.9f);
                                    float rippleAlpha = (1.0f - rippleProgress);

                                    poseStack.pushPose();
                                    poseStack.translate(0, 0, -0.01f);
                                    drawColoredBillboard(poseStack, bufferSource, tex, rippleSize, r, g, b, state.currentAlpha * stingAlpha * rippleAlpha, mirrorX);
                                    poseStack.popPose();
                                }

                                drawColoredBillboard(poseStack, bufferSource, tex, currentSize, r, g, b, state.currentAlpha * stingAlpha, mirrorX);
                                poseStack.popPose();
                            }
                        }

                        // Draw left side (mirrored)
                        for (int i = 0; i < 3; i++) {
                            float r = 0, g = 0, b = 0;
                            boolean shouldDraw = false;

                            if (i < redBolts) {
                                r = 1.0f;
                                g = 0.0f;
                                b = 0.0f;
                                shouldDraw = true;
                            } else if (i < redBolts + whiteBolts) {
                                r = 1.0f;
                                g = 1.0f;
                                b = 1.0f;
                                shouldDraw = true;
                            } else if (i < redBolts + whiteBolts + grayBolts) {
                                r = 0.65f;
                                g = 0.65f;
                                b = 0.65f;
                                shouldDraw = true;
                            }

                            if (shouldDraw) {
                                float angleDeg = 75f - (i * 25f);
                                float angleRad = (float) Math.toRadians(angleDeg);
                                float rDist = 0.8f;
                                float currentSize = size * (1.0f - (i * 0.15f)) * state.stingScale[i];
                                float stingAlpha = 1.0f;

                                long timeSincePop = currentTime - state.animStart[i];
                                if (timeSincePop < 250) {
                                    float progress = timeSincePop / 250.0f;

                                    // Fade in
                                    stingAlpha = progress;

                                    // Slide de fora para dentro (começa mais longe e vai até 0.8)
                                    rDist = 0.8f + (0.5f * (1.0f - progress));

                                    // Pop scale (levemente reduzido)
                                    float popScale = 1.0f + (float) Math.sin(progress * Math.PI) * 0.3f;
                                    currentSize *= popScale;
                                }

                                float posX = (float) (rDist * Math.sin(angleRad));
                                float posY = (float) (rDist * Math.cos(angleRad));

                                poseStack.pushPose();
                                poseStack.translate(-posX, posY, 0);
                                poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(angleDeg));

                                // Inverte a orientação horizontal se for o raio inferior (i == 0). O padrão aqui é true.
                                boolean mirrorX = (i != 0);
                                boolean isGray = i >= redBolts + whiteBolts;
                                ResourceLocation tex = isGray ? stingEmptyTexture : stingTexture;

                                // Efeito de Ripple (Echo Pulse) para stings vermelhas
                                long timeSinceRipple = currentTime - state.rippleStart[i];
                                if (i < redBolts && timeSinceRipple < 1500) {
                                    float rippleDuration = 500.0f;
                                    float rippleProgress = (timeSinceRipple % rippleDuration) / rippleDuration;

                                    float rippleSize = currentSize * (1.0f + rippleProgress * 0.9f);
                                    float rippleAlpha = (1.0f - rippleProgress);

                                    poseStack.pushPose();
                                    poseStack.translate(0, 0, -0.01f);
                                    drawColoredBillboard(poseStack, bufferSource, tex, rippleSize, r, g, b, state.currentAlpha * stingAlpha * rippleAlpha, mirrorX);
                                    poseStack.popPose();
                                }

                                drawColoredBillboard(poseStack, bufferSource, tex, currentSize, r, g, b, state.currentAlpha * stingAlpha, mirrorX);
                                poseStack.popPose();
                            }
                        }

                        poseStack.popPose();
                    }
                }
            });

            poseStack.popPose();
        }
    }

    private static void drawColoredBillboard(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource,
                                             ResourceLocation texturePath, float size, float r, float g, float b, float alpha, boolean mirrorX) {
        VertexConsumer buffer = bufferSource
                .getBuffer(RenderType.entityTranslucent(texturePath));
        Matrix4f matrix = poseStack.last().pose();

        float halfSize = size / 2.0f;
        int packedLight = LightTexture.FULL_BRIGHT;

        float u0 = mirrorX ? 1 : 0;
        float u1 = mirrorX ? 0 : 1;

        buffer.addVertex(matrix, -halfSize, halfSize, 0)
                .setColor(r, g, b, alpha)
                .setUv(u0, 1)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(0, 1, 0);

        buffer.addVertex(matrix, -halfSize, -halfSize, 0)
                .setColor(r, g, b, alpha)
                .setUv(u0, 0)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(0, 1, 0);

        buffer.addVertex(matrix, halfSize, -halfSize, 0)
                .setColor(r, g, b, alpha)
                .setUv(u1, 0)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(0, 1, 0);

        buffer.addVertex(matrix, halfSize, halfSize, 0)
                .setColor(r, g, b, alpha)
                .setUv(u1, 1)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(0, 1, 0);
    }

}
