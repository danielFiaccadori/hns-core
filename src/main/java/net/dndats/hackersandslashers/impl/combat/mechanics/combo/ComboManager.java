package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.api.helper.AnimationHelper;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.datapacks.AttackNameParser;
import net.dndats.hackersandslashers.datapacks.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.WeaponHandedness;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverride;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public class ComboManager {

    private static final int MAX_LAST_ATTACK_COMBO_DURATION = 80;
    private static int currentLastAttackComboTicker = 0;

    @OnlyIn(Dist.CLIENT)
    public static void comboBehavior() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null) return;
        if (PlayerHelper.isDodging(player)) return;

        if (mc.hitResult == null ||
                mc.hitResult.getType() == HitResult.Type.MISS ||
                mc.hitResult.getType() == HitResult.Type.ENTITY) {

            var mainOverride = ItemHelper.resolvePresetStats(player.getMainHandItem());
            var offOverride  = ItemHelper.resolvePresetStats(player.getOffhandItem());

            boolean isMainWeapon = ItemHelper.isMeleeWeapon(player.getMainHandItem());
            boolean isOffWeapon  = ItemHelper.isMeleeWeapon(player.getOffhandItem());

            boolean mainIsTwoHanded = ItemHelper.getHandedness(player.getMainHandItem()).equals(WeaponHandedness.TWO_HANDED);

            boolean hasMain = isMainWeapon && mainOverride != null && mainOverride.comboData != null;
            boolean hasOff  = isOffWeapon && offOverride != null && offOverride.comboData  != null && !mainIsTwoHanded && hasMain;

            boolean dualWield = hasMain && hasOff;

            boolean sameStyle = false;
            if (dualWield && mainOverride.weaponStyle != null && offOverride.weaponStyle != null) {
                sameStyle = mainOverride.weaponStyle == offOverride.weaponStyle;
            }

            boolean hasSpecialDualCombo = sameStyle && mainOverride.dualComboData != null && !mainOverride.dualComboData.combos.isEmpty();

            WeaponComboStep step;
            boolean useLeft;
            int comboIndex = PlayerHelper.getComboIndex(player);

            int currentMaxComboLength;

            if (hasSpecialDualCombo) {
                currentMaxComboLength = mainOverride.dualComboData.combos.size();
                int idx = comboIndex % currentMaxComboLength;
                step = mainOverride.dualComboData.combos.get(idx);

                if (step.dualHit != null && step.dualHit) {
                    useLeft = false;
                } else {
                    useLeft = !PlayerHelper.wasLastAttackLeftHanded(player);
                }
            } else if (dualWield) {
                useLeft = !PlayerHelper.wasLastAttackLeftHanded(player);

                currentMaxComboLength = Math.max(mainOverride.comboData.combos.size(), offOverride.comboData.combos.size());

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
                currentMaxComboLength = mainOverride.comboData.combos.size();
                int idx = comboIndex % currentMaxComboLength;
                step = mainOverride.comboData.combos.get(idx);

            } else if (hasOff) {
                useLeft = true;
                currentMaxComboLength = offOverride.comboData.combos.size();
                int idx = comboIndex % currentMaxComboLength;
                step = offOverride.comboData.combos.get(idx);

            } else {
                return;
            }

            PlayerHelper.setLastHandLeft(player, useLeft);
            PlayerHelper.setLastStep(player, step);

            if (useLeft) {
                PlayerHelper.setLastAttackItem(player, player.getOffhandItem());
            } else {
                PlayerHelper.setLastAttackItem(player, player.getMainHandItem());
            }

            float finalAnimSpeed = calculateClampedSpeed(player, step);

            int next = comboIndex + 1;
            if (next >= currentMaxComboLength) {
                next = 0;
            }

            PlayerHelper.setComboIndex(player, next);
            setLastAttackTick(0);

            AnimationHelper.playAnimation(player, step.attack, finalAnimSpeed, useLeft);

            PlayerHelper.playSoundById(player, step.attackSound, 0.75F,
                    Math.clamp(step.haste, 0.8F, 1.2F) + (player.getRandom().nextFloat() - 0.5F) * 0.1F);

            CameraEffects.onAttackTrigger();

            handleAttackLogic(player, step, finalAnimSpeed);
        }
    }

    public static void handleComboReset(ClientTickEvent.Post event) {
        Player player = Minecraft.getInstance().player;

        if (player != null) {
            setLastAttackTick(getLastAttackTick() + 1);

            if (getLastAttackTick() >= getMaxLastAttackTick()) {
                PlayerHelper.setComboIndex(player, 0);
            }
        }
    }

    private static float calculateClampedSpeed(Player player, WeaponComboStep step) {
        ItemStack weapon = PlayerHelper.getLastAttackItem(player);
        float attackSpeed = ItemHelper.getAttackSpeed(weapon, player);

        float normalizedSpeed = attackSpeed / 2.0f;
        float hasteFactor = (float) Math.sqrt(step.haste);
        float rawAnimSpeed = normalizedSpeed * hasteFactor;

        return Mth.clamp(rawAnimSpeed, 0.1f, 2f);
    }

    public static void handleAttackLogic(LocalPlayer player, WeaponComboStep step, float animSpeed) {
        int activeDuration = 3;
        int startDelay = AttackNameParser.getFrameHit(step.attack);


        ItemStack weapon = PlayerHelper.getLastAttackItem(player);
        WeaponStatOverride weaponStats = ItemHelper.resolvePresetStats(weapon);

        float rangeMultiplier = weaponStats != null && weaponStats.attackRange != null ? weaponStats.attackRange : 1;

        if (animSpeed > 0) {
            startDelay = Math.max(0, (int) (startDelay / animSpeed));
            activeDuration = Math.max(2, (int) (activeDuration / animSpeed));
        }

        BladeTracker.startAttack(player, step.attack, startDelay, activeDuration, rangeMultiplier);
    }

    // Helpers

    public static int getMaxLastAttackTick() {
        return MAX_LAST_ATTACK_COMBO_DURATION;
    }

    public static int getLastAttackTick() {
        return currentLastAttackComboTicker;
    }

    public static void setLastAttackTick(int currentLastAttackComboTicker) {
        ComboManager.currentLastAttackComboTicker = currentLastAttackComboTicker;
    }

}