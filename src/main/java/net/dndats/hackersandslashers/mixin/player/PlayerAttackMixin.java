package net.dndats.hackersandslashers.mixin.player;

import net.dndats.hackersandslashers.datapacks.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.mixin.accessor.AttackStrengthAccessor;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public class PlayerAttackMixin {

    @Inject(method = "resetAttackStrengthTicker", at = @At("TAIL"))
    private void HnS$applyComboRhythm(CallbackInfo ci) {

        Player player = (Player)(Object)this;

        ResourceLocation weaponId = BuiltInRegistries.ITEM.getKey(
                player.getWeaponItem().getItem()
        );

        WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(weaponId);

        if (override == null ||
                override.comboData == null ||
                override.comboData.combos.isEmpty()) {
            return;
        }

        int current = PlayerHelper.getComboIndex(player);
        WeaponComboStep step = override.comboData.combos.get(current);

        float haste = step.haste;
        float baseDelay = player.getCurrentItemAttackStrengthDelay();

        float startValue = baseDelay * (1.0f - (1.0f / haste));

        startValue = Mth.clamp(startValue, -baseDelay * 0.5f, baseDelay * 0.75f);

        AttackStrengthAccessor accessor =
                (AttackStrengthAccessor) player;

        accessor.setAttackStrengthTicker((int) startValue);
    }

}
