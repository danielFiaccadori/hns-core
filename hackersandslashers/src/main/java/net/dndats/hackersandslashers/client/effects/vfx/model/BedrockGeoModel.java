package net.dndats.hackersandslashers.client.effects.vfx.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Runtime representation of a parsed Blockbench Bedrock geometry subtree prepared for
 * player-attached VFX rendering and optional keyframe animation playback.
 */
public class BedrockGeoModel {

    private final PlayerBoneAnchor anchor;
    private final BedrockBoneNode rootNode;
    private final Map<String, ModelPart> animatedParts;
    private final HierarchicalModel<Entity> animationProxy;
    private final Vector3f scratchVec = new Vector3f();

    public BedrockGeoModel(
            PlayerBoneAnchor anchor,
            BedrockBoneNode rootNode,
            Map<String, ModelPart> animatedParts
    ) {
        this.anchor = anchor;
        this.rootNode = rootNode;
        this.animatedParts = animatedParts;
        this.animationProxy = createAnimationProxy(rootNode.modelPart(), animatedParts);
    }

    private static HierarchicalModel<Entity> createAnimationProxy(ModelPart rootPart, Map<String, ModelPart> parts) {
        return new HierarchicalModel<>() {
            @Override
            public @NotNull ModelPart root() {
                return rootPart;
            }

            @Override
            public @NotNull Optional<ModelPart> getAnyDescendantWithName(@NotNull String name) {
                return Optional.ofNullable(parts.get(name));
            }

            @Override
            public void setupAnim(@NotNull Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
                // No-op: driven externally via KeyframeAnimations
            }
        };
    }

    public PlayerBoneAnchor getAnchor() {
        return anchor;
    }

    public BedrockBoneNode getRootNode() {
        return rootNode;
    }

    public Map<String, ModelPart> getAnimatedParts() {
        return animatedParts;
    }

    /**
     * Resets all bones in this model back to their parsed rest pose before applying animation or rendering.
     */
    public void resetToRestPose() {
        resetRecursive(rootNode);
    }

    private void resetRecursive(BedrockBoneNode node) {
        node.modelPart().loadPose(node.restPose());
        for (BedrockBoneNode child : node.children()) {
            resetRecursive(child);
        }
    }

    /**
     * Evaluates an {@link AnimationDefinition} onto this model's bone hierarchy at the given elapsed milliseconds.
     */
    public void applyAnimation(AnimationDefinition definition, long elapsedMillis, float speed) {
        if (definition == null) {
            return;
        }
        KeyframeAnimations.animate(animationProxy, definition, elapsedMillis, speed, scratchVec);
    }

    /**
     * Renders all cubes in this model subtree into the supplied {@link VertexConsumer}.
     */
    public void render(
            PoseStack poseStack,
            VertexConsumer consumer,
            int packedLight,
            int packedOverlay,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        int r = Math.clamp(Math.round(red * 255.0f), 0, 255);
        int g = Math.clamp(Math.round(green * 255.0f), 0, 255);
        int b = Math.clamp(Math.round(blue * 255.0f), 0, 255);
        int a = Math.clamp(Math.round(alpha * 255.0f), 0, 255);
        renderBoneRecursive(rootNode, poseStack, consumer, packedLight, packedOverlay, r, g, b, a);
    }

    private void renderBoneRecursive(
            BedrockBoneNode node,
            PoseStack poseStack,
            VertexConsumer consumer,
            int packedLight,
            int packedOverlay,
            int r,
            int g,
            int b,
            int a
    ) {
        poseStack.pushPose();
        node.modelPart().translateAndRotate(poseStack);

        if (!node.cubes().isEmpty()) {
            PoseStack.Pose pose = poseStack.last();
            Matrix4f matrix = pose.pose();
            for (BedrockCube cube : node.cubes()) {
                for (BedrockQuad quad : cube.quads()) {
                    emitQuad(quad, pose, matrix, consumer, packedLight, packedOverlay, r, g, b, a);
                }
            }
        }

        for (BedrockBoneNode child : node.children()) {
            renderBoneRecursive(child, poseStack, consumer, packedLight, packedOverlay, r, g, b, a);
        }

        poseStack.popPose();
    }

    private static void emitQuad(
            BedrockQuad quad,
            PoseStack.Pose pose,
            Matrix4f matrix,
            VertexConsumer consumer,
            int packedLight,
            int packedOverlay,
            int r,
            int g,
            int b,
            int a
    ) {
        Vector3f normal = quad.normal();
        Vector3f[] positions = quad.positions();
        float[] us = quad.us();
        float[] vs = quad.vs();

        for (int i = 0; i < 4; i++) {
            Vector3f pos = positions[i];
            consumer.addVertex(matrix, pos.x(), pos.y(), pos.z())
                    .setColor(r, g, b, a)
                    .setUv(us[i], vs[i])
                    .setOverlay(packedOverlay)
                    .setLight(packedLight)
                    .setNormal(pose, normal.x(), normal.y(), normal.z());
        }
    }

    public record BedrockQuad(Vector3f[] positions, float[] us, float[] vs, Vector3f normal) {
    }

    public record BedrockCube(List<BedrockQuad> quads) {
    }

    public record BedrockBoneNode(
            String name,
            ModelPart modelPart,
            PartPose restPose,
            List<BedrockCube> cubes,
            List<BedrockBoneNode> children
    ) {
    }
}

