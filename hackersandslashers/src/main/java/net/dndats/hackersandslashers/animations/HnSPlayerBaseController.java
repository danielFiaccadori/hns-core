package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.AnimationController;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.AnimationSnapshot;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.bones.AdvancedBoneSnapshot;
import com.zigythebird.playeranimcore.bones.AdvancedPlayerAnimBone;
import com.zigythebird.playeranimcore.bones.PivotBone;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

public abstract class HnSPlayerBaseController extends PlayerAnimationController {

    public ResourceLocation currentAnim = null;
    public boolean isCancelling = false;
    public int fadeOutTicks = 0;
    protected float armsAimPitchRad = 0.0f;
    protected float thrustSingleArmPitchRad = 0.0f;

    protected HnSPlayerBaseController(AbstractClientPlayer player) {
        this(player, (controller, state, setter) -> controller.isActive() ? PlayState.CONTINUE : PlayState.STOP);
    }

    protected HnSPlayerBaseController(AbstractClientPlayer player, AnimationController.AnimationStateHandler stateHandler) {
        super(player, stateHandler);
    }

    public void prepareForCancel(int defaultFadeOutTicks) {
        this.currentAnim = null;
        this.fadeOutTicks = defaultFadeOutTicks;
    }

    public boolean shouldStopImmediatelyOnCancel() {
        return false;
    }

    public void stopAndResetFirstPerson() {
        this.fadeOutTicks = 0;
        setFirstPersonConfiguration(new FirstPersonConfiguration().setShowArmor(false));
        setFirstPersonMode(FirstPersonMode.NONE);
        stop();
    }

    public void stepOrphanedFadeOut() {
        if (!isActive() || this.currentAnim != null) {
            return;
        }
        if (this.fadeOutTicks > 0) {
            this.fadeOutTicks--;
        } else {
            stopAndResetFirstPerson();
        }
    }

    protected void updateAimState(float partialTicks) {
        this.armsAimPitchRad = 0.0f;
        this.thrustSingleArmPitchRad = 0.0f;
    }

    public float getArmsAimPitchRad() {
        return this.isCancelling ? 0.0f : this.armsAimPitchRad;
    }

    public float getThrustSingleArmPitchRad() {
        return this.isCancelling ? 0.0f : this.thrustSingleArmPitchRad;
    }

    public boolean isArmDrivenByArmsPivot(String boneName) {
        if (this.currentAnimation == null) {
            return false;
        }
        if (!this.pivotBones.containsKey(VerticalAimHelper.HNS_ARMS_BONE)) {
            return false;
        }
        return VerticalAimHelper.HNS_ARMS_BONE.equals(this.currentAnimation.animation().parents().get(boneName));
    }

    @Override
    public void setupAnim(AnimationData state) {
        float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        updateAimState(partialTicks);
        super.setupAnim(state);
    }

    @Override
    protected void applyCustomPivotPoints() {
        float aimPitch = getArmsAimPitchRad();
        PivotBone armsBone = this.pivotBones.get(VerticalAimHelper.HNS_ARMS_BONE);
        if (armsBone == null || Math.abs(aimPitch) <= 1.0E-5f) {
            super.applyCustomPivotPoints();
            return;
        }

        float prevRotX = armsBone.getRotX();
        float prevRotY = armsBone.getRotY();
        float prevRotZ = armsBone.getRotZ();

        VerticalAimHelper.applyArmsPitchToPivotBone(armsBone, aimPitch);
        enableArmsDrivenChildBone("right_arm");
        enableArmsDrivenChildBone("left_arm");

        super.applyCustomPivotPoints();

        armsBone.updateRotation(prevRotX, prevRotY, prevRotZ);
    }

    private void enableArmsDrivenChildBone(String boneName) {
        if (!isArmDrivenByArmsPivot(boneName)) {
            return;
        }
        AdvancedPlayerAnimBone childBone = this.bones.get(boneName);
        if (childBone != null) {
            childBone.setRotEnabled(true);
            childBone.setPositionEnabled(true);
        }
    }

    protected void onCancelToIdle() {
    }

    protected void onBeforePlayAnimation(ResourceLocation resourceLocation) {
    }

    @Override
    public boolean replaceAnimationWithFade(
            AbstractFadeModifier fadeModifier,
            @Nullable ResourceLocation resourceLocation) {
        if (resourceLocation != null && resourceLocation.getPath().equals("idle")) {
            onCancelToIdle();
            this.isCancelling = true;
        } else {
            onBeforePlayAnimation(resourceLocation);
            this.isCancelling = false;
            this.currentAnim = resourceLocation;
        }
        return super.replaceAnimationWithFade(fadeModifier, resourceLocation);
    }

    public boolean replaceAnimationWithFade(
            AbstractFadeModifier fadeModifier,
            @Nullable ResourceLocation newAnimation,
            float startAnimFromTicks) {
        if (newAnimation == null) {
            stop();
            return false;
        }
        if (this.isActive() && fadeModifier != null) {
            Map<String, AdvancedBoneSnapshot> snapshots = new HashMap<>();
            for (PlayerAnimBone bone : this.activeBones.values()) {
                snapshots.put(bone.getName(), new AdvancedBoneSnapshot(bone));
            }
            fadeModifier.setTransitionAnimation(new AnimationSnapshot(snapshots));
            this.addModifierLast(fadeModifier);
        }
        onBeforePlayAnimation(newAnimation);
        this.isCancelling = false;
        this.currentAnim = newAnimation;
        return this.triggerAnimation(newAnimation, startAnimFromTicks);
    }
}
