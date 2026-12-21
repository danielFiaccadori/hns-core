package net.dndats.hackersandslashers.client.gui;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.zigythebird.playeranim.accessors.IAnimatedPlayer;
import com.zigythebird.playeranim.animation.PlayerAnimManager;
import net.dndats.hackersandslashers.client.effects.ModShaders;
import net.dndats.hackersandslashers.client.utils.InventoryRenderFlag;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

public class PlayerDioramaRenderer {

    private static final float BASE_SCALE = 44.0f;
    private static final float FLOOR_TILE_SCALE = 1.6f;
    private static final float FLOOR_YAW_DEG = -28.0f;
    private static final float CAMERA_PITCH_DEG = -16.0f;
    private static final float PLAYER_LOCKED_YAW = 152.0f;
    private static final float PLAYER_LOCKED_PITCH = 6.0f;

    private static final RandomSource MODEL_RANDOM = RandomSource.create(42L);

    private record FloorSample(TextureAtlasSprite sprite, int tintRgb) {
    }

    public static void render(GuiGraphics guiGraphics, int sideX, int sideY, int sideWidth, int sideHeight, Player player) {
        render(guiGraphics, sideX, sideY, sideWidth, sideHeight, player, 0.0f);
    }

    public static void render(GuiGraphics guiGraphics, int sideX, int sideY, int sideWidth, int sideHeight, Player player, float centerYOffset) {
        Minecraft mc = Minecraft.getInstance();
        float centerX = sideX + sideWidth / 2.0f;
        float centerY = sideY + sideHeight / 2.0f + 2.0f + centerYOffset;

        float playerScale = player.getScale();
        float effectiveScale = BASE_SCALE / playerScale;
        Vector3f translate = new Vector3f(0.0f, player.getBbHeight() / 2.0f - 0.08f * playerScale, 0.0f);

        Quaternionf camOrient = new Quaternionf().rotateX((float) Math.toRadians(CAMERA_PITCH_DEG));
        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI).mul(camOrient);

        FloorSample floor = resolveFloorBelow(mc, player);
        renderFloorPatch(guiGraphics, centerX, centerY, effectiveScale, translate, pose, floor);
        renderLockedPlayer(guiGraphics, centerX, centerY, effectiveScale, translate, pose, camOrient, player);
    }

    private static FloorSample resolveFloorBelow(Minecraft mc, Player player) {
        Level level = player.level();
        if (level == null) {
            return null;
        }

        BlockPos belowPos = BlockPos.containing(player.getX(), player.getBoundingBox().minY - 0.05, player.getZ());
        BlockState state = level.getBlockState(belowPos);

        if ((state.isAir() || state.getRenderShape() == RenderShape.INVISIBLE) && player.onGround()) {
            belowPos = player.getBlockPosBelowThatAffectsMyMovement();
            state = level.getBlockState(belowPos);
        }

        if (state.isAir() || state.getRenderShape() == RenderShape.INVISIBLE) {
            return null;
        }

        BakedModel model = mc.getBlockRenderer().getBlockModel(state);
        List<BakedQuad> quads = model.getQuads(state, Direction.UP, MODEL_RANDOM, ModelData.EMPTY, null);
        if (quads.isEmpty()) {
            quads = model.getQuads(state, null, MODEL_RANDOM, ModelData.EMPTY, null);
        }

        BakedQuad primaryQuad = quads.isEmpty() ? null : quads.get(0);
        TextureAtlasSprite sprite = primaryQuad != null
                ? primaryQuad.getSprite()
                : model.getParticleIcon(ModelData.EMPTY);
        if (sprite == null) {
            return null;
        }

        int tint = 0xFFFFFF;
        if (primaryQuad != null && primaryQuad.isTinted()) {
            int rawTint = mc.getBlockColors().getColor(state, level, belowPos, primaryQuad.getTintIndex());
            if (rawTint != -1) {
                tint = rawTint;
            }
        }
        return new FloorSample(sprite, tint);
    }

    private static void renderFloorPatch(GuiGraphics guiGraphics, float x, float y, float scale,
                                         Vector3f translate, Quaternionf pose, FloorSample floor) {
        ShaderInstance shader = ModShaders.getInspectionFloorShader();
        if (shader == null) {
            return;
        }

        guiGraphics.flush();

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x, y, 50.0);
        guiGraphics.pose().scale(scale, scale, -scale);
        guiGraphics.pose().translate(translate.x, translate.y, translate.z);
        guiGraphics.pose().mulPose(pose);
        guiGraphics.pose().mulPose(Axis.YP.rotationDegrees(FLOOR_YAW_DEG));

        Matrix4f matrix = guiGraphics.pose().last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        boolean hasBlock = floor != null;
        Uniform uSprite = shader.getUniform("SpriteUV");
        if (uSprite != null) {
            if (hasBlock) {
                TextureAtlasSprite sp = floor.sprite();
                uSprite.set(sp.getU0(), sp.getV0(), sp.getU1(), sp.getV1());
            } else {
                uSprite.set(0.0f, 0.0f, 1.0f, 1.0f);
            }
        }
        Uniform uScale = shader.getUniform("TileScale");
        if (uScale != null) {
            uScale.set(FLOOR_TILE_SCALE);
        }
        Uniform uHasBlock = shader.getUniform("HasBlock");
        if (uHasBlock != null) {
            uHasBlock.set(hasBlock ? 1.0f : 0.0f);
        }

        float r = hasBlock ? (((floor.tintRgb() >> 16) & 0xFF) / 255.0f) : 1.0f;
        float g = hasBlock ? (((floor.tintRgb() >> 8) & 0xFF) / 255.0f) : 1.0f;
        float b = hasBlock ? ((floor.tintRgb() & 0xFF) / 255.0f) : 1.0f;
        float half = FLOOR_TILE_SCALE * 0.5f;

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(matrix, -half, 0.002f, -half).setUv(0.0f, 0.0f).setColor(r, g, b, 1.0f);
        buffer.addVertex(matrix, -half, 0.002f, half).setUv(0.0f, 1.0f).setColor(r, g, b, 1.0f);
        buffer.addVertex(matrix, half, 0.002f, half).setUv(1.0f, 1.0f).setColor(r, g, b, 1.0f);
        buffer.addVertex(matrix, half, 0.002f, -half).setUv(1.0f, 0.0f).setColor(r, g, b, 1.0f);

        MeshData mesh = buffer.build();
        if (mesh != null) {
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, InventoryMenu.BLOCK_ATLAS);
            BufferUploader.drawWithShader(mesh);
        }

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        guiGraphics.pose().popPose();
    }

    private static void renderLockedPlayer(GuiGraphics guiGraphics, float x, float y, float scale,
                                           Vector3f translate, Quaternionf pose, Quaternionf camOrient, Player player) {
        Minecraft mc = Minecraft.getInstance();
        float partialTick = mc.getTimer().getGameTimeDeltaPartialTick(true);

        float prevBodyRotO = player.yBodyRotO;
        float prevBodyRot = player.yBodyRot;
        float prevYRotO = player.yRotO;
        float prevYRot = player.getYRot();
        float prevXRotO = player.xRotO;
        float prevXRot = player.getXRot();
        float prevHeadRotO = player.yHeadRotO;
        float prevHeadRot = player.yHeadRot;

        player.yBodyRotO = PLAYER_LOCKED_YAW;
        player.yBodyRot = PLAYER_LOCKED_YAW;
        player.yRotO = PLAYER_LOCKED_YAW;
        player.setYRot(PLAYER_LOCKED_YAW);
        player.xRotO = PLAYER_LOCKED_PITCH;
        player.setXRot(PLAYER_LOCKED_PITCH);
        player.yHeadRotO = PLAYER_LOCKED_YAW;
        player.yHeadRot = PLAYER_LOCKED_YAW;

        PlayerAnimManager animManager = (player instanceof IAnimatedPlayer animated)
                ? animated.playerAnimLib$getAnimManager()
                : null;
        float prevUpdateTime = animManager != null ? animManager.getLastUpdateTime() : 0.0f;

        InventoryRenderFlag.isRenderingInventory = true;
        InventoryRenderFlag.isRenderingInspection = true;
        try {
            if (animManager != null) {
                // Force PAL to re-evaluate setupAnim for the diorama pass even if the world pass already ran at this partialTick
                animManager.updatedAt(-1.0f);
            }
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(x, y, 50.0);
            guiGraphics.pose().scale(scale, scale, -scale);
            guiGraphics.pose().translate(translate.x, translate.y, translate.z);
            guiGraphics.pose().mulPose(pose);

            Lighting.setupForEntityInInventory();
            EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
            dispatcher.overrideCameraOrientation(camOrient.conjugate(new Quaternionf()).rotateY((float) Math.PI));
            dispatcher.setRenderShadow(false);

            RenderSystem.runAsFancy(() -> dispatcher.render(
                    player, 0.0, 0.0, 0.0, 0.0F, partialTick,
                    guiGraphics.pose(), guiGraphics.bufferSource(), 15728880
            ));
            guiGraphics.flush();

            dispatcher.setRenderShadow(true);
            guiGraphics.pose().popPose();
            Lighting.setupFor3DItems();
        } finally {
            if (animManager != null) {
                animManager.updatedAt(prevUpdateTime);
            }
            InventoryRenderFlag.isRenderingInspection = false;
            InventoryRenderFlag.isRenderingInventory = false;
            player.yBodyRotO = prevBodyRotO;
            player.yBodyRot = prevBodyRot;
            player.yRotO = prevYRotO;
            player.setYRot(prevYRot);
            player.xRotO = prevXRotO;
            player.setXRot(prevXRot);
            player.yHeadRotO = prevHeadRotO;
            player.yHeadRot = prevHeadRot;
        }
    }
}
