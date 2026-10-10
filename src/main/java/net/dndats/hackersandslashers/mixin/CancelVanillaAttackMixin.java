package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.datapacks.enums.ItemCategory;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class CancelVanillaAttackMixin {

    @Unique
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void HnS$cancelAttackIfCooldownLow(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = (Minecraft) (Object) this;
        LocalPlayer player = mc.player;

        if (player == null) return;

        if (player.isBlocking() && ItemHelper.isHoldingCombatItem(player)) {
            hns$triggerCombo();
            cir.setReturnValue(false);
            cir.cancel();
            return;
        }

        if (!ItemHelper.isHoldingCombatItem(player)) {
            return;
        }

        boolean hasAttackSpeed = player.getMainHandItem().getAttributeModifiers().modifiers().stream()
                .anyMatch(entry -> entry.attribute() == net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);

        boolean isPowerAttack = ComboManager.getState(player).isNextAttackPowerAttack;

        if (hasAttackSpeed && !isPowerAttack && player.getAttackStrengthScale(0F) < 1.0F) {
            cir.setReturnValue(false);
            cir.cancel();
            return;
        }

        ItemCategory category = ItemHelper.getItemCategory(player.getMainHandItem());
        boolean isLookingAtBlock = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;

        if (ItemHelper.isHoldingCombatItem(player)) {
            if (category.equals(ItemCategory.WEAPON_TOOL) || category.equals(ItemCategory.TOOL)) {
                if (!isLookingAtBlock) {
                    hns$triggerCombo();
                    player.resetAttackStrengthTicker();
                    cir.setReturnValue(false);
                    cir.cancel();
                }
            } else {
                hns$triggerCombo();
                player.resetAttackStrengthTicker();
                cir.setReturnValue(false);
                cir.cancel();
            }
        }
    }

    @Unique
    private void hns$triggerCombo() {
        Minecraft mc = (Minecraft) (Object) this;
        if (ComboManager.getState(mc.player).isNextAttackPowerAttack) {
            ComboManager.powerAttackBehavior();
            ComboManager.getState(mc.player).isNextAttackPowerAttack = false;
        } else {
            ComboManager.comboBehavior();
        }
    }


}
