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
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import net.minecraft.world.phys.Vec3;


public class HnSPlayerPoseController extends PlayerAnimationController {

    public final MirrorModifier mirrorModifier;
    public final CombatAlignmentModifier combatModifier;
    public final TwoHandedBobbingModifier bobbingModifier;
    public final LegFreedomModifier legFreedomModifier;
    public final WeaponInertiaModifier inertiaModifier;
    public final CameraAimModifier aimModifier;
    public final PlayerBreathingModifier breathingModifier;
    public final SprintArmBobModifier sprintArmBobModifier;
    public boolean wasAttacking = false;
    public ResourceLocation currentPoseAnim = null;
    public ItemStack lastMainHandItem = ItemStack.EMPTY;
    public final DynamicAttackSpeedModifier speedModifier;

    public final ArmSwingModifier armSwingModifier;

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

        this.armSwingModifier = new ArmSwingModifier(player);
        this.addModifierLast(this.armSwingModifier);
        
        this.aimModifier = new CameraAimModifier(player);
        this.addModifierLast(this.aimModifier);

        this.inertiaModifier = new WeaponInertiaModifier(player);
        this.addModifierLast(this.inertiaModifier);

        this.addModifierLast(new RidingModifier(player));

        this.breathingModifier = new PlayerBreathingModifier(player);
        this.addModifierLast(this.breathingModifier);

        this.sprintArmBobModifier = new SprintArmBobModifier(player);
        this.addModifierLast(this.sprintArmBobModifier);
        this.addModifierLast(new AnimationSoundModifier(() -> this.currentPoseAnim, () -> this.speedModifier.getDynamicSpeed()));
    }

    // ─── Camera Aim Modifier for Bows / Ranged Weapons ────────────────────────────

    public static class CameraAimModifier extends AbstractModifier {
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
            if (!name.equals("right_arm") && !name.equals("left_arm") && !name.equals("body")) {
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

    // ─── Head/Leg Alignment for Combat Poses ──────────────────────────────────────

    public static class CombatAlignmentModifier extends AbstractModifier {
        private final AbstractClientPlayer player;
        public boolean enabled;

        public CombatAlignmentModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            bone = super.get3DTransform(bone);
            if (!enabled) return bone;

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

    // ─── Riding Modifier: Fix Legs when Mounted ───────────────────────────────
    
    public static class RidingModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        public RidingModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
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

            // Partial ticks suave para interpolação dentro do frame
            // Usa getGameTimeDeltaPartialTick(true) para respeitar pausa
            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);

            // walkAnimation.speed(partialTicks) → suaviza a intensidade entre ticks
            float walkSpeed = player.walkAnimation.speed(partialTicks);
            if (walkSpeed < 0.01f) return bone; // Parado = sem bobbing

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

            // Usa partial ticks do CLIENT para interpolação sub-frame suave.
            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);

            float walkSpeed = player.walkAnimation.speed(partialTicks);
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

    // ─── Procedural Weapon Inertia ─────────────────────────────────────────────
    //
    // Adiciona "peso" à arma movendo os braços proceduralmente de acordo com a
    // inércia do jogador (velocidade de movimento).
    
    public static class WeaponInertiaModifier extends AbstractModifier {
        private final AbstractClientPlayer player;
        
        // Multiplicadores ajustáveis para a força do efeito
        private static final float FORWARD_MULTIPLIER = 0.8f;
        private static final float VERTICAL_MULTIPLIER = 0.4f;

        private float targetPitch = 0f;
        private float lastTargetPitch = 0f;
        private int lastTickCount = -1;

        public WeaponInertiaModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);

            String name = bone.getName();
            boolean isRightArm = name.equals("right_arm");
            boolean isLeftArm = name.equals("left_arm");

            if (!isRightArm && !isLeftArm) return bone;

            boolean isTwoHanded = ItemHelper.getHandedness(player.getMainHandItem()) == WeaponHandedness.TWO_HANDED;
            boolean hasMainHandMelee = ItemHelper.isMeleeWeapon(player.getMainHandItem());
            boolean hasOffHandMelee = ItemHelper.isMeleeWeapon(player.getOffhandItem());

            // A inércia atua apenas nos braços que estão segurando uma arma
            boolean shouldAffectRight = (hasMainHandMelee && !isTwoHanded) || isTwoHanded;
            boolean shouldAffectLeft = hasOffHandMelee || isTwoHanded;

            if (isRightArm && !shouldAffectRight) return bone;
            if (isLeftArm && !shouldAffectLeft) return bone;

            // Atualiza os alvos apenas 1 vez por game tick (20 TPS)
            if (player.tickCount != lastTickCount) {
                lastTickCount = player.tickCount;
                this.lastTargetPitch = this.targetPitch;

                // Pega a velocidade real do último tick (já suavizada pela física do jogo)
                double dx = player.getX() - player.xo;
                double dy = player.getY() - player.yo;
                double dz = player.getZ() - player.zo;

                // Extrai a velocidade puramente frontal (dot product da velocidade horizontal com o vetor de visão)
                Vec3 look = player.getLookAngle();
                double lookLength = Math.sqrt(look.x * look.x + look.z * look.z);
                double forwardSpeed = 0;
                
                if (lookLength > 0.001) {
                    double normX = look.x / lookLength;
                    double normZ = look.z / lookLength;
                    forwardSpeed = (dx * normX + dz * normZ);
                }

                // pitchOffset positivo = braço gira para baixo/trás
                // pitchOffset negativo = braço gira para cima/frente
                float pitchOffset = (float) (forwardSpeed * FORWARD_MULTIPLIER + dy * VERTICAL_MULTIPLIER);
                
                // Limita a rotação máxima para não quebrar o braço (aprox 34 graus)
                this.targetPitch = Mth.clamp(pitchOffset, -0.6f, 0.6f);
            }

            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            float interpolatedPitch = Mth.lerp(partialTicks, this.lastTargetPitch, this.targetPitch);

            bone.setRotX(bone.getRotX() + interpolatedPitch);

            return bone;
        }
    }

    // ─── Player Breathing Modifier ─────────────────────────────────────────────
    //
    // Replica o ritmo do sway de idle dos braços do vanilla para o torso do
    // personagem. Ocorre apenas quando o jogador está quase/completamente parado.
    
    public static class PlayerBreathingModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        // Frequências do vanilla
        private static final float BREATH_FREQ = 0.067f;
        private static final float BREATH_AMPLITUDE = 0.02f;

        public PlayerBreathingModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);

            String name = bone.getName();
            if (!name.equals("torso") && !name.equals("right_arm") && !name.equals("left_arm")) {
                return bone;
            }

            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            float walkSpeed = player.walkAnimation.speed(partialTicks);
            
            // Só aplica o efeito quando o jogador estiver parado
            if (walkSpeed > 0.05f) {
                return bone;
            }

            float ageInTicks = player.tickCount + partialTicks;

            if (name.equals("torso")) {
                float pitchOffset = Mth.sin(ageInTicks * BREATH_FREQ) * BREATH_AMPLITUDE;
                bone.setRotX(bone.getRotX() + pitchOffset);
            } else {
                WeaponHandedness handedness = ItemHelper.getHandedness(player.getMainHandItem());
                boolean isTwoHanded = handedness == WeaponHandedness.TWO_HANDED;
                
                // Reduz o balanço se estiver segurando uma arma pesada (two-handed)
                float multiplier = isTwoHanded ? 0.35f : 1.0f;
                
                // Sway clássico do vanilla para os braços no idle
                float armZRot = (Mth.cos(ageInTicks * 0.09f) * 0.05f + 0.05f) * multiplier;
                float armXRot = Mth.sin(ageInTicks * 0.067f) * 0.05f * multiplier;

                if (name.equals("right_arm")) {
                    bone.setRotZ(bone.getRotZ() + armZRot);
                    bone.setRotX(bone.getRotX() + armXRot);
                } else if (name.equals("left_arm")) {
                    bone.setRotZ(bone.getRotZ() - armZRot); // Espelha o movimento pro braço esquerdo
                    bone.setRotX(bone.getRotX() - armXRot);
                }
            }

            return bone;
        }
    }

    // ─── Sprint Arm Bob Modifier ─────────────────────────────────────────────
    //
    // Adiciona um balanço vertical suave e uma leve abertura lateral nos braços
    // enquanto o jogador está correndo (sprintando).
    
    public static class SprintArmBobModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        // Frequência do ciclo de corrida
        private static final float FREQUENCY = 1.0f;
        
        // Amplitudes
        private static final float PITCH_AMPLITUDE = 0.08f; // Cima/baixo
        private static final float ROLL_AMPLITUDE = 0.04f;  // Abertura lateral

        public SprintArmBobModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);

            if (!player.isSprinting()) {
                return bone;
            }

            String name = bone.getName();
            boolean isRightArm = name.equals("right_arm");
            boolean isLeftArm = name.equals("left_arm");

            if (!isRightArm && !isLeftArm) {
                return bone;
            }

            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            float walkPos = player.walkAnimation.position(partialTicks);
            float phase = walkPos * FREQUENCY;

            // sin(phase) para o balanço de cima/baixo
            float pitchOffset = Mth.sin(phase) * PITCH_AMPLITUDE;
            
            // cos(phase) defasado para criar a leve abertura/fechamento orgânico
            float rollOffset = Mth.cos(phase) * ROLL_AMPLITUDE;

            if (isRightArm) {
                bone.setRotX(bone.getRotX() + pitchOffset);
                bone.setRotZ(bone.getRotZ() + rollOffset);
            } else {
                bone.setRotX(bone.getRotX() + pitchOffset);
                // Inverte o roll para o braço esquerdo para que ambos abram/fechem juntos
                bone.setRotZ(bone.getRotZ() - rollOffset);
            }

            return bone;
        }
    }

}
