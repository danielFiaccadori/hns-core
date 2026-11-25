package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

public class CameraAimModifier extends AbstractModifier {
    private final AbstractClientPlayer player;
    public boolean enabled;

    public CameraAimModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        bone = super.get3DTransform(bone);
        if (!enabled) return bone;

        String name = bone.getName();
        if (!name.equals("right_arm") && !name.equals("left_arm") && !name.equals("body") && !name.equals("torso")) {
            return bone;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || mc.screen != null) return bone;

        float globalTickDelta = mc.getTimer().getGameTimeDeltaPartialTick(true);

        float bodyYaw = Mth.lerp(globalTickDelta, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.lerp(globalTickDelta, player.yHeadRotO, player.yHeadRot);
        float headPitch = Mth.lerp(globalTickDelta, player.xRotO, player.getXRot());

        float yawDiff = Mth.wrapDegrees(headYaw - bodyYaw);
        float vanillaYawRad = (float) Math.toRadians(yawDiff);
        float vanillaPitchRad = (float) Math.toRadians(headPitch);

        if (name.equals("body")) {
            bone.rotY += vanillaYawRad * 0.25f;
        } else if (name.equals("torso")) {
            // Rotação horizontal (Yaw) sutil para acompanhar a câmera
            float maxTorsoYaw = (float) Math.toRadians(25.0f); // Limite de 25 graus
            float torsoYaw = Mth.clamp(vanillaYawRad * 0.35f, -maxTorsoYaw, maxTorsoYaw);
            bone.rotY += torsoYaw;
        } else if (name.equals("right_arm")) {
            bone.rotX += vanillaPitchRad;
            bone.rotY += vanillaYawRad;

            // Esquerda (yaw < 0): move para frente (-Z)
            // Direita (yaw > 0): move para trás (+Z)
            bone.setPosZ(bone.getPosZ() + vanillaYawRad * 3.0f);

            // Cima (pitch < 0): rotaciona para dentro no eixo Z (roll)
            // Ajustado: Invertido o sinal para fechar os braços em vez de abrir
            bone.rotZ -= vanillaPitchRad * 0.4f;
        } else if (name.equals("left_arm")) {
            bone.rotX += vanillaPitchRad;
            // Um pouco mais de rotação Y no braço esquerdo para acompanhar a puxada
            bone.rotY += vanillaYawRad * 1.2f;

            // Esquerda (yaw < 0): move para trás (+Z)
            // Direita (yaw > 0): move para frente (-Z)
            bone.setPosZ(bone.getPosZ() - vanillaYawRad * 3.0f);

            // Cima (pitch < 0): rotaciona para dentro no eixo Z (roll inverso do direito)
            // Ajustado: Invertido o sinal para fechar os braços em vez de abrir
            bone.rotZ += vanillaPitchRad * 0.4f;
        }

        return bone;
    }
}
