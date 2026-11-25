package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

public class CameraHeightSyncModifier extends AbstractModifier {
    private final AbstractClientPlayer player;
    private float bodyOffset = 0f;
    private float torsoOffset = 0f;

    public CameraHeightSyncModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public void setupAnim(AnimationData stateData) {
        super.setupAnim(stateData);
        bodyOffset = 0f;
        torsoOffset = 0f;
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        String name = bone.getName();
        if (name.equals("body")) {
            ClientCombatState state = ComboManager.getState(player);
            float boneY = bone.getPosY();

            // Subtract the Y offset added by FirstPersonCameraModifier so the camera
            // doesn't jump
            if (Minecraft.getInstance().options.getCameraType().isFirstPerson() && state != null) {
                boneY -= state.fpCameraYOffset;
            }

            float posYOffset = boneY / 16.0f;
            // The Z position in Blockbench animations is typically negative (-Z) for forward.
            // Invert here so positive values represent forward motion:
            float posZOffset = -bone.getPosZ() / 16.0f;
            float pitch = bone.getRotX();

            float distanceToHead = 0.75f;
            float rotYOffset = (float) ((Math.cos(pitch) - 1.0) * distanceToHead);
            float rotZOffset = (float) (Math.sin(pitch) * distanceToHead);

            if (state != null) {
                if (state.fpCameraBoneActive) {
                    return bone;
                }
                if (state.currentRootMotionAnim != null) {
                    // Physical Root Motion is ACTIVE: ignore Visual Camera Sync to prevent double jump
                    state.currentCameraYOffset = 0f;
                    state.currentCameraZOffset = 0f;
                } else {
                    // Physical Root Motion is OFF: apply Visual Camera Sync with softened intensity.
                    // Scaled down significantly on the Y axis for smoother, less intense motion.
                    float rawY = (posYOffset + rotYOffset) * 0.35f;
                    float rawZ = (posZOffset + rotZOffset) * 0.65f;
                    state.currentCameraYOffset = Mth.clamp(rawY, -0.20f, 0.20f);
                    state.currentCameraZOffset = Mth.clamp(rawZ, -0.25f, 0.45f);
                    state.lastCameraOffsetUpdateTick = player.tickCount;
                }
            }
        }

        return bone;
    }
}
