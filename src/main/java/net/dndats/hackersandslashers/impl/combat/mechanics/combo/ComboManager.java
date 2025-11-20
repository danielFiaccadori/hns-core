package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.api.helper.AnimationHelper;
import net.dndats.hackersandslashers.datapacks.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class ComboManager {

    @OnlyIn(Dist.CLIENT)
    public static void comboBehavior() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null) return;

        if (mc.hitResult == null ||
                mc.hitResult.getType() == HitResult.Type.MISS ||
                mc.hitResult.getType() == HitResult.Type.ENTITY) {

            var mainId = BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem());
            var offId  = BuiltInRegistries.ITEM.getKey(player.getOffhandItem().getItem());

            var mainOverride = WeaponStatOverrideLoader.INSTANCE.getOverride(mainId);
            var offOverride  = WeaponStatOverrideLoader.INSTANCE.getOverride(offId);

            boolean hasMain = mainOverride != null && mainOverride.comboData != null;
            boolean hasOff  = offOverride  != null && offOverride.comboData  != null;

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
                AnimationHelper.playAnimation(player, "hackersandslashers:hnsattack_rightswing_rh");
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

            if (next >= maxComboLength) next = 0;

            PlayerHelper.setComboIndex(player, next);

            AnimationHelper.playAnimation(player, step.attack);
        }
    }


}