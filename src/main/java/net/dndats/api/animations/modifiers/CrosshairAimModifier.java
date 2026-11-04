package net.dndats.api.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * CrosshairAimModifier:
 * This modifier is specifically responsible for rotating the arm bone using Quaternions
 * to perfectly track the crosshair (up to a 35-degree threshold).
 * By using Quaternions, it prevents Gimbal Lock and preserves the exact twists (roll)
 * of the original attack animation pose. Any pitch beyond 35 degrees is naturally
 * handled by the spine bend in AdjustmentModifier to prevent breaking the shoulder.
 */
public class CrosshairAimModifier extends AbstractModifier {
    private final AbstractClientPlayer player;

    public CrosshairAimModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        if (!bone.getName().equals("right_arm")) {
            return bone;
        }

        ClientCombatState state = ComboManager.getState(player);
        if (state == null || state.currentMoveId == null) {
            return bone;
        }

        MoveDefinition currentMove = MoveDefinitionLoader.INSTANCE.getMove(state.currentMoveId);
        if (currentMove == null) {
            return bone;
        }

        // Only apply strict quaternion aiming to Thrusts
        if (currentMove.hitType != HitType.THRUST) {
            return bone;
        }

        float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float targetPitch = player.getViewXRot(partialTicks);
        
        // Clamp the arm tracking to 35 degrees to avoid detaching the shoulder.
        // The remainder of the pitch will be handled by the spine in AdjustmentModifier.
        targetPitch = Mth.clamp(targetPitch, -35.0f, 35.0f);
        
        float pitchRad = (float) Math.toRadians(targetPitch);

        // Create quaternion from the current animation pose (Euler XYZ)
        Quaternionf poseQuat = new Quaternionf().rotationXYZ(bone.getRotX(), bone.getRotY(), bone.getRotZ());

        // Create aim quaternion (Parent-space approach).
        // Rotates on the Y axis to map vertical camera pitch to arm pitch.
        // Inverted pitchRad to correctly map "look up" to moving the arm up.
        Quaternionf aimQuat = new Quaternionf().rotationY(-pitchRad);

        // Multiply aim by pose (post-multiplication) to combine while preserving orientation
        aimQuat.mul(poseQuat);

        // Extract the new Euler angles safely
        Vector3f euler = aimQuat.getEulerAnglesXYZ(new Vector3f());

        bone.setRotX(euler.x);
        bone.setRotY(euler.y);
        bone.setRotZ(euler.z);

        return bone;
    }
}
