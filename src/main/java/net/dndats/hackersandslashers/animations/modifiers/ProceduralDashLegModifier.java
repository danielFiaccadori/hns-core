package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

/**
 * Procedural animation modifier applied to player legs during dash actions while looking upward.
 * Dynamically offsets the leg forward (-Z in Blockbench coordinates) and upward (+Y)
 * based on looking pitch and lateral looking direction (yaw difference).
 * - Looking up-right offsets the left leg (up to +3 Y, +3 forward Z).
 * - Looking up-left offsets the right leg (up to +3 Y, +3 forward Z).
 * - Looking straight up (zenith) or level horizon applies zero offset.
 */
public class ProceduralDashLegModifier extends AbstractModifier {

    private static final float MAX_Y_OFFSET = 3.0f;
    private static final float MAX_Z_FORWARD_OFFSET = 3.0f;
    private static final float MAX_YAW_ANGLE = 45.0f;

    private final AbstractClientPlayer player;

    public ProceduralDashLegModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        String name = bone.getName();
        boolean isLeftLeg = name.equals("left_leg");
        boolean isRightLeg = name.equals("right_leg");

        if (!isLeftLeg && !isRightLeg) {
            return bone;
        }

        ClientCombatState state = ComboManager.getState(player);
        if (state == null || state.proceduralDashLegTicks <= 0 || state.proceduralDashLegMaxTicks <= 0) {
            return bone;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || mc.level == null) {
            return bone;
        }

        float partialTicks = mc.getTimer().getGameTimeDeltaPartialTick(true);

        // In Minecraft: pitch < 0 is looking UP, pitch = -90 is looking straight up (zenith).
        float pitch = player.getViewXRot(partialTicks);
        if (pitch >= 0.0f) {
            return bone;
        }

        // Bell curve for upward pitch: sin(2 * theta), 0 at 0 deg, 1.0 at 45 deg, 0 at 90 deg.
        float upAngleRad = (float) Math.toRadians(-pitch);
        float pitchFactor = Mth.sin(2.0f * upAngleRad);
        if (pitchFactor <= 0.0f) {
            return bone;
        }

        // Smooth time envelope (bell curve over dash duration)
        float progress = ((float) state.proceduralDashLegTicks - partialTicks) / (float) state.proceduralDashLegMaxTicks;
        progress = Mth.clamp(progress, 0.0f, 1.0f);
        float timeEnvelope = Mth.sin(progress * (float) Math.PI);

        // Calculate lateral looking bias: head yaw relative to body yaw + input strafe
        float bodyYaw = Mth.lerp(partialTicks, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.lerp(partialTicks, player.yHeadRotO, player.yHeadRot);
        float yawDiff = Mth.wrapDegrees(headYaw - bodyYaw);

        boolean leftDown = mc.options.keyLeft.isDown();
        boolean rightDown = mc.options.keyRight.isDown();
        float inputStrafe = (rightDown ? 1.0f : 0.0f) - (leftDown ? 1.0f : 0.0f);

        float lateralBias = Mth.clamp((yawDiff / MAX_YAW_ANGLE) + (inputStrafe * 0.4f), -1.0f, 1.0f);

        // Left leg offsets when looking/turning right (lateralBias > 0)
        // Right leg offsets when looking/turning left (lateralBias < 0)
        float legWeight = 0.0f;
        if (isLeftLeg && lateralBias > 0.0f) {
            legWeight = lateralBias * pitchFactor * timeEnvelope;
        } else if (isRightLeg && lateralBias < 0.0f) {
            legWeight = -lateralBias * pitchFactor * timeEnvelope;
        }

        if (legWeight > 0.001f) {
            float offsetY = legWeight * MAX_Y_OFFSET;
            // In Blockbench / Minecraft model coordinates, negative Z is forward.
            float offsetZ = -legWeight * MAX_Z_FORWARD_OFFSET;

            bone.setPosY(bone.getPosY() + offsetY);
            bone.setPosZ(bone.getPosZ() + offsetZ);
        }

        return bone;
    }
}
