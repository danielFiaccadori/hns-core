package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Samples the {@code first_person_camera} Blockbench bone (along with its parent {@code body} and {@code head}
 * hierarchy) before procedural aim-adjustment modifiers execute, forwarding camera offsets and additive
 * Euler angles to {@link ClientCombatState}.
 */
public class FirstPersonBoneCameraModifier extends AbstractModifier {

    private final AbstractClientPlayer player;
    private final Supplier<ResourceLocation> currentAnimSupplier;
    private final BooleanSupplier isMirroredSupplier;
    private boolean owningCameraBone = false;

    public FirstPersonBoneCameraModifier(
            AbstractClientPlayer player,
            Supplier<ResourceLocation> currentAnimSupplier,
            BooleanSupplier isMirroredSupplier
    ) {
        this.player = player;
        this.currentAnimSupplier = currentAnimSupplier;
        this.isMirroredSupplier = isMirroredSupplier;
    }

    /**
     * Registers the {@code first_person_camera} bone on the given controller (so PAL evaluates its
     * keyframes) and appends a {@link FirstPersonBoneCameraModifier} instance to its modifier stack.
     */
    public static void attachTo(
            PlayerAnimationController controller,
            AbstractClientPlayer player,
            Supplier<ResourceLocation> currentAnimSupplier,
            BooleanSupplier isMirroredSupplier
    ) {
        if (controller.getBone(AnimationTimelineCache.FIRST_PERSON_CAMERA_BONE) == null) {
            controller.registerPlayerAnimBone(AnimationTimelineCache.FIRST_PERSON_CAMERA_BONE);
        }
        controller.addModifierLast(new FirstPersonBoneCameraModifier(player, currentAnimSupplier, isMirroredSupplier));
    }

    @Override
    public void setupAnim(AnimationData stateData) {
        super.setupAnim(stateData);

        Minecraft mc = Minecraft.getInstance();
        if (player == null || player != mc.player || !mc.options.getCameraType().isFirstPerson()) {
            releaseIfOwned();
            return;
        }

        if (this.getController() instanceof PlayerAnimationController pac && !pac.isActive()) {
            releaseIfOwned();
            return;
        }

        ResourceLocation animId = currentAnimSupplier.get();
        if (animId == null) {
            releaseIfOwned();
            return;
        }

        AnimationTimelineCache.FirstPersonCameraMeta meta = AnimationTimelineCache.getFirstPersonCameraMeta(animId.toString());
        if (!meta.hasCameraBone()) {
            releaseIfOwned();
            return;
        }

        ClientCombatState state = ComboManager.getState(player);
        if (state == null) {
            return;
        }

        boolean mirrored = isMirroredSupplier != null && isMirroredSupplier.getAsBoolean();
        PlayerAnimBone body = probeBone("body", mirrored);
        PlayerAnimBone head = probeBone("head", mirrored);
        PlayerAnimBone cam = probeBone(AnimationTimelineCache.FIRST_PERSON_CAMERA_BONE, mirrored);

        Vector3f eulerDeg = composeCameraEulerDegrees(
                body.getRotX(), body.getRotY(), body.getRotZ(),
                head.getRotX(), head.getRotY(), head.getRotZ(),
                cam.getRotX(), cam.getRotY(), cam.getRotZ()
        );

        Vector3f localOffset = composeCameraLocalOffset(
                meta.hasPositionKeyframes(),
                body.getPosX(), body.getPosY(), body.getPosZ(),
                body.getRotX(), body.getRotY(), body.getRotZ(),
                head.getPosX(), head.getPosY(), head.getPosZ(),
                head.getRotX(), head.getRotY(), head.getRotZ(),
                cam.getPosX(), cam.getPosY(), cam.getPosZ()
        );

        state.fpCameraBoneActive = true;
        state.fpCameraBoneHasPosition = meta.hasPositionKeyframes();
        state.currentCameraXOffset = localOffset.x;
        state.currentCameraYOffset = localOffset.y;
        state.currentCameraZOffset = localOffset.z;
        state.targetCameraPitchOffset = eulerDeg.x;
        state.targetCameraYawOffset = eulerDeg.y;
        state.targetCameraRollOffset = eulerDeg.z;
        state.lastCameraOffsetUpdateTick = player.tickCount;
        state.lastFpCameraBoneUpdateTick = player.tickCount;
        owningCameraBone = true;
    }

    private void releaseIfOwned() {
        if (!owningCameraBone) {
            return;
        }
        owningCameraBone = false;
        ClientCombatState state = player != null ? ComboManager.getState(player) : null;
        if (state != null) {
            clearCameraBoneState(state);
        }
    }

    /**
     * Resets all bone-driven first-person camera state fields on the given combat state.
     */
    public static void clearCameraBoneState(ClientCombatState state) {
        state.fpCameraBoneActive = false;
        state.fpCameraBoneHasPosition = false;
        state.currentCameraXOffset = 0.0f;
        state.currentCameraYOffset = 0.0f;
        state.currentCameraZOffset = 0.0f;
        state.targetCameraPitchOffset = 0.0f;
        state.targetCameraYawOffset = 0.0f;
        state.targetCameraRollOffset = 0.0f;
    }

    private PlayerAnimBone probeBone(@NotNull String name, boolean mirrored) {
        PlayerAnimBone bone = super.get3DTransform(new PlayerAnimBone(name));
        if (mirrored) {
            bone.positionX *= -1.0f;
            bone.rotY *= -1.0f;
            bone.rotZ *= -1.0f;
        }
        return bone;
    }

    /**
     * Composes bone rotations across {@code body -> head -> first_person_camera} into additive
     * camera Euler angles in degrees: {@code (pitchDeg, yawDeg, rollDeg)}.
     */
    public static Vector3f composeCameraEulerDegrees(
            float bodyRotX, float bodyRotY, float bodyRotZ,
            float headRotX, float headRotY, float headRotZ,
            float camRotX, float camRotY, float camRotZ
    ) {
        Quaternionf qTotal = toCameraWorldQuat(bodyRotX, bodyRotY, bodyRotZ)
                .mul(toCameraWorldQuat(headRotX, headRotY, headRotZ))
                .mul(toCameraWorldQuat(camRotX, camRotY, camRotZ));
        Vector3f yxz = qTotal.getEulerAnglesYXZ(new Vector3f());
        float pitchDeg = -(float) Math.toDegrees(yxz.x);
        float yawDeg = -(float) Math.toDegrees(yxz.y);
        float rollDeg = -(float) Math.toDegrees(yxz.z);
        return new Vector3f(pitchDeg, yawDeg, rollDeg);
    }

    /**
     * Computes additive local camera displacement {@code (rightX, upY, forwardZ)} in blocks.
     * When {@code hasPositionKeyframes} is false, returns only vertical Y displacement with X and Z zeroed.
     */
    public static Vector3f composeCameraLocalOffset(
            boolean hasPositionKeyframes,
            float bodyPosX, float bodyPosY, float bodyPosZ,
            float bodyRotX, float bodyRotY, float bodyRotZ,
            float headPosX, float headPosY, float headPosZ,
            float headRotX, float headRotY, float headRotZ,
            float camPosX, float camPosY, float camPosZ
    ) {
        if (!hasPositionKeyframes) {
            float onlyY = (bodyPosY + headPosY) / 16.0f;
            return new Vector3f(0.0f, onlyY, 0.0f);
        }

        // Convert Blockbench/PAL 16ths-of-a-block (+X left, +Y up, -Z forward) into camera local (+X right, +Y up, +Z forward)
        Vector3f camLocal = new Vector3f(-camPosX / 16.0f, camPosY / 16.0f, -camPosZ / 16.0f);
        Vector3f headLocal = new Vector3f(-headPosX / 16.0f, headPosY / 16.0f, -headPosZ / 16.0f);
        Vector3f bodyLocal = new Vector3f(-bodyPosX / 16.0f, bodyPosY / 16.0f, -bodyPosZ / 16.0f);

        // Rotate offsets inside camera-local space: PAL +rotX = down (-X right-hand), +rotY = right (-Y up), +rotZ = left (-Z forward)
        Quaternionf qHead = toCameraLocalQuat(headRotX, headRotY, headRotZ);
        Quaternionf qBody = toCameraLocalQuat(bodyRotX, bodyRotY, bodyRotZ);

        Vector3f underHead = qHead.transform(camLocal).add(headLocal);
        Vector3f total = qBody.transform(underHead).add(bodyLocal);
        return total;
    }

    private static Quaternionf toCameraWorldQuat(float palRotX, float palRotY, float palRotZ) {
        return new Quaternionf().rotateZYX(palRotZ, -palRotY, -palRotX);
    }

    private static Quaternionf toCameraLocalQuat(float palRotX, float palRotY, float palRotZ) {
        return new Quaternionf().rotateZYX(palRotZ, palRotY, palRotX);
    }
}
