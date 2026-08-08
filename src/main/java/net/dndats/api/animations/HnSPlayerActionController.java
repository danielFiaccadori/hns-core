package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AdjustmentModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.enums.PlayState;
import com.zigythebird.playeranimcore.math.Vec3f;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.Optional;

public class HnSPlayerActionController extends PlayerAnimationController {

    public final DynamicAttackSpeedModifier speedModifier;
    public final MirrorModifier mirrorModifier;
    public net.minecraft.resources.ResourceLocation currentAnim = null;

    public HnSPlayerActionController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> {

            return PlayState.CONTINUE;
        });

        AdjustmentModifier adjustmentModifier = new AdjustmentModifier((partName) -> {
            float rotX = 0;
            float rotY = 0;
            float rotZ = 0;

            float pitch = player.getXRot();
            float pitchRad = (float) Math.toRadians(pitch);

            float bodyBend = 0.05F;
            float torsoBend = 0.05F;

            float spineTotalRotation = (pitchRad * bodyBend) + (pitchRad * torsoBend);

            net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState state = net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager.getState(player);
            float targetCharge = state.isPowerAttackCharging ? 1.0f : 0.0f;
            
            // Only update the blend weight once per entity render to avoid super-speed lerping
            if (partName.equals("body")) {
                state.chargeBlendWeight = net.minecraft.util.Mth.lerp(0.15f, state.chargeBlendWeight, targetCharge);
            }
            float cw = state.chargeBlendWeight;
            
            // Dobramento dinâmico baseado na câmera (pitchRad)
            // Se olha para cima (pitch negativo), dynamicLean é negativo.
            float dynamicLean = cw * pitchRad; 

            switch (partName) {
                case "body" -> {
                    rotX = (pitchRad * bodyBend) + (dynamicLean * 0.3f);
                }

                case "torso" -> {
                    rotX = (pitchRad * torsoBend) + (dynamicLean * 0.3f);
                }

                case "right_arm", "left_arm" -> {
                    // Mantenha os braços "retinhos" em relação à pose (ignora o pitch da câmera)
                    rotX = net.minecraft.util.Mth.lerp(cw, pitchRad - spineTotalRotation, 0f);
                    rotY = 0;
                    rotZ = 0;
                }

                case "head" -> {
                    // A cabeça precisa compensar o exagero do torso para continuar olhando para o crosshair
                    rotX = (pitchRad - spineTotalRotation) - (dynamicLean * 0.6f);
                }

                case "right_leg", "left_leg" -> {
                    if (pitch > 0) {
                        rotX = -pitchRad * 0.30F; // Comportamento normal olhando para baixo
                    } else {
                        rotX = 0;
                    }
                    // Pernas vão para trás quando olha para cima (pitch negativo -> dynamicLean negativo -> rotX positivo)
                    rotX -= dynamicLean * 0.5f;
                }

                default -> {
                    return Optional.empty();
                }
            }

            return Optional.of(new AdjustmentModifier.PartModifier(
                    new Vec3f(rotX, rotY, rotZ),
                    new Vec3f(0, 0, 0),
                    new Vec3f(0, 0, 0)
            ));
        });

        this.addModifierBefore(adjustmentModifier);

        this.speedModifier = new DynamicAttackSpeedModifier(1.0F);
        this.mirrorModifier = new MirrorModifier();

        this.mirrorModifier.enabled = false;

        this.addModifierLast(this.speedModifier);
        this.addModifierBefore(this.mirrorModifier);

        this.addModifierLast(new RidingLegBlocker(player));
    }

    public static class RidingLegBlocker extends AbstractModifier {
        private final AbstractClientPlayer player;

        public RidingLegBlocker(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public com.zigythebird.playeranimcore.bones.PlayerAnimBone get3DTransform(@org.jetbrains.annotations.NotNull com.zigythebird.playeranimcore.bones.PlayerAnimBone bone) {
            super.get3DTransform(bone);
            
            if (!player.isPassenger()) return bone;

            String name = bone.getName();
            if (name.equals("right_leg")) {
                bone.setRotX(-1.4137167F);
                bone.setRotY(0.31415927F);
                bone.setRotZ(0.07853982F);
            } else if (name.equals("left_leg")) {
                bone.setRotX(-1.4137167F);
                bone.setRotY(-0.31415927F);
                bone.setRotZ(-0.07853982F);
            }

            return bone;
        }
    }

    @Override
    public boolean replaceAnimationWithFade(com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier fadeModifier, net.minecraft.resources.ResourceLocation resourceLocation) {
        this.currentAnim = resourceLocation;
        return super.replaceAnimationWithFade(fadeModifier, resourceLocation);
    }
}
