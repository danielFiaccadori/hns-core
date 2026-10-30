package net.dndats.hackersandslashers.client.effects.afterimage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import net.dndats.hackersandslashers.client.utils.ArmorTextureHelper;
import net.dndats.hackersandslashers.client.utils.DistortionDirectMeshHelper;
import net.dndats.hackersandslashers.client.utils.DistortionFrameBufferHelper;

import java.util.Iterator;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Manager handling the lifecycle, state tracking, snapshot sampling,
 * and rendering of player afterimages during invulnerability ticks.
 * Strictly decoupled from NeoForge event listeners.
 */
public class AfterimageManager {

    public static final ResourceLocation WHITE_TEXTURE = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/white.png");

    private static final long AFTERIMAGE_LIFETIME_MS = 150L;
    private static final long MIN_SNAPSHOT_INTERVAL_MS = 75L;
    private static final double MIN_SNAPSHOT_DIST_SQR = 0.30D;
    private static final int FULL_BRIGHT_LIGHT = 15728880;

    private static final ConcurrentHashMap<UUID, InvulnTracker> ACTIVE_TRACKERS = new ConcurrentHashMap<>();
    private static final CopyOnWriteArrayList<AfterimageSnapshot> SNAPSHOTS = new CopyOnWriteArrayList<>();

    private static PlayerModel<AbstractClientPlayer> defaultModel;
    private static PlayerModel<AbstractClientPlayer> slimModel;
    private static HumanoidModel<AbstractClientPlayer> innerArmorModel;
    private static HumanoidModel<AbstractClientPlayer> outerArmorModel;
    private static ElytraModel<AbstractClientPlayer> elytraModel;

    private static class InvulnTracker {
        final UUID playerUuid;
        final long expirationTime;
        final int color;
        long lastSnapshotTime;
        Vec3 lastSnapshotPos;

        InvulnTracker(UUID playerUuid, long expirationTime, int color) {
            this.playerUuid = playerUuid;
            this.expirationTime = expirationTime;
            this.color = color;
            this.lastSnapshotTime = 0L;
            this.lastSnapshotPos = null;
        }
    }

    /**
     * Starts tracking invulnerability for the given player to generate afterimages with a specific color.
     *
     * @param player the player performing an action with inv-ticks
     * @param durationTicks the number of ticks invulnerability remains active
     * @param color the RGB tint for the afterimage clones
     */
    public static void trigger(Player player, int durationTicks, int color) {
        if (player == null || durationTicks <= 0) {
            return;
        }

        long now = System.currentTimeMillis();
        long expirationTime = now + (durationTicks * 50L);
        ACTIVE_TRACKERS.put(player.getUUID(), new InvulnTracker(player.getUUID(), expirationTime, color));
    }

    public static void trigger(Player player, int durationTicks) {
        trigger(player, durationTicks, 0xFFFFFF);
    }

    /**
     * Regular client tick method to clean up expired trackers and afterimages.
     */
    public static void tick() {
        long now = System.currentTimeMillis();

        ACTIVE_TRACKERS.entrySet().removeIf(entry -> now >= entry.getValue().expirationTime);
        SNAPSHOTS.removeIf(snapshot -> (now - snapshot.getSpawnTime()) >= snapshot.getLifetimeMs());
    }

    /**
     * Checks if the given player is currently being tracked for afterimage generation.
     *
     * @param player the player to check
     * @return true if actively tracked
     */
    public static boolean isTracking(Player player) {
        if (player == null || (!PlayerHelper.isInvulnerable(player) && !PlayerHelper.isDodging(player))) {
            return false;
        }
        InvulnTracker tracker = ACTIVE_TRACKERS.get(player.getUUID());
        return tracker != null && System.currentTimeMillis() < tracker.expirationTime;
    }

    /**
     * Intercepted from player rendering when the animated pose is freshest.
     *
     * @param player the client player being rendered
     * @param playerRenderer the renderer providing the current animated model
     */
    public static void onPlayerRendered(AbstractClientPlayer player, PlayerRenderer playerRenderer) {
        if (player == null || playerRenderer == null) {
            return;
        }

        if (!PlayerHelper.isInvulnerable(player) && !PlayerHelper.isDodging(player)) {
            ACTIVE_TRACKERS.remove(player.getUUID());
            return;
        }

        InvulnTracker tracker = ACTIVE_TRACKERS.get(player.getUUID());
        if (tracker == null) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now >= tracker.expirationTime) {
            ACTIVE_TRACKERS.remove(player.getUUID());
            return;
        }

        Vec3 currentPos = player.position();
        long elapsedSinceLast = now - tracker.lastSnapshotTime;

        boolean timeThresholdPassed = elapsedSinceLast >= MIN_SNAPSHOT_INTERVAL_MS;
        boolean distanceThresholdPassed = tracker.lastSnapshotPos == null || currentPos.distanceToSqr(tracker.lastSnapshotPos) >= MIN_SNAPSHOT_DIST_SQR;

        if (timeThresholdPassed && distanceThresholdPassed) {
            tracker.lastSnapshotTime = now;
            tracker.lastSnapshotPos = currentPos;

            boolean isSlim = player.getSkin().model() == PlayerSkin.Model.SLIM;
            PlayerModel<AbstractClientPlayer> liveModel = playerRenderer.getModel();

            AfterimageSnapshot snapshot = new AfterimageSnapshot(
                    currentPos,
                    player.yBodyRot,
                    player.getXRot(),
                    player.yHeadRot,
                    player.getSkin().texture(),
                    isSlim,
                    now,
                    AFTERIMAGE_LIFETIME_MS,
                    liveModel,
                    tracker.color,
                    player.getItemBySlot(EquipmentSlot.HEAD).copy(),
                    player.getItemBySlot(EquipmentSlot.CHEST).copy(),
                    player.getItemBySlot(EquipmentSlot.LEGS).copy(),
                    player.getItemBySlot(EquipmentSlot.FEET).copy(),
                    player.getMainHandItem().copy(),
                    player.getOffhandItem().copy(),
                    player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA),
                    player.isModelPartShown(PlayerModelPart.CAPE) && player.getSkin().capeTexture() != null,
                    player.getSkin().capeTexture(),
                    player.getSkin().elytraTexture()
            );

            SNAPSHOTS.add(snapshot);
        }
    }

    /**
     * Renders all active afterimages in world space.
     *
     * @param poseStack the rendering pose stack
     * @param camera the camera containing current viewer position
     * @param partialTick delta time partial tick
     */
    public static void render(PoseStack poseStack, Camera camera, float partialTick) {
        if (SNAPSHOTS.isEmpty()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        if (defaultModel == null || slimModel == null) {
            EntityModelSet modelSet = mc.getEntityModels();
            defaultModel = new PlayerModel<>(modelSet.bakeLayer(ModelLayers.PLAYER), false);
            slimModel = new PlayerModel<>(modelSet.bakeLayer(ModelLayers.PLAYER_SLIM), true);
            innerArmorModel = new HumanoidModel<>(modelSet.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
            outerArmorModel = new HumanoidModel<>(modelSet.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
            elytraModel = new ElytraModel<>(modelSet.bakeLayer(ModelLayers.ELYTRA));
        }

        Vec3 camPos = camera.getPosition();
        long now = System.currentTimeMillis();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        boolean shadersActive = DistortionFrameBufferHelper.isExternalShaderPackActive();

        Iterator<AfterimageSnapshot> iterator = SNAPSHOTS.iterator();
        while (iterator.hasNext()) {
            AfterimageSnapshot snapshot = iterator.next();
            long elapsed = now - snapshot.getSpawnTime();
            if (elapsed >= snapshot.getLifetimeMs()) {
                SNAPSHOTS.remove(snapshot);
                continue;
            }

            float progress = (float) elapsed / (float) snapshot.getLifetimeMs();
            float remaining = 1f - progress;
            float alpha = 0.0625f * (float) Math.pow(remaining, 1.35f);

            int alphaInt = (int) (alpha * 255.0f);
            if (alphaInt <= 0) {
                continue;
            }

            int rgb = snapshot.getColor() & 0x00FFFFFF;
            int packedColor = (alphaInt << 24) | rgb;

            PlayerModel<AbstractClientPlayer> targetModel = snapshot.isSlim() ? slimModel : defaultModel;
            applyPosesToModel(targetModel, snapshot);

            poseStack.pushPose();

            double renderX = snapshot.getPosition().x - camPos.x;
            double renderY = snapshot.getPosition().y - camPos.y;
            double renderZ = snapshot.getPosition().z - camPos.z;
            poseStack.translate(renderX, renderY, renderZ);

            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - snapshot.getYRot()));
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0D, -1.501D, 0.0D);

            // 1. Base body with player skin texture
            VertexConsumer bodyConsumer = getConsumer(bufferSource, snapshot.getSkinTexture(), 1.0f, shadersActive);
            targetModel.renderToBuffer(poseStack, bodyConsumer, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, packedColor);

            // 2. Armor with canonical armor textures
            renderArmor(poseStack, bufferSource, snapshot, targetModel, packedColor, shadersActive);

            // 3. Elytra or Cape
            if (snapshot.isWearingElytra() && elytraModel != null) {
                ResourceLocation elytraTex = snapshot.getElytraTexture() != null
                        ? snapshot.getElytraTexture()
                        : ResourceLocation.withDefaultNamespace("textures/entity/elytra.png");
                VertexConsumer elytraConsumer = getConsumer(bufferSource, elytraTex, 1.0f, shadersActive);
                poseStack.pushPose();
                targetModel.body.translateAndRotate(poseStack);
                poseStack.translate(0.0D, 0.0D, 0.125D);
                elytraModel.renderToBuffer(poseStack, elytraConsumer, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, packedColor);
                poseStack.popPose();
            } else if (snapshot.hasCape() && snapshot.getCapeTexture() != null) {
                VertexConsumer capeConsumer = getConsumer(bufferSource, snapshot.getCapeTexture(), 1.0f, shadersActive);
                poseStack.pushPose();
                targetModel.body.translateAndRotate(poseStack);
                poseStack.translate(0.0D, 0.0D, 0.125D);
                poseStack.mulPose(Axis.XP.rotationDegrees(6.0F));
                renderCape(poseStack, capeConsumer, packedColor);
                poseStack.popPose();
            }

            // 4. Held items (Main hand & Off hand weapons/shields)
            // Routed through custom afterimage glow shader so textures are preserved and discarded when transparent
            MultiBufferSource weaponBufferSource = rt -> {
                VertexConsumer targetConsumer = getConsumer(bufferSource, InventoryMenu.BLOCK_ATLAS, 1.0f, shadersActive);
                return new SilhouetteVertexConsumer(targetConsumer, packedColor);
            };

            if (!snapshot.getMainHandItem().isEmpty()) {
                poseStack.pushPose();
                targetModel.rightArm.translateAndRotate(poseStack);
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
                poseStack.translate(1.0F / 16.0F, 0.125F, -0.625F);
                mc.getItemRenderer().renderStatic(
                        null,
                        snapshot.getMainHandItem(),
                        ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        false,
                        poseStack,
                        weaponBufferSource,
                        mc.level,
                        FULL_BRIGHT_LIGHT,
                        OverlayTexture.NO_OVERLAY,
                        0
                );
                poseStack.popPose();
            }

            if (!snapshot.getOffHandItem().isEmpty()) {
                poseStack.pushPose();
                targetModel.leftArm.translateAndRotate(poseStack);
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
                poseStack.translate(-1.0F / 16.0F, 0.125F, -0.625F);
                mc.getItemRenderer().renderStatic(
                        null,
                        snapshot.getOffHandItem(),
                        ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                        true,
                        poseStack,
                        weaponBufferSource,
                        mc.level,
                        FULL_BRIGHT_LIGHT,
                        OverlayTexture.NO_OVERLAY,
                        0
                );
                poseStack.popPose();
            }

            poseStack.popPose();
        }
    }

    private static VertexConsumer getConsumer(MultiBufferSource.BufferSource bufferSource, ResourceLocation texture, float opacity, boolean shadersActive) {
        if (shadersActive) {
            return DistortionDirectMeshHelper.createAfterimageRecordingConsumer(texture, opacity);
        }
        return bufferSource.getBuffer(ModRenderTypes.getAfterimageGlow(texture));
    }

    private static void renderArmor(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, AfterimageSnapshot snapshot, PlayerModel<AbstractClientPlayer> targetModel, int packedColor, boolean shadersActive) {
        if (innerArmorModel == null || outerArmorModel == null) return;

        // Helmet (Layer 1)
        if (!snapshot.getHeadItem().isEmpty()) {
            ResourceLocation tex = ArmorTextureHelper.getArmorTexture(snapshot.getHeadItem(), false);
            if (tex == null) tex = snapshot.getSkinTexture();
            VertexConsumer c = getConsumer(bufferSource, tex, 1.0f, shadersActive);
            targetModel.copyPropertiesTo(outerArmorModel);
            outerArmorModel.setAllVisible(false);
            outerArmorModel.head.visible = true;
            outerArmorModel.hat.visible = true;
            outerArmorModel.renderToBuffer(poseStack, c, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, packedColor);
        }

        // Chestplate (Layer 1)
        if (!snapshot.getChestItem().isEmpty() && !snapshot.isWearingElytra()) {
            ResourceLocation tex = ArmorTextureHelper.getArmorTexture(snapshot.getChestItem(), false);
            if (tex == null) tex = snapshot.getSkinTexture();
            VertexConsumer c = getConsumer(bufferSource, tex, 1.0f, shadersActive);
            targetModel.copyPropertiesTo(outerArmorModel);
            outerArmorModel.setAllVisible(false);
            outerArmorModel.body.visible = true;
            outerArmorModel.rightArm.visible = true;
            outerArmorModel.leftArm.visible = true;
            outerArmorModel.renderToBuffer(poseStack, c, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, packedColor);
        }

        // Leggings (Layer 2)
        if (!snapshot.getLegsItem().isEmpty()) {
            ResourceLocation tex = ArmorTextureHelper.getArmorTexture(snapshot.getLegsItem(), true);
            if (tex == null) tex = snapshot.getSkinTexture();
            VertexConsumer c = getConsumer(bufferSource, tex, 1.0f, shadersActive);
            targetModel.copyPropertiesTo(innerArmorModel);
            innerArmorModel.setAllVisible(false);
            innerArmorModel.body.visible = true;
            innerArmorModel.rightLeg.visible = true;
            innerArmorModel.leftLeg.visible = true;
            innerArmorModel.renderToBuffer(poseStack, c, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, packedColor);
        }

        // Boots (Layer 1)
        if (!snapshot.getFeetItem().isEmpty()) {
            ResourceLocation tex = ArmorTextureHelper.getArmorTexture(snapshot.getFeetItem(), false);
            if (tex == null) tex = snapshot.getSkinTexture();
            VertexConsumer c = getConsumer(bufferSource, tex, 1.0f, shadersActive);
            targetModel.copyPropertiesTo(outerArmorModel);
            outerArmorModel.setAllVisible(false);
            outerArmorModel.rightLeg.visible = true;
            outerArmorModel.leftLeg.visible = true;
            outerArmorModel.renderToBuffer(poseStack, c, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, packedColor);
        }
    }

    private static void renderCape(PoseStack poseStack, VertexConsumer vertexConsumer, int packedColor) {
        float x0 = -5.0F / 16.0F;
        float x1 = 5.0F / 16.0F;
        float y0 = 0.0F;
        float y1 = 16.0F / 16.0F;
        float z0 = 0.0F;
        Matrix4f mat = poseStack.last().pose();

        vertexConsumer.addVertex(mat, x0, y0, z0).setColor(packedColor).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, 1);
        vertexConsumer.addVertex(mat, x1, y0, z0).setColor(packedColor).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, 1);
        vertexConsumer.addVertex(mat, x1, y1, z0).setColor(packedColor).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, 1);
        vertexConsumer.addVertex(mat, x0, y1, z0).setColor(packedColor).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, 1);

        vertexConsumer.addVertex(mat, x1, y0, z0).setColor(packedColor).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, -1);
        vertexConsumer.addVertex(mat, x0, y0, z0).setColor(packedColor).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, -1);
        vertexConsumer.addVertex(mat, x0, y1, z0).setColor(packedColor).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, -1);
        vertexConsumer.addVertex(mat, x1, y1, z0).setColor(packedColor).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, -1);
    }

    private static void applyPosesToModel(PlayerModel<AbstractClientPlayer> model, AfterimageSnapshot snapshot) {
        model.setAllVisible(true);
        model.young = false;

        // Hide outer skin layers to prevent duplicate shell/film translucency artifacts
        model.hat.visible = false;
        model.jacket.visible = false;
        model.leftSleeve.visible = false;
        model.rightSleeve.visible = false;
        model.leftPants.visible = false;
        model.rightPants.visible = false;

        model.head.loadPose(snapshot.getHeadPose());
        model.body.loadPose(snapshot.getBodyPose());
        model.rightArm.loadPose(snapshot.getRightArmPose());
        model.leftArm.loadPose(snapshot.getLeftArmPose());
        model.rightLeg.loadPose(snapshot.getRightLegPose());
        model.leftLeg.loadPose(snapshot.getLeftLegPose());
    }

    /**
     * Stops tracking invulnerability afterimages for the given player.
     *
     * @param player the player to stop tracking
     */
    public static void stopTracking(Player player) {
        if (player != null) {
            ACTIVE_TRACKERS.remove(player.getUUID());
        }
    }

    /**
     * Clears all active trackers and afterimages (e.g. on dimension change or logout).
     */
    public static void clear() {
        ACTIVE_TRACKERS.clear();
        SNAPSHOTS.clear();
    }
}
