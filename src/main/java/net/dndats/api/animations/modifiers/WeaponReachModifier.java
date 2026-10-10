package net.dndats.api.animations.modifiers;

import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

public class WeaponReachModifier extends AbstractModifier {
    private final AbstractClientPlayer player;

    public WeaponReachModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public void setupAnim(AnimationData stateData) {
        super.setupAnim(stateData);

        ClientCombatState state = ComboManager.getState(player);

        // Se não estamos atacando, ou se a janela já passou/não começou, encolhemos
        // suavemente
        if (state.currentMoveId == null || !state.firedInstructions.contains("attack_window_start")
                || state.firedInstructions.contains("attack_window_end")) {
            state.currentWeaponReachScale = Mth.lerp(0.4f, state.currentWeaponReachScale, 0.0f);
            return;
        }

        float start = -1;
        float end = -1;

        net.dndats.hackersandslashers.datapacks.models.MoveDefinition move = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader
                .getMove(state.currentMoveId);
        if (move != null) {
            if (move.attackWindowStart != null && move.attackWindowEnd != null) {
                start = move.attackWindowStart;
                end = move.attackWindowEnd;
            } else if (move.animation != null) {
                String animId = move.animation.replace("hackersandslashers:", "");
                var timeline = net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache
                        .getTimeline(animId);
                if (timeline != null) {
                    for (var entry : timeline.entrySet()) {
                        if ("attack_window_start".equals(entry.getValue()))
                            start = entry.getKey();
                        if ("attack_window_end".equals(entry.getValue()))
                            end = entry.getKey();
                    }
                }
            }
        } else {
            String animId = state.currentMoveId.replace("hackersandslashers:", "");
            var timeline = net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache
                    .getTimeline(animId);
            if (timeline != null) {
                for (var entry : timeline.entrySet()) {
                    if ("attack_window_start".equals(entry.getValue()))
                        start = entry.getKey();
                    if ("attack_window_end".equals(entry.getValue()))
                        end = entry.getKey();
                }
            }
        }

        if (start != -1 && end != -1 && end > start) {
            float current = state.currentAnimationTimeSeconds;
            float progress = (current - start) / (end - start);
            progress = Mth.clamp(progress, 0.0f, 1.0f);

            // Curva Sine: 0.0 no start, 1.0 no meio (pico), 0.0 no end
            float curve = (float) Math.sin(progress * Math.PI);

            double reachAttribute = player
                    .getAttributeValue(net.dndats.hackersandslashers.common.setup.ModAttributes.ATTACK_REACH);
            ItemStack weapon = net.dndats.hackersandslashers.utils.helper.PlayerHelper.getLastAttackItem(player);
            if (weapon == null || weapon.isEmpty()) {
                weapon = player.getMainHandItem();
            }

            float weaponLength = net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache
                    .getAnalysis(weapon).modelLength;
            float maxScaleAddition = 0.0f;
            if (weaponLength > 0.01f) {
                maxScaleAddition = (float) (reachAttribute / weaponLength);
            }

            state.currentWeaponReachScale = maxScaleAddition * curve;
        } else {
            // Fallback (se por acaso a timeline não for lida)
            state.currentWeaponReachScale = Mth.lerp(0.3f, state.currentWeaponReachScale, 0.5f);
        }
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        String name = bone.getName();
        if (name.equals("right_item") || name.equals("left_item")) {
            ClientCombatState state = ComboManager.getState(player);
            if (state.currentWeaponReachScale > 0.001f) {
                boolean isLeftHand = name.equals("left_item");
                boolean shouldScale = true;

                var currentStep = net.dndats.hackersandslashers.utils.helper.PlayerHelper.lastComboStep(player);
                if (currentStep != null && currentStep.usedHand != null) {
                    if (currentStep.usedHand == net.dndats.hackersandslashers.datapacks.enums.UsedHand.RIGHT
                            && isLeftHand) {
                        shouldScale = false;
                    } else if (currentStep.usedHand == net.dndats.hackersandslashers.datapacks.enums.UsedHand.LEFT
                            && !isLeftHand) {
                        shouldScale = false;
                    }
                } else {
                    boolean lastAttackLeft = net.dndats.hackersandslashers.utils.helper.PlayerHelper
                            .wasLastAttackLeftHanded(player);
                    if (lastAttackLeft && !isLeftHand)
                        shouldScale = false;
                    if (!lastAttackLeft && isLeftHand)
                        shouldScale = false;
                }

                if (shouldScale) {
                    // Estica a arma no eixo Y, que é o padrão de comprimento no Minecraft
                    bone.setScaleY(bone.getScaleY() + state.currentWeaponReachScale);
                }
            }
        }

        return bone;
    }
}
