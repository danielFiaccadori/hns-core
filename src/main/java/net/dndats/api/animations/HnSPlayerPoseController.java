package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

public class HnSPlayerPoseController extends PlayerAnimationController {

    public final MirrorModifier mirrorModifier;
    public final CombatAlignmentModifier combatModifier;
    public final TwoHandedBobbingModifier bobbingModifier;
    public final LegFreedomModifier legFreedomModifier;
    public boolean wasAttacking = false;
    public ResourceLocation currentPoseAnim = null;
    public final DynamicAttackSpeedModifier speedModifier;

    public HnSPlayerPoseController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> PlayState.CONTINUE);

        this.speedModifier = new DynamicAttackSpeedModifier(1.0F);

        this.mirrorModifier = new MirrorModifier();
        this.mirrorModifier.enabled = false;

        this.addModifierBefore(this.mirrorModifier);
        this.addModifierLast(this.speedModifier);

        this.combatModifier = new CombatAlignmentModifier(player);
        this.addModifierLast(this.combatModifier);

        this.bobbingModifier = new TwoHandedBobbingModifier(player);
        this.addModifierLast(this.bobbingModifier);

        this.legFreedomModifier = new LegFreedomModifier(player);
        this.addModifierLast(this.legFreedomModifier);
    }

    // ─── Head/Leg Alignment for Combat Poses ──────────────────────────────────────

    public static class CombatAlignmentModifier extends AbstractModifier {
        private final AbstractClientPlayer player;
        public boolean enabled;

        public CombatAlignmentModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            if (!enabled) return bone;

            super.get3DTransform(bone);

            String name = bone.getName();
            if (!name.equals("head") && !name.equals("right_leg") && !name.equals("left_leg")) {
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

            var controller = this.getController();
            if (controller == null) return bone;
            var bodyBone = controller.getBone("body");
            float bodyAnimRotY = (bodyBone != null) ? bodyBone.rotY : 0;

            if (name.equals("head")) {
                float targetHeadRot = vanillaYawRad - bodyAnimRotY;
                float maxHeadAngle = (float) Math.toRadians(60);

                bone.setRotY(Mth.clamp(targetHeadRot, -maxHeadAngle, maxHeadAngle));
                bone.setRotX(vanillaPitchRad);
                bone.setRotZ(0);
            }
            else if (!player.isPassenger()) {
                float stiffness = 0.7f;

                float counterRotation = (vanillaYawRad - bodyAnimRotY) * stiffness;

                float maxLegAngle = (float) Math.toRadians(45);
                float clampedLegRot = Mth.clamp(counterRotation, -maxLegAngle, maxLegAngle);
                bone.setRotY(bone.getRotY() + clampedLegRot);
            }

            return bone;
        }
    }

    // ─── Procedural Bobbing for Two-Handed Weapons ────────────────────────────────
    //
    // Quando o jogador segura uma arma TWO_HANDED e está se movendo, a animação
    // customizada de idle anula o balanço natural do vanilla. Este modifier injeta
    // um bobbing matemático MUITO SUTIL nos braços e torso usando ondas senoidais
    // sincronizadas com o walkAnimation do vanilla, dando vida ao upper body sem
    // soltar a arma.
    //
    // A matemática usa:
    //   - walkAnimation.position() → fase contínua (tempo em radianos do ciclo de caminhada)
    //   - walkAnimation.speed()    → intensidade (0 = parado, ~1 = correndo)
    //
    // IMPORTANTE: As amplitudes são INTENCIONALMENTE muito baixas (~0.01-0.03 rad).
    // O efeito deve ser quase imperceptível — apenas um "algo a mais" que o player
    // nota se prestar atenção. Isso evita o look de "estátua deslizando".

    public static class TwoHandedBobbingModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        // ──────────────────────────────────────────────────────────────────
        // TUNING: Ajuste esses valores para controlar a intensidade/frequência.
        // ──────────────────────────────────────────────────────────────────

        // Frequência: multiplicador aplicado à walkAnimation.position().
        // Valores maiores = ciclo mais rápido. O vanilla usa ~1.0 para pernas.
        // Usamos 1.0 para sincronizar perfeitamente com o passo.
        private static final float FREQUENCY = 1.0f;

        // ── Torso ──
        // Pitch (rotX): leve inclinação cíclica para frente/trás ao andar
        private static final float TORSO_PITCH_AMPLITUDE = 0.012f;  // ~0.7 grau
        // Roll (rotZ): micro-oscilação lateral do torso ao balançar o peso
        private static final float TORSO_ROLL_AMPLITUDE  = 0.008f;  // ~0.46 grau

        // ── Braços ──
        // Os dois braços oscilam JUNTOS (não alternados!) para manter a ilusão
        // de segurar um objeto pesado com ambas as mãos.
        // Pitch (rotX): leve subida/descida dos braços com o passo
        private static final float ARM_PITCH_AMPLITUDE   = 0.025f;  // ~1.4 graus
        // Roll (rotZ): micro-oscilação lateral dos braços
        private static final float ARM_ROLL_AMPLITUDE    = 0.008f;  // ~0.46 grau

        // Smoothing: expoente aplicado ao walkSpeed para suavizar entrada/saída.
        // Valores > 1 = onset mais agressivo (fica sutil em velocidades baixas).
        private static final float SPEED_CURVE_EXPONENT  = 1.5f;

        // ──────────────────────────────────────────────────────────────────

        public TwoHandedBobbingModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);

            // Só aplica para armas TWO_HANDED
            if (ItemHelper.getHandedness(player.getMainHandItem()) != WeaponHandedness.TWO_HANDED) {
                return bone;
            }

            // walkAnimation.speed() → 0.0 parado, ~0.6-1.0 correndo
            float walkSpeed = player.walkAnimation.speed();
            if (walkSpeed < 0.01f) return bone; // Parado = sem bobbing

            // Partial ticks suave para interpolação dentro do frame
            // Usa getGameTimeDeltaPartialTick(true) para respeitar pausa
            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);

            // walkAnimation.position() é o acumulador contínuo do ciclo de caminhada.
            // Interpola com partial ticks para eliminar stuttering entre ticks.
            // position() já incorpora o tempo anterior, então basta interpolar com
            // a velocidade atual × partialTicks para um resultado suave sub-frame.
            float walkPos = player.walkAnimation.position(partialTicks);

            // Fase base: converte a posição do walk em radianos para as ondas senoidais.
            // FREQUENCY controla quantos ciclos por "passo" do vanilla.
            float phase = walkPos * FREQUENCY;

            // Intensidade: curva não-linear para que o bob seja quase zero
            // em velocidades baixas e cresça suavemente até a corrida.
            float intensity = (float) Math.pow(Mth.clamp(walkSpeed, 0f, 1f), SPEED_CURVE_EXPONENT);

            String name = bone.getName();

            switch (name) {
                case "torso" -> {
                    // Onda senoidal principal: inclina o torso para frente/trás no ritmo do passo.
                    //   sin(phase) → oscila [-1, +1] sincronizado com o ciclo de caminhada
                    float pitchOffset = (float) Math.sin(phase) * TORSO_PITCH_AMPLITUDE * intensity;

                    // Onda cosseno com metade da frequência: micro-sway lateral
                    //   cos(phase * 0.5) → oscila mais devagar, dando peso orgânico
                    float rollOffset = (float) Math.cos(phase * 0.5f) * TORSO_ROLL_AMPLITUDE * intensity;

                    bone.setRotX(bone.getRotX() + pitchOffset);
                    bone.setRotZ(bone.getRotZ() + rollOffset);
                }

                case "right_arm", "left_arm" -> {
                    // Os braços usam a MESMA fase (sem inversão!) para simular
                    // ambas as mãos segurando uma arma pesada que balança junto.
                    //
                    // sin(phase) → pitch sobe/desce sincronizado com o passo
                    float pitchOffset = (float) Math.sin(phase) * ARM_PITCH_AMPLITUDE * intensity;

                    // cos(phase) → roll lateral, defasado 90° do pitch para
                    // criar um leve movimento elíptico natural
                    float rollOffset = (float) Math.cos(phase) * ARM_ROLL_AMPLITUDE * intensity;

                    bone.setRotX(bone.getRotX() + pitchOffset);
                    bone.setRotZ(bone.getRotZ() + rollOffset);
                }
            }

            return bone;
        }
    }

    // ─── Leg Freedom: Injeta o Walk Cycle do Vanilla nas Pernas ────────────────────
    //
    // Quando uma animação de idle customizada está ativa, o Player Animator SOBRESCREVE
    // completamente o vanilla para qualquer bone com keyframes. Zerando as rotações
    // apenas dá pernas retas — não traz de volta o balanço natural de caminhada.
    //
    // A solução: este modifier calcula MATEMATICAMENTE o walk cycle do vanilla
    // (a mesma fórmula do HumanoidModel.setupAnim) e faz um BLEND suave das
    // rotações da pose de idle para as rotações de caminhada do vanilla.
    //
    // Fórmula do vanilla (HumanoidModel.setupAnim):
    //   rightLeg.xRot = cos(walkPos * 0.6662)              * 1.4 * walkSpeed
    //   leftLeg.xRot  = cos(walkPos * 0.6662 + PI)         * 1.4 * walkSpeed
    //   (leftLeg é defasada 180° — alternância natural de pernas)
    //
    // walkPos  = walkAnimation.position(partialTicks)  — fase contínua do ciclo
    // walkSpeed = walkAnimation.speed()                — intensidade (0 parado, ~1 correndo)

    public static class LegFreedomModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        // ── TUNING ──────────────────────────────────────────────────────────
        // Threshold mínimo de walkSpeed para começar a blendar as pernas.
        private static final float WALK_THRESHOLD = 0.01f;

        // Faixa de blend: walkSpeed entre WALK_THRESHOLD e WALK_THRESHOLD + BLEND_RANGE
        // é interpolada de 0% (idle) a 100% (vanilla walk).
        private static final float BLEND_RANGE = 0.15f;

        // Constantes da fórmula vanilla (HumanoidModel.setupAnim)
        // 0.6662f = frequência do ciclo de caminhada do vanilla
        // 1.4f    = amplitude máxima de rotação das pernas (em radianos)
        private static final float VANILLA_WALK_FREQUENCY = 0.6662f;
        private static final float VANILLA_WALK_AMPLITUDE = 1.4f;
        // ─────────────────────────────────────────────────────────────────────

        public LegFreedomModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);

            String name = bone.getName();
            boolean isRightLeg = name.equals("right_leg");
            boolean isLeftLeg = name.equals("left_leg");
            if (!isRightLeg && !isLeftLeg) {
                return bone;
            }

            // Só faz sentido se uma animação de idle customizada está ativa
            var controller = this.getController();
            if (controller == null) return bone;
            if (controller instanceof HnSPlayerPoseController poseCtrl) {
                if (poseCtrl.currentPoseAnim == null) return bone;
                // Não age se o idle for o default "idle" do mod (que não tem keyframes de pernas)
                ResourceLocation idleLoc = ResourceLocation.fromNamespaceAndPath(
                        "hackersandslashers", "idle");
                if (poseCtrl.currentPoseAnim.equals(idleLoc)) return bone;
            }

            float walkSpeed = player.walkAnimation.speed();
            if (walkSpeed < WALK_THRESHOLD) return bone; // Parado = idle controla as pernas

            // ── Fator de blend suave ──────────────────────────────────────────
            // 0.0 = idle pose completa, 1.0 = vanilla walk cycle completo
            float blendFactor = Mth.clamp(
                    (walkSpeed - WALK_THRESHOLD) / BLEND_RANGE,
                    0f, 1f
            );
            // Easing quadrático para evitar pop visual na transição
            blendFactor = blendFactor * blendFactor;

            // ── Calcular o walk cycle do vanilla ─────────────────────────────
            // Usa partial ticks do CLIENT para interpolação sub-frame suave.
            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            float walkPos = player.walkAnimation.position(partialTicks);

            // Fórmula do HumanoidModel.setupAnim:
            //   cos(walkPos * 0.6662)       para perna direita
            //   cos(walkPos * 0.6662 + PI)  para perna esquerda (180° de fase)
            // Multiplicado pela amplitude vanilla (1.4) e pelo walkSpeed.
            float phase = walkPos * VANILLA_WALK_FREQUENCY;
            float clampedWalkSpeed = Mth.clamp(walkSpeed, 0f, 1f);

            float vanillaRotX;
            if (isRightLeg) {
                vanillaRotX = Mth.cos(phase) * VANILLA_WALK_AMPLITUDE * clampedWalkSpeed;
            } else {
                // Left leg: defasada PI (180°) — quando a direita vai pra frente, a esquerda vai pra trás
                vanillaRotX = Mth.cos(phase + (float) Math.PI) * VANILLA_WALK_AMPLITUDE * clampedWalkSpeed;
            }

            // O vanilla walk cycle só afeta rotX (pitch — frente/trás).
            // rotY e rotZ são zerados para eliminar a pose de combate.
            float vanillaRotY = 0f;
            float vanillaRotZ = 0f;

            // ── Blend: pose de idle → vanilla walk ─────────────────────────
            bone.setRotX(Mth.lerp(blendFactor, bone.getRotX(), vanillaRotX));
            bone.setRotY(Mth.lerp(blendFactor, bone.getRotY(), vanillaRotY));
            bone.setRotZ(Mth.lerp(blendFactor, bone.getRotZ(), vanillaRotZ));

            return bone;
        }
    }

}
