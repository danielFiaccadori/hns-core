package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.joml.Vector4f;

// Em BladeTracker.java
@OnlyIn(Dist.CLIENT)
public class BladeTracker {

    private static Vec3 lastPos = null;
    private static Vec3 currentPos = null;

    // --- AJUSTES FINOS ---
    // 1. Ajuste do Ombro até a Mão (Valores aproximados do Steve)
    // X negativo = para a direita do boneco | Y positivo = para baixo (direção da mão)
    private static final float HAND_OFFSET_X = -0.3125f; // Move do centro p/ ombro direito
    private static final float HAND_OFFSET_Y = 0.65f;    // Desce do ombro até a mão
    private static final float HAND_OFFSET_Z = 0.0f;

    // 2. Ajuste da Mão até a Ponta da Espada
    // Depende do tamanho da sua arma no HnS
    private static final float BLADE_TIP_X = 1.0f;
    private static final float BLADE_TIP_Y = 1.0f;
    private static final float BLADE_TIP_Z = 1.2f;     // 1.2 blocos para frente (ponta)

    public static void update(LocalPlayer player, float partialTick) {
        var renderer = (net.minecraft.client.renderer.entity.player.PlayerRenderer)
                Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        var model = renderer.getModel();

        PoseStack ps = new PoseStack();

        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 playerPos = player.getPosition(partialTick);
        Vec3 vecFromCam = playerPos.subtract(cam);

        ps.translate(vecFromCam.x, vecFromCam.y, vecFromCam.z);

        // Rotação do Corpo
        float bodyRot = net.minecraft.util.Mth.lerp(partialTick, player.yBodyRotO, player.yBodyRot);
        ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180 - bodyRot));

        // Aplica transformações do esqueleto
        model.body.translateAndRotate(ps);       // Vai para o Torso
        model.rightArm.translateAndRotate(ps);   // Vai para o Pivô do Ombro Direito

        // --- CALIBRAGEM ---

        // Passo 1: Do Ombro para a Mão
        // Se estiver muito para a esquerda, diminua o X (ex: -0.4)
        // Se estiver muito para cima, aumente o Y (ex: 0.8)
        ps.translate(HAND_OFFSET_X, HAND_OFFSET_Y, HAND_OFFSET_Z);

        // Passo 2: Gira o item (Opcional, se a espada estiver torta na mão)
        // Geralmente itens na mão são rotacionados um pouco no eixo X
        ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90.0f));

        // Passo 3: Da Mão para a Ponta da Espada
        // Aumente o Z se a espada for longa
        ps.translate(BLADE_TIP_X, BLADE_TIP_Y, BLADE_TIP_Z);

        // ------------------

        Matrix4f mat = ps.last().pose();
        Vector4f p = new Vector4f(0, 0, 0, 1).mul(mat);

        Vec3 world = new Vec3(
                p.x() + cam.x,
                p.y() + cam.y,
                p.z() + cam.z
        );

        lastPos = currentPos;
        currentPos = world;

        if (lastPos != null)
            DebugManager.addDebugLine(lastPos, currentPos, 10);
    }
}