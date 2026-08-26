package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

public class FirstPersonCameraModifier extends AbstractModifier {

    @Override
    public @NotNull PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        var controller = this.getController();
        if (controller instanceof PlayerAnimationController pac) {
            AbstractClientPlayer player = pac.getPlayer();
            Minecraft mc = Minecraft.getInstance();
            
            // Aplica apenas para o jogador local em primeira pessoa
            if (player != null && player == mc.player && mc.options.getCameraType().isFirstPerson()) {
                
                float globalTickDelta = mc.getTimer().getGameTimeDeltaPartialTick(true);
                
                float bodyYaw = Mth.rotLerp(globalTickDelta, player.yBodyRotO, player.yBodyRot);
                float headYaw = player.getViewYRot(globalTickDelta);
                
                float yawDiff = Mth.wrapDegrees(headYaw - bodyYaw);
                float yawDiffRad = (float) Math.toRadians(yawDiff);
                
                float pitchRad = (float) Math.toRadians(player.getXRot());
                
                String name = bone.getName();
                
                // Trava o eixo horizontal (Yaw) e vertical (Pitch) no corpo.
                if (name.equals("body")) {
                    bone.setRotY(bone.getRotY() + yawDiffRad);
                    bone.setRotX(bone.getRotX() + pitchRad);
                    
                    // --- CORREÇÃO DE PIVÔ (EIXO Y e Z) ---
                    // O corpo rotaciona ao redor da cintura/pescoço, mas a câmera está nos olhos.
                    // Para que os braços não "voem" para frente quando olhamos para baixo,
                    // precisamos transladar o corpo na direção oposta ao movimento da rotação.
                    
                    // R é a distância (em pixels/unidades de modelo) entre o pivô de rotação do corpo e a câmera.
                    // Ajuste este valor se sentir que o braço ainda desliza um pouco (tente valores entre 12.0f e 18.0f).
                    float pivotDistance = 15.0f; 
                    
                    float deltaY = pivotDistance * (1.0f - (float)Math.cos(pitchRad));
                    float deltaZ = pivotDistance * (float)Math.sin(pitchRad);
                    
                    // No Blockbench o Y cresce para cima (+). O Z cresce para trás (+).
                    // Ao olhar para baixo, os ombros "mergulham" para frente e para baixo.
                    // Portanto, precisamos puxá-los para CIMA (+Y) e para TRÁS (+Z).
                    
                    // Como a sua matemática no blockbench usou Y positivo (+10), isso prova
                    // que o PAL usa a exata mesma orientação de eixos de posição que o Blockbench!
                    bone.setPosY(bone.getPosY() + deltaY);
                    
                    // O deslocamento Z precisa ser PROJETADO usando o Yaw da câmera.
                    // Se você virar a cabeça para a direita (Yaw), "trás" não é mais o eixo Z global,
                    // e sim uma diagonal composta por X e Z! Sem essa projeção, o braço vai 
                    // "escorregar" para os lados.
                    float adjustedDeltaZ = deltaZ * (float)Math.cos(yawDiffRad);
                    float adjustedDeltaX = deltaZ * (float)Math.sin(yawDiffRad);
                    
                    bone.setPosZ(bone.getPosZ() + adjustedDeltaZ);
                    bone.setPosX(bone.getPosX() + adjustedDeltaX);
                }
                
                // Rotaciona os braços um pouco para fora no eixo Y (opcional para estética de FPS)
                float armOutwardYawRad = (float) Math.toRadians(10.0f); // 10 graus (ajuste se quiser mais/menos)
                
                if (name.equals("right_arm")) {
                    bone.setRotY(bone.getRotY() + armOutwardYawRad); // Gira pra fora
                } else if (name.equals("left_arm")) {
                    bone.setRotY(bone.getRotY() - armOutwardYawRad); // Gira pra fora
                }
            }
        }
        return super.get3DTransform(bone);
    }
}
