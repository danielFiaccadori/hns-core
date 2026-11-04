package net.dndats.api.animations.modifiers;

import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

public class BodyAlignmentModifier extends AbstractModifier {
    private final AbstractClientPlayer player;

    public BodyAlignmentModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public void setupAnim(AnimationData state) {
        super.setupAnim(state);
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        boolean isCombatMode = ItemHelper.isHoldingParryItem(player) && !player.isPassenger();

        if (!isCombatMode)
            return bone;

        ClientCombatState state = ComboManager.getState(player);
        if (state != null && state.currentMoveId != null) {
            MoveDefinition currentMove = MoveDefinitionLoader.INSTANCE.getMove(state.currentMoveId);
            if (currentMove != null && (currentMove.hitType == HitType.SLAM || currentMove.hitType == HitType.SMASH)) {
                return bone;
            }
        }

        float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);

        float bodyYaw = Mth.rotLerp(partialTicks, player.yBodyRotO, player.yBodyRot);

        float headYaw = player.getViewYRot(partialTicks);
        float headPitch = player.getViewXRot(partialTicks);

        float netHeadYaw = Mth.wrapDegrees(headYaw - bodyYaw);

        float netHeadYawRad = (float) Math.toRadians(netHeadYaw);
        float headPitchRad = (float) Math.toRadians(headPitch);

        switch (bone.getName()) {
            case "body" -> {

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
