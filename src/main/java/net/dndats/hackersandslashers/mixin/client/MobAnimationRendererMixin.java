package net.dndats.hackersandslashers.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.dndats.hackersandslashers.client.animations.ActiveRenderEntity;
import net.dndats.hackersandslashers.client.animations.ClientMobAnimationManager;
import net.dndats.hackersandslashers.client.animations.ClientMobAnimationRegistry;
import net.dndats.hackersandslashers.client.animations.MobAnimationConfig;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.dndats.hackersandslashers.client.animations.ModelPartCache;
import net.dndats.hackersandslashers.utils.helper.RootMotionHelper;

@Mixin(LivingEntityRenderer.class)
public abstract class MobAnimationRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {

    @Shadow
    public abstract M getModel();

    /**
     * Captures the currently rendering entity at the start of LivingEntityRenderer.render.
     */
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"))
    private void hns$preRenderToBuffer(T entity, float f, float g, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        ActiveRenderEntity.set(entity);
    }

    /**
     * Clears the active rendering entity reference at the end of LivingEntityRenderer.render.
     */
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("RETURN"))
    private void hns$postRenderToBuffer(T entity, float f, float g, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        ActiveRenderEntity.clear();
    }

    /**
     * Applies data-driven mob animations and root_motion pitch/roll transforms after vanilla model setup.
     */
    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER)
    )
    private void hns$applyDataDrivenAnimations(T entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer) return;

        var attackInfo = ClientMobAnimationManager.getAttackInfo(entity);
        var attackState = attackInfo.state;

        if (attackState.isStarted()) {
            EntityModel<?> model = this.getModel();

            AnimationDefinition animDef = null;
            MobAnimationConfig.AnimationData animData = null;

            if (attackInfo.animationId != null) {
                // New System
                MoveDefinition moveDef = MoveDefinitionLoader.INSTANCE.getMove(attackInfo.animationId);
                if (moveDef != null && moveDef.animation != null) {
                    animDef = ClientMobAnimationRegistry.INSTANCE.getAnimation(moveDef.animation);
                } else {
                    // It's not a MoveDefinition, just a raw animation ID (like a stance)
                    animDef = ClientMobAnimationRegistry.INSTANCE.getAnimation(attackInfo.animationId.toString());
                }
            } else {
                // Fallback (old system)
                ResourceLocation entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
                MobAnimationConfig config = ClientMobAnimationRegistry.INSTANCE.getConfig(entityId);
                if (config != null && config.animations.containsKey("attack")) {
                    animData = config.animations.get("attack");
                    animDef = ClientMobAnimationRegistry.INSTANCE.getFirstAnimation(animData.file);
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
                fadeWeight = Mth.clamp(fadeWeight, 0.0F, 1.0F);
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
                        public Optional<ModelPart> getAnyDescendantWithName(String name) {
                            if (RootMotionHelper.ROOT_MOTION_BONE.equals(name)) {
                                return Optional.of(proxyRoot);
                            }
                            return super.getAnyDescendantWithName(name);
                        }

                        @Override
                        public void setupAnim(Entity e, float f1, float f2, float f3, float f4, float f5) {
                        }
                    };

                    for (String boneName : animDef.boneAnimations().keySet()) {
                        if (boneName.equals(RootMotionHelper.ROOT_MOTION_BONE)) continue;
                        hm.getAnyDescendantWithName(boneName).ifPresent(part -> {
                            float curXRot = part.xRot, curYRot = part.yRot, curZRot = part.zRot;
                            float curX = part.x, curY = part.y, curZ = part.z;

                            part.resetPose();

                            part.xRot = Mth.lerp(finalFadeWeight, curXRot, part.xRot);
                            part.yRot = Mth.lerp(finalFadeWeight, curYRot, part.yRot);
                            part.zRot = Mth.lerp(finalFadeWeight, curZRot, part.zRot);
                            part.x = Mth.lerp(finalFadeWeight, curX, part.x);
                            part.y = Mth.lerp(finalFadeWeight, curY, part.y);
                            part.z = Mth.lerp(finalFadeWeight, curZ, part.z);
                        });
                    }
                } else {
                    Map<String, ModelPart> proxyParts = new HashMap<>();
                    for (var entry : ModelPartCache.getModelFields(model.getClass()).entrySet()) {
                        try {
                            ModelPart part = (ModelPart) entry.getValue().get(model);
                            if (part != null) {
                                proxyParts.put(entry.getKey(), part);
                            }
                        } catch (Exception e) {
                        }
                    }

                    for (String boneName : animDef.boneAnimations().keySet()) {
                        if (boneName.equals(RootMotionHelper.ROOT_MOTION_BONE)) continue;
                        ModelPart part = proxyParts.get(boneName.toLowerCase());
                        if (part != null) {
                            float curXRot = part.xRot, curYRot = part.yRot, curZRot = part.zRot;
                            float curX = part.x, curY = part.y, curZ = part.z;

                            part.resetPose();

                            part.xRot = Mth.lerp(finalFadeWeight, curXRot, part.xRot);
                            part.yRot = Mth.lerp(finalFadeWeight, curYRot, part.yRot);
                            part.zRot = Mth.lerp(finalFadeWeight, curZRot, part.zRot);
                            part.x = Mth.lerp(finalFadeWeight, curX, part.x);
                            part.y = Mth.lerp(finalFadeWeight, curY, part.y);
                            part.z = Mth.lerp(finalFadeWeight, curZ, part.z);
                        }
                    }

                    proxyRoot = new ModelPart(Collections.emptyList(), proxyParts);
                    proxy = new HierarchicalModel<>() {
                        @Override
                        public ModelPart root() {
                            return proxyRoot;
                        }

                        @Override
                        public Optional<ModelPart> getAnyDescendantWithName(String name) {
                            if (RootMotionHelper.ROOT_MOTION_BONE.equals(name)) {
                                return Optional.of(proxyRoot);
                            }
                            return super.getAnyDescendantWithName(name);
                        }

                        @Override
                        public void setupAnim(Entity e, float f1, float f2, float f3, float f4, float f5) {
                        }
                    };
                }

                KeyframeAnimations.animate(
                        proxy,
                        animDef,
                        attackState.getAccumulatedTime(),
                        finalFadeWeight,
                        new Vector3f()
                );

                if (proxyRoot.zRot != 0.0F) {
                    poseStack.mulPose(Axis.ZP.rotation(proxyRoot.zRot));
                }
                if (proxyRoot.xRot != 0.0F) {
                    poseStack.mulPose(Axis.XP.rotation(proxyRoot.xRot));
                }
            }
        }

    }
}
