package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.api.helper.AnimationHelper;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketPlaySwingSound;
import net.dndats.hackersandslashers.common.setup.ModSounds;
import net.dndats.hackersandslashers.datapacks.AttackNameParser;
import net.dndats.hackersandslashers.datapacks.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.WeaponHandedness;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

public class ComboManager {

    @OnlyIn(Dist.CLIENT)
    public static void comboBehavior() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null) return;

        if (mc.hitResult == null ||
                mc.hitResult.getType() == HitResult.Type.MISS ||
                mc.hitResult.getType() == HitResult.Type.ENTITY) {

            var mainOverride = ItemHelper.resolvePresetStats(player.getMainHandItem());
            var offOverride  = ItemHelper.resolvePresetStats(player.getOffhandItem());

            boolean mainIsTwoHanded = ItemHelper.getHandedness(player.getMainHandItem()).equals(WeaponHandedness.TWO_HANDED);

            boolean hasMain = mainOverride != null && mainOverride.comboData != null;
            boolean hasOff  = offOverride  != null && offOverride.comboData  != null && !mainIsTwoHanded;

            boolean dualWield = hasMain && hasOff;

            WeaponComboStep step;
            boolean useLeft;
            int comboIndex = PlayerHelper.getComboIndex(player);

            if (dualWield) {

                useLeft = !PlayerHelper.wasLastAttackLeftHanded(player);

                if (useLeft) {
                    int max = offOverride.comboData.combos.size();
                    int idx = comboIndex % max;
                    step = offOverride.comboData.combos.get(idx);
                } else {
                    int max = mainOverride.comboData.combos.size();
                    int idx = comboIndex % max;
                    step = mainOverride.comboData.combos.get(idx);
                }

            } else if (hasMain) {

                useLeft = false;
                int max = mainOverride.comboData.combos.size();
                int idx = comboIndex % max;
                step = mainOverride.comboData.combos.get(idx);

            } else if (hasOff) {

                useLeft = true;
                int max = offOverride.comboData.combos.size();
                int idx = comboIndex % max;
                step = offOverride.comboData.combos.get(idx);

            } else {
                AnimationHelper.playAnimation(player, "hackersandslashers:hnsattack_unarmed_punch");
                return;
            }

            PlayerHelper.setLastHandLeft(player, useLeft);
            PlayerHelper.setLastStep(player, step);

            if (useLeft) {
                PlayerHelper.setLastAttackItem(player, player.getOffhandItem());
            } else {
                PlayerHelper.setLastAttackItem(player, player.getMainHandItem());
            }

            int next = comboIndex + 1;

            int maxComboLength = dualWield
                    ? Math.max(mainOverride.comboData.combos.size(), offOverride.comboData.combos.size())
                    : (hasMain ? mainOverride.comboData.combos.size() : offOverride.comboData.combos.size());

            if (next >= maxComboLength) {
                next = 0;

                float pitch = 0.9f + player.getRandom().nextFloat() * 0.2f;
                player.playSound(ModSounds.COMBO_FINISH.get(), 3.0f, pitch);
            }

            PlayerHelper.setComboIndex(player, next);

            AnimationHelper.playAnimation(player, step.attack);

            PacketDistributor.sendToServer(new C2S_PacketPlaySwingSound(player.getId()));
            handleAttackLogic(player, step);
        }
    }

    public static void handleAttackLogic(LocalPlayer player, WeaponComboStep step) {
        int activeDuration = 3;
        int startDelay = AttackNameParser.getFrameHit(step.attack);

        ItemStack weapon = PlayerHelper.getLastAttackItem(player);

        float attackSpeed = ItemHelper.getAttackSpeed(weapon, player);

        float normalizedSpeed = attackSpeed / 2.0f;

        float hasteFactor = (float) Math.sqrt(step.haste);

        float animSpeed = normalizedSpeed * hasteFactor;

        animSpeed = net.minecraft.util.Mth.clamp(animSpeed, 0.1f, 5f);

        if (animSpeed > 0) {
            startDelay = Math.max(0, (int) (startDelay / animSpeed));
            activeDuration = Math.max(2, (int) (activeDuration / animSpeed));
        }

        BladeTracker.startAttack(player, step.attack, startDelay, activeDuration);
    }

}