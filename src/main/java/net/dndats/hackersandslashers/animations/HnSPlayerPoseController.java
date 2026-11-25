package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.AnimationSnapshot;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.bones.AdvancedBoneSnapshot;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

import net.dndats.hackersandslashers.animations.modifiers.CameraAimModifier;
import net.dndats.hackersandslashers.animations.modifiers.CombatAlignmentModifier;
import net.dndats.hackersandslashers.animations.modifiers.TwoHandedBobbingModifier;
import net.dndats.hackersandslashers.animations.modifiers.LegFreedomModifier;
import net.dndats.hackersandslashers.animations.modifiers.WeaponInertiaModifier;
import net.dndats.hackersandslashers.animations.modifiers.PlayerBreathingModifier;
import net.dndats.hackersandslashers.animations.modifiers.SprintArmBobModifier;
import net.dndats.hackersandslashers.animations.modifiers.RidingLegModifier;
import net.dndats.hackersandslashers.animations.modifiers.CrouchPostureModifier;

public class HnSPlayerPoseController extends PlayerAnimationController implements IHnSPoseController {

    public final MirrorModifier mirrorModifier;
    public final CombatAlignmentModifier combatModifier;
    public final TwoHandedBobbingModifier bobbingModifier;
    public final LegFreedomModifier legFreedomModifier;
    public final WeaponInertiaModifier inertiaModifier;
    public final CameraAimModifier aimModifier;
    public final PlayerBreathingModifier breathingModifier;
    public final SprintArmBobModifier sprintArmBobModifier;
    public boolean wasAttacking = false;
    public ResourceLocation currentPoseAnim = null;
    public ItemStack lastMainHandItem = ItemStack.EMPTY;
    public final DynamicAttackSpeedModifier speedModifier;

    public final ArmSwingModifier armSwingModifier;

    public enum JumpCycleState {
        GROUNDED,
        TAKEOFF,
        VERTEX_HOLD,
        DESCENDING,
        LANDING
    }

    public JumpCycleState jumpState = JumpCycleState.GROUNDED;
    public float jumpElapsedSeconds = 0f;
    public float jumpVertexTime = -1f;
    public float jumpEndTime = -1f;
    public float jumpAnimLength = -1f;
    public float jumpTakeoffSpeed = 1.0f;
    public int landingRemainingTicks = 0;
    public ResourceLocation activeJumpAnim = null;

    public void resetJumpCycle() {
        this.jumpState = JumpCycleState.GROUNDED;
        this.jumpElapsedSeconds = 0f;
        this.jumpVertexTime = -1f;
        this.jumpEndTime = -1f;
        this.jumpAnimLength = -1f;
        this.jumpTakeoffSpeed = 1.0f;
        this.landingRemainingTicks = 0;
        this.activeJumpAnim = null;
        this.speedModifier.setDynamicSpeed(1.0f);
    }

    public HnSPlayerPoseController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> PlayState.CONTINUE);

        this.speedModifier = new DynamicAttackSpeedModifier(1.0F);

        this.mirrorModifier = new MirrorModifier();
        this.mirrorModifier.enabled = false;

        this.addModifierBefore(this.mirrorModifier);
        this.addModifierLast(this.speedModifier);

        this.combatModifier = new CombatAlignmentModifier(player);
        this.addModifierLast(this.combatModifier);

        this.bobbingModifier = new TwoHandedBobbingModifier(player);
        this.addModifierLast(this.bobbingModifier);

        this.legFreedomModifier = new LegFreedomModifier(player);
        this.addModifierLast(this.legFreedomModifier);

        this.armSwingModifier = new ArmSwingModifier(player);
        this.addModifierLast(this.armSwingModifier);
        
        this.aimModifier = new CameraAimModifier(player);
        this.addModifierLast(this.aimModifier);

        this.inertiaModifier = new WeaponInertiaModifier(player);
        this.addModifierLast(this.inertiaModifier);

        this.addModifierLast(new RidingLegModifier(player));

        this.breathingModifier = new PlayerBreathingModifier(player);
        this.addModifierLast(this.breathingModifier);

        this.sprintArmBobModifier = new SprintArmBobModifier(player);
        this.addModifierLast(this.sprintArmBobModifier);
        this.addModifierLast(new CrouchPostureModifier(player));
        this.addModifierLast(new AnimationSoundModifier(() -> this.currentPoseAnim, () -> this.speedModifier.getDynamicSpeed()));
    }

    /**
     * Gets the currently active third-person pose animation.
     *
     * @return The resource location of the pose animation, or null.
     */
    @Override
    public ResourceLocation getCurrentPoseAnim() {
        return this.currentPoseAnim;
    }

    /**
     * Sets the currently active third-person pose animation.
     *
     * @param anim The resource location of the pose animation.
     */
    @Override
    public void setCurrentPoseAnim(ResourceLocation anim) {
        this.currentPoseAnim = anim;
    }

    /**
     * Gets the last tracked main hand ItemStack for third-person pose state.
     *
     * @return The cached main hand ItemStack.
     */
    @Override
    public ItemStack getLastMainHandItem() {
        return this.lastMainHandItem;
    }

    /**
     * Sets the last tracked main hand ItemStack for third-person pose state.
     *
     * @param stack The main hand ItemStack.
     */
    @Override
    public void setLastMainHandItem(ItemStack stack) {
        this.lastMainHandItem = stack;
    }

    /**
     * Replaces the currently playing animation with a fade transition,
     * starting playback from a designated tick offset.
     *
     * @param fadeModifier The fade modifier to apply to the transition.
     * @param newAnimation The resource location of the target animation.
     * @param startAnimFromTicks The tick offset from which the new animation should start.
     * @return True if the animation was successfully scheduled, false otherwise.
     */
    @Override
    public boolean replaceAnimationWithFade(
            AbstractFadeModifier fadeModifier,
            ResourceLocation newAnimation,
            float startAnimFromTicks) {
        if (newAnimation == null) {
            stop();
            return false;
        }
        if (this.isActive()) {
            Map<String, AdvancedBoneSnapshot> snapshots = new HashMap<>();
            for (PlayerAnimBone bone : this.activeBones.values()) {
                snapshots.put(bone.getName(), new AdvancedBoneSnapshot(bone));
            }
            fadeModifier.setTransitionAnimation(new AnimationSnapshot(snapshots));
            this.addModifierLast(fadeModifier);
        }
        return this.triggerAnimation(newAnimation, startAnimFromTicks);
    }
}
