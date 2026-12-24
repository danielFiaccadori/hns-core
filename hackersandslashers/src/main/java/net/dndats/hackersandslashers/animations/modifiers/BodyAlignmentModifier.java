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

public class BodyAlignmentModifier extends AbstractModifier {
    private final AbstractClientPlayer player;
    private final boolean applyInFirstPerson;
    private final BooleanSupplier externalLock;

    public BodyAlignmentModifier(AbstractClientPlayer player) {
        this(player, true, null);
    }

    public BodyAlignmentModifier(AbstractClientPlayer player, boolean applyInFirstPerson) {
        this(player, applyInFirstPerson, null);
    }

    public BodyAlignmentModifier(AbstractClientPlayer player, boolean applyInFirstPerson, BooleanSupplier externalLock) {
        this.player = player;
        this.applyInFirstPerson = applyInFirstPerson;
        this.externalLock = externalLock;
    }

    @Override
    public void setupAnim(AnimationData state) {
        super.setupAnim(state);
    }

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
