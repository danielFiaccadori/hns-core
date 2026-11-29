package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.AnimationController;
import com.zigythebird.playeranimcore.animation.layered.AnimationSnapshot;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.bones.AdvancedBoneSnapshot;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Shared polymorphic base controller for Hackers 'n Slashers Player Animation Library (PAL) layers.
 * Centralizes animation tracking, cancellation fade-out countdowns, snapshot transitions,
 * and lifecycle hooks across attack, action, defense, parkour, pose, and first-person layers.
 */
public abstract class HnSPlayerBaseController extends PlayerAnimationController {

    public ResourceLocation currentAnim = null;
    public boolean isCancelling = false;
    public int fadeOutTicks = 0;

    /**
     * Constructs a controller that automatically stops once its active animation completes.
     *
     * @param player Owning client player instance.
     */
    protected HnSPlayerBaseController(AbstractClientPlayer player) {
        this(player, (controller, state, setter) -> controller.isActive() ? PlayState.CONTINUE : PlayState.STOP);
    }

    /**
     * Constructs a controller with an explicit PAL animation state handler.
     *
     * @param player       Owning client player instance.
     * @param stateHandler Custom state handler controlling playback continuation.
     */
    protected HnSPlayerBaseController(AbstractClientPlayer player, AnimationController.AnimationStateHandler stateHandler) {
        super(player, stateHandler);
    }

    /**
     * Prepares this controller for cancellation before fading out or stopping.
     *
     * @param defaultFadeOutTicks Default fade-out duration in ticks used if the layer fades to {@code idle}.
     */
    public void prepareForCancel(int defaultFadeOutTicks) {
        this.currentAnim = null;
        this.fadeOutTicks = defaultFadeOutTicks;
    }

    /**
     * Returns whether cancelling this layer stops immediately instead of fading out to {@code idle}.
     *
     * @return {@code true} if the layer should stop immediately on cancellation.
     */
    public boolean shouldStopImmediatelyOnCancel() {
        return false;
    }

    /**
     * Stops this controller immediately and clears first-person rendering configuration.
     */
    public void stopAndResetFirstPerson() {
        this.fadeOutTicks = 0;
        setFirstPersonConfiguration(new FirstPersonConfiguration().setShowArmor(false));
        setFirstPersonMode(FirstPersonMode.NONE);
        stop();
    }

    /**
     * Advances orphaned fade-out cleanup by one tick when no active animation remains,
     * stopping the controller once the fade window elapses.
     */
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

    /**
     * Hook invoked immediately before starting a fade transition into the {@code idle} placeholder.
     */
    protected void onCancelToIdle() {
    }

    /**
     * Hook invoked immediately before starting a non-idle animation transition.
     *
     * @param resourceLocation Target animation identifier.
     */
    protected void onBeforePlayAnimation(ResourceLocation resourceLocation) {
    }

    /**
     * Tracks idle-cancellation vs active playback state and dispatches subclass lifecycle hooks
     * before delegating fade transition setup to PAL.
     */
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

    /**
     * Replaces the currently playing animation with a fade transition from a snapshot of the active bones,
     * starting playback of {@code newAnimation} at the specified tick offset.
     *
     * @param fadeModifier       Fade modifier applied to the transition.
     * @param newAnimation       Target animation resource location, or {@code null} to stop playback.
     * @param startAnimFromTicks Starting tick offset in the target animation.
     * @return {@code true} if playback started successfully.
     */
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
