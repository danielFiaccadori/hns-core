package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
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

import net.dndats.api.animations.modifiers.CameraAimModifier;
import net.dndats.api.animations.modifiers.CombatAlignmentModifier;
import net.dndats.api.animations.modifiers.TwoHandedBobbingModifier;
import net.dndats.api.animations.modifiers.LegFreedomModifier;
import net.dndats.api.animations.modifiers.WeaponInertiaModifier;
import net.dndats.api.animations.modifiers.PlayerBreathingModifier;
import net.dndats.api.animations.modifiers.SprintArmBobModifier;
import net.dndats.api.animations.modifiers.RidingLegModifier;
import net.dndats.api.animations.modifiers.CrouchPostureModifier;

public class HnSPlayerPoseController extends PlayerAnimationController {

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
}
