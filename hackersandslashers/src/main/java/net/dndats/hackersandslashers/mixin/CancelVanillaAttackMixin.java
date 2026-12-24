package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.unarmed.UnarmedCombatManager;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.EntityHitResult;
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

        if (PlayerHelper.isGuarding(player) && ItemHelper.isHoldingCombatItem(player)) {
            hns$triggerCombo();
            cir.setReturnValue(false);
            cir.cancel();
            return;
        }

        if (!ItemHelper.canComboSystemHandleAttack(player)) {
            if (UnarmedCombatManager.handleClientStartAttack(player, mc.hitResult)) {
                cir.setReturnValue(false);
                cir.cancel();
            }
            return;
        }

        ItemCategory category = ItemHelper.getItemCategory(player.getMainHandItem());
        if (category == null) {
            return;
        }
        boolean isLookingAtBlock = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
        Entity lookingAtEntity = mc.hitResult instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
        boolean isLookingAtDecorative = EntityHelper.isDecorativeOrNonCombatEntity(lookingAtEntity);

        if (ItemHelper.isHoldingCombatItem(player)) {
            if (isLookingAtDecorative) {
                // Let vanilla handle interaction/breaking for decorative or non-combat entities
                ClientCombatState state = ComboManager.getState(player);
                if (state.currentMoveId != null || state.attackSlowdownTicks > 0) {
                    Animator.cancelAnimation(player, PlayerAnimator.ATTACK_LAYER);
                    BladeTracker.forceStopAttack();
                    state.currentMoveId = null;
                    state.attackSlowdownTicks = 0;
                }
                if (state.isPowerAttackCharging) {
                    Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);
                    state.resetCharge();
                }
                return;
            }

            boolean isPowerAttack = ComboManager.getState(player).isNextAttackPowerAttack;

            if (category.equals(ItemCategory.WEAPON_TOOL) || category.equals(ItemCategory.TOOL)) {
                if (!isLookingAtBlock || isPowerAttack) {
                    hns$triggerCombo();
                    cir.setReturnValue(false);
                    cir.cancel();
                }
            } else {
                hns$triggerCombo();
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
