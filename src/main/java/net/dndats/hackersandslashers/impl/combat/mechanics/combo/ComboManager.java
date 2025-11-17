package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.api.animations.PlayerAnimator;
import net.dndats.api.helper.AnimationHelper;
import net.dndats.hackersandslashers.datapacks.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class ComboManager {

    @OnlyIn(Dist.CLIENT)
    public static void comboBehavior() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null) return;

        if (mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.MISS || mc.hitResult.getType() == HitResult.Type.ENTITY) {

            ResourceLocation weaponId = BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem());
            WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(weaponId);

            if (override == null ||
                    override.comboData == null ||
                    override.comboData.combos.isEmpty()) {

                AnimationHelper.playAnimation(player, "hackersandslashers:generic_swing_oh");
                return;
            }

            int max = override.comboData.combos.size();
            int current = PlayerHelper.getComboIndex(player);
            current = (current + 1) % max;

            PlayerHelper.setComboIndex(player, current);

            WeaponComboStep step = override.comboData.combos.get(current);

            AnimationHelper.playAnimation(player, step.animation);
        }
    }

}
