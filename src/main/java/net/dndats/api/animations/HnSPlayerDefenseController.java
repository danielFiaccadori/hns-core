package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.AdjustmentModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import com.zigythebird.playeranimcore.math.Vec3f;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;


public class HnSPlayerDefenseController extends PlayerAnimationController {

    public final DynamicAttackSpeedModifier speedModifier;
    public final MirrorModifier mirrorModifier;
    public ResourceLocation currentAnim = null;
    public boolean isCancelling = false;
    public int fadeOutTicks = 0;

    public HnSPlayerDefenseController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> {
            if (!controller.isActive()) return PlayState.STOP;
            return PlayState.CONTINUE;
        });
        AdjustmentModifier adjustmentModifier = new AdjustmentModifier((partName) -> {
            if (this.isCancelling) return Optional.of(new AdjustmentModifier.PartModifier(
                    new com.zigythebird.playeranimcore.math.Vec3f(0, 0, 0),
                    com.zigythebird.playeranimcore.math.Vec3f.ZERO,
                    com.zigythebird.playeranimcore.math.Vec3f.ZERO
            ));
            
            float rotX = 0;
            float rotY = 0;
            float rotZ = 0;

            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            float pitch = player.getViewXRot(partialTicks);
            float pitchRad = (float) Math.toRadians(pitch);

            float bodyFactor = 0.5F;
            float torsoFactor = 0.2F;

            float totalSpineBend = (pitchRad * bodyFactor) + (pitchRad * torsoFactor);

            switch (partName) {
                case "body" -> {
                    rotX = pitchRad * bodyFactor;
                }

                case "torso" -> {
                    rotX = pitchRad * torsoFactor;
                }

                case "right_arm" -> {
                    rotX = pitchRad - totalSpineBend;
                    rotY = 0;
                    rotZ = 0;
                }

                case "left_arm" -> {
                    rotX = pitchRad - totalSpineBend;
                }

                case "right_leg", "left_leg" -> {
                    if (player.isPassenger()) {
                        return Optional.empty();
                    }

                    if (pitch > 0) {
                        rotX = -pitchRad * 0.30F;
                    }
                }

                default -> {
                    return Optional.empty();
                }
            }

            return Optional.of(new AdjustmentModifier.PartModifier(
                    new Vec3f(rotX, rotY, rotZ),
                    new Vec3f(0, 0, 0),
                    new Vec3f(0, 0, 0)
            ));
        });

        this.addModifierBefore(adjustmentModifier);

        this.speedModifier = new DynamicAttackSpeedModifier(1.0F);
        this.mirrorModifier = new MirrorModifier();

        this.mirrorModifier.enabled = false;

        this.addModifierLast(this.speedModifier);
        this.addModifierBefore(this.mirrorModifier);

        this.addModifierLast(new BodyAlignmentModifier(this, player));
        this.addModifierLast(new RidingLegBlocker(player));
        this.addModifierLast(new AnimationSoundModifier(() -> this.currentAnim, () -> this.speedModifier.getDynamicSpeed()));
    }

    public static class BodyAlignmentModifier extends AbstractModifier {
        private final HnSPlayerDefenseController controller;
        private final AbstractClientPlayer player;

        public BodyAlignmentModifier(HnSPlayerDefenseController controller, AbstractClientPlayer player) {
            this.controller = controller;
            this.player = player;
        }

        @Override
        public void setupAnim(com.zigythebird.playeranimcore.animation.AnimationData state) {
            super.setupAnim(state);
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);

            if (controller.isCancelling) return bone;

            boolean isCombatMode = ItemHelper.isHoldingParryItem(player) && !player.isPassenger();
            if (!isCombatMode) return bone;

            float globalTickDelta = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);

            float bodyYaw = Mth.rotLerp(globalTickDelta, player.yBodyRotO, player.yBodyRot);
            float headYaw = player.getViewYRot(globalTickDelta);
            float headPitch = player.getViewXRot(globalTickDelta);

            float yawDiff = Mth.wrapDegrees(headYaw - bodyYaw);
            float yawDiffRad = (float) Math.toRadians(yawDiff);

            switch (bone.getName()) {
                case "body" -> bone.setRotY(bone.getRotY() + yawDiffRad);
                case "head" -> {
                    bone.setRotY(0);

                    bone.setRotX((float) Math.toRadians(headPitch));
                }
                case "right_leg", "left_leg" -> {
                    float maxLegRotation = (float) Math.toRadians(50);
                    float clampedYawDiff = Mth.clamp(yawDiffRad, -maxLegRotation, maxLegRotation);

                    bone.setRotY(bone.getRotY() - clampedYawDiff);
                }
            }

            return bone;
        }
    }

    public static class RidingLegBlocker extends AbstractModifier {
        private final AbstractClientPlayer player;

        public RidingLegBlocker(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);
            
            if (!player.isPassenger()) return bone;

            String name = bone.getName();
            if (name.equals("right_leg")) {
                bone.setRotX(-1.4137167F);
                bone.setRotY(0.31415927F);
                bone.setRotZ(0.07853982F);
            } else if (name.equals("left_leg")) {
                bone.setRotX(-1.4137167F);
                bone.setRotY(-0.31415927F);
                bone.setRotZ(-0.07853982F);
            }

            return bone;
        }
    }
    
    @Override
    public boolean replaceAnimationWithFade(AbstractFadeModifier fadeModifier, ResourceLocation resourceLocation) {
        if (resourceLocation != null && resourceLocation.getPath().equals("idle")) {
            this.isCancelling = true;
        } else {
            this.isCancelling = false;
            this.currentAnim = resourceLocation;
        }
        return super.replaceAnimationWithFade(fadeModifier, resourceLocation);
    }

}
