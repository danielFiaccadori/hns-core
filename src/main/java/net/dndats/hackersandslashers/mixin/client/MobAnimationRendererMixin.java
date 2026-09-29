package net.dndats.hackersandslashers.mixin.client;

import net.dndats.hackersandslashers.client.animations.ClientMobAnimationManager;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.Map;
import java.util.HashMap;

@Mixin(LivingEntityRenderer.class)
public abstract class MobAnimationRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {

    @Shadow public abstract M getModel();

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"))
    private void hns$preRenderToBuffer(T entity, float f, float g, com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        net.dndats.hackersandslashers.client.animations.ActiveRenderEntity.set(entity);
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("RETURN"))
    private void hns$postRenderToBuffer(T entity, float f, float g, com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        net.dndats.hackersandslashers.client.animations.ActiveRenderEntity.clear();
    }


    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER)
    )
    private void hns$applyDataDrivenAnimations(T entity, float entityYaw, float partialTicks, com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer) return;

        var attackInfo = ClientMobAnimationManager.getAttackInfo(entity);
        var attackState = attackInfo.state;

        if (attackState.isStarted()) {
            EntityModel<?> model = this.getModel();

            net.minecraft.client.animation.AnimationDefinition animDef = null;
            net.dndats.hackersandslashers.client.animations.MobAnimationConfig.AnimationData animData = null;

            if (attackInfo.animationId != null) {
                // New System
                net.dndats.hackersandslashers.datapacks.models.MoveDefinition moveDef = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.INSTANCE.getMove(attackInfo.animationId);
                if (moveDef != null && moveDef.animation != null) {
                    animDef = net.dndats.hackersandslashers.client.animations.ClientMobAnimationRegistry.INSTANCE.getAnimation(moveDef.animation);
                } else {
                    // It's not a MoveDefinition, just a raw animation ID (like a stance)
                    animDef = net.dndats.hackersandslashers.client.animations.ClientMobAnimationRegistry.INSTANCE.getAnimation(attackInfo.animationId.toString());
                }
            } else {
                // Fallback (old system)
                net.minecraft.resources.ResourceLocation entityId = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
                net.dndats.hackersandslashers.client.animations.MobAnimationConfig config = net.dndats.hackersandslashers.client.animations.ClientMobAnimationRegistry.INSTANCE.getConfig(entityId);
                if (config != null && config.animations.containsKey("attack")) {
                    animData = config.animations.get("attack");
                    animDef = net.dndats.hackersandslashers.client.animations.ClientMobAnimationRegistry.INSTANCE.getFirstAnimation(animData.file);
                }
            }

            if (animDef != null) {
                attackState.updateTime(entity.tickCount + partialTicks, attackInfo.speed);
                long currentMs = attackState.getAccumulatedTime();
                float totalDurationMs = animDef.lengthInSeconds() * 1000f;
                
                if (currentMs >= totalDurationMs) {
                    attackState.stop();
                    return; // Stop rendering the animation and trail
                }

                float fadeWeight = 1.0F;
                long fadeInMs = animData != null ? animData.fadeInMs : 50;
                long fadeOutMs = animData != null ? animData.fadeOutMs : 150;

                if (fadeInMs > 0 && currentMs < fadeInMs) {
                    fadeWeight = currentMs / (float) fadeInMs;
                } else if (fadeOutMs > 0 && currentMs > (totalDurationMs - fadeOutMs)) {
                    float timeInFadeOut = currentMs - (totalDurationMs - fadeOutMs);
                    fadeWeight = 1.0F - (timeInFadeOut / (float) fadeOutMs);
                }
                fadeWeight = net.minecraft.util.Mth.clamp(fadeWeight, 0.0F, 1.0F);
                final float finalFadeWeight = fadeWeight;

                ModelPart proxyRoot;
                HierarchicalModel<?> proxy;

                if (model instanceof HierarchicalModel<?> hm) {
                    Map<String, ModelPart> children = new HashMap<>();
                    if (hm.root() != null) {
                        children.put("actual_model_root", hm.root());
                    }

                    proxyRoot = new ModelPart(Collections.emptyList(), children);
                    proxy = new HierarchicalModel<>() {
                        @Override
                        public ModelPart root() {
                            return proxyRoot;
                        }
                        @Override
                        public void setupAnim(net.minecraft.world.entity.Entity e, float f1, float f2, float f3, float f4, float f5) {}
                    };

                    for (String boneName : animDef.boneAnimations().keySet()) {
                        if (boneName.equals("root")) continue;
                        hm.getAnyDescendantWithName(boneName).ifPresent(part -> {
                            float curXRot = part.xRot, curYRot = part.yRot, curZRot = part.zRot;
                            float curX = part.x, curY = part.y, curZ = part.z;

                            part.resetPose();

                            part.xRot = net.minecraft.util.Mth.lerp(finalFadeWeight, curXRot, part.xRot);
                            part.yRot = net.minecraft.util.Mth.lerp(finalFadeWeight, curYRot, part.yRot);
                            part.zRot = net.minecraft.util.Mth.lerp(finalFadeWeight, curZRot, part.zRot);
                            part.x = net.minecraft.util.Mth.lerp(finalFadeWeight, curX, part.x);
                            part.y = net.minecraft.util.Mth.lerp(finalFadeWeight, curY, part.y);
                            part.z = net.minecraft.util.Mth.lerp(finalFadeWeight, curZ, part.z);
                        });
                    }
                } else {
                    Map<String, ModelPart> proxyParts = new HashMap<>();
                    for (var entry : net.dndats.hackersandslashers.client.animations.ModelPartCache.getModelFields(model.getClass()).entrySet()) {
                        try {
                            ModelPart part = (ModelPart) entry.getValue().get(model);
                            if (part != null) {
                                proxyParts.put(entry.getKey(), part);
                            }
                        } catch (Exception e) {}
                    }

                    for (String boneName : animDef.boneAnimations().keySet()) {
                        if (boneName.equals("root")) continue;
                        ModelPart part = proxyParts.get(boneName.toLowerCase());
                        if (part != null) {
                            float curXRot = part.xRot, curYRot = part.yRot, curZRot = part.zRot;
                            float curX = part.x, curY = part.y, curZ = part.z;

                            part.resetPose();

                            part.xRot = net.minecraft.util.Mth.lerp(finalFadeWeight, curXRot, part.xRot);
                            part.yRot = net.minecraft.util.Mth.lerp(finalFadeWeight, curYRot, part.yRot);
                            part.zRot = net.minecraft.util.Mth.lerp(finalFadeWeight, curZRot, part.zRot);
                            part.x = net.minecraft.util.Mth.lerp(finalFadeWeight, curX, part.x);
                            part.y = net.minecraft.util.Mth.lerp(finalFadeWeight, curY, part.y);
                            part.z = net.minecraft.util.Mth.lerp(finalFadeWeight, curZ, part.z);
                        }
                    }

                    proxyRoot = new ModelPart(Collections.emptyList(), proxyParts);
                    proxy = new HierarchicalModel<>() {
                        @Override
                        public ModelPart root() {
                            return proxyRoot;
                        }
                        @Override
                        public void setupAnim(net.minecraft.world.entity.Entity e, float f1, float f2, float f3, float f4, float f5) {}
                    };
                }

                net.minecraft.client.animation.KeyframeAnimations.animate(
                        proxy,
                        animDef,
                        attackState.getAccumulatedTime(),
                        finalFadeWeight, 
                        new Vector3f()
                );

                if (proxyRoot.x != 0 || proxyRoot.y != 0 || proxyRoot.z != 0) {
                    poseStack.translate(proxyRoot.x / 16.0F, proxyRoot.y / 16.0F, proxyRoot.z / 16.0F);
                }
                if (proxyRoot.zRot != 0.0F) {
                    poseStack.mulPose(com.mojang.math.Axis.ZP.rotation(proxyRoot.zRot));
                }
                if (proxyRoot.yRot != 0.0F) {
                    poseStack.mulPose(com.mojang.math.Axis.YP.rotation(proxyRoot.yRot));
                }
                if (proxyRoot.xRot != 0.0F) {
                    poseStack.mulPose(com.mojang.math.Axis.XP.rotation(proxyRoot.xRot));
                }
            }
        }
    }
}
