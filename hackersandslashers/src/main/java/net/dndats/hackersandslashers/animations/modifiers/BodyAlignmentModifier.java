package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.client.utils.InventoryRenderFlag;
import net.dndats.hackersandslashers.client.utils.ShaderHelper;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

import java.util.function.BooleanSupplier;

/**
 * Modifier applied during combat animations to dynamically compensate for torso, head, and leg
 * rotation relative to camera aim yaw, preventing strafe desynchronization and ensuring
 * smooth tracking at high frame rates.
 */
public class BodyAlignmentModifier extends AbstractModifier {
    private final AbstractClientPlayer player;
    private final boolean applyInFirstPerson;
    private final BooleanSupplier externalLock;

    /**
     * Constructs a new BodyAlignmentModifier for the specified client player, active in both
     * first-person and third-person views.
     *
     * @param player The client player instance.
     */
    public BodyAlignmentModifier(AbstractClientPlayer player) {
        this(player, true, null);
    }

    /**
     * Constructs a new BodyAlignmentModifier for the specified client player.
     *
     * @param player             The client player instance.
     * @param applyInFirstPerson Whether to apply body yaw compensation during local first-person rendering
     *                           (set to {@code false} on controllers that already own a {@code FirstPersonCameraModifier}).
     */
    public BodyAlignmentModifier(AbstractClientPlayer player, boolean applyInFirstPerson) {
        this(player, applyInFirstPerson, null);
    }

    /**
     * Constructs a new BodyAlignmentModifier with an optional external lock predicate
     * (used to preserve body alignment lock during attack fade-outs after {@code SPIN} or {@code SLAM}).
     */
    public BodyAlignmentModifier(AbstractClientPlayer player, boolean applyInFirstPerson, BooleanSupplier externalLock) {
        this.player = player;
        this.applyInFirstPerson = applyInFirstPerson;
        this.externalLock = externalLock;
    }

    @Override
    public void setupAnim(AnimationData state) {
        super.setupAnim(state);
    }

    /**
     * Applies sub-tick yaw compensation to upper body and leg bones during attacks.
     *
     * @param bone The current player animation bone.
     * @return The transformed bone with yaw alignment applied.
     */
    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        boolean isCombatMode = ItemHelper.isHoldingCombatItem(player) && !player.isPassenger();

        if (!isCombatMode)
            return bone;

        if (this.externalLock != null && this.externalLock.getAsBoolean()) {
            return bone;
        }

        HitType activeHitType = CombatHelper.resolveActiveAttackHitType(player);
        if (activeHitType != null && activeHitType.locksBodyAlignment()) {
            return bone;
        }

        Minecraft mc = Minecraft.getInstance();
        if (!applyInFirstPerson
                && player == mc.player
                && mc.options.getCameraType().isFirstPerson()
                && !InventoryRenderFlag.isRenderingInventory
                && !ShaderHelper.isShadowPass()) {
            return bone;
        }

        float partialTicks = mc.getTimer().getGameTimeDeltaPartialTick(true);

        float bodyYaw = Mth.rotLerp(partialTicks, player.yBodyRotO, player.yBodyRot);

        float headYaw = player.getViewYRot(partialTicks);

        float netHeadYaw = Mth.wrapDegrees(headYaw - bodyYaw);

        float netHeadYawRad = (float) Math.toRadians(netHeadYaw);

        switch (bone.getName()) {
            case "body" -> {
                bone.setRotY(bone.getRotY() + netHeadYawRad);
            }

            case "head" -> {
                // Counter-rotate head so vanilla/PAL head yaw does not stack on top of the rotated body
                bone.setRotY(bone.getRotY() - netHeadYawRad);
            }

            case "right_leg", "left_leg" -> {
                float maxLegRotation = (float) Math.toRadians(50);
                float clampedYawDiff = Mth.clamp(netHeadYawRad, -maxLegRotation, maxLegRotation);

                // Prevents legs from crossing awkwardly when the body rotates
                bone.setRotY(bone.getRotY() - clampedYawDiff);
            }
        }

        return bone;
    }
}
