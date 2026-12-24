package net.dndats.hackersandslashers.mixin.combat;

import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AttackContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.mobs.ServerMobCombatManager;
import net.dndats.hackersandslashers.impl.manager.SynergyManager;
import net.dndats.hackersandslashers.mixin.accessor.AttackStrengthAccessor;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.damagesource.DamageSource;

@Mixin(Player.class)
public class PlayerAttackMixin {

    @Redirect(
            method = "attack(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"
            )
    )
    private boolean hns$interceptDamage(Entity target, DamageSource source, float amount) {
        Player player = (Player) (Object) this;

        if (EntityHelper.isDecorativeOrNonCombatEntity(target)) {
            return target.hurt(source, amount);
        }

        boolean isHnSWeapon = ItemHelper.resolveScriptStats(player.getMainHandItem()) != null;
        int sweepingValue = PlayerHelper.getLastAttackItem(player).getEnchantmentLevel(ItemHelper.getEnchantmentHolder(player.level(), "sweeping_edge"));

        if (isHnSWeapon) {
            boolean hasImpactSound = AttackContext.getCurrentImpactSounds() != null && !AttackContext.getCurrentImpactSounds().isEmpty();
            if (hasImpactSound) {
                ServerMobCombatManager.SUPPRESS_VANILLA_SOUNDS.set(true);
            }
            try {
                if (AttackContext.isHitboxAttack()) {
                    return target.hurt(source, amount);
                } else if (AttackContext.isIsSweepAttack()){
                    return target.hurt(source, amount * (sweepingValue * 0.25F));
                } else {
                    return false;
                }
            } finally {
                if (hasImpactSound) {
                    ServerMobCombatManager.SUPPRESS_VANILLA_SOUNDS.remove();
                }
            }
        }

        return target.hurt(source, amount);
    }

    @Inject(method = "getItemBySlot", at = @At("HEAD"), cancellable = true)
    private void hns$blockOffhandIfTwoHanded(EquipmentSlot slot, CallbackInfoReturnable<ItemStack> cir) {
        if (slot == EquipmentSlot.OFFHAND) {
            Player player = (Player) (Object) this;

            ItemStack mainHand = player.getInventory().getSelected();

            if (ItemHelper.getHandedness(mainHand).equals(WeaponHandedness.TWO_HANDED)
                    || SynergyHelper.hasPairedWeapon(mainHand)) {
                cir.setReturnValue(ItemStack.EMPTY);
            }
        }
    }

    @Redirect(
            method = "attack(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Player;getAttackStrengthScale(F)F"
            )
    )
    private float alwaysFullAttackStrength(Player instance, float partialTicks) {
        return ItemHelper.usesScriptedAttackCooldown(instance)
                ? 1.0F
                : instance.getAttackStrengthScale(partialTicks);
    }

    @Inject(method = "resetAttackStrengthTicker", at = @At("HEAD"), cancellable = true)
    private void hns$preventResetForCombatItem(CallbackInfo ci) {
        Player player = (Player) (Object) this;
        if (ItemHelper.usesScriptedAttackCooldown(player)) {
            AttackStrengthAccessor accessor = (AttackStrengthAccessor) player;
            accessor.setAttackStrengthTicker((int) Math.ceil(player.getCurrentItemAttackStrengthDelay()));
            ci.cancel();
        }
    }

    @Inject(method = "getAttackStrengthScale", at = @At("HEAD"), cancellable = true)
    private void hns$forceFullAttackStrengthScale(float adjustTicks, CallbackInfoReturnable<Float> cir) {
        Player player = (Player) (Object) this;
        if (ItemHelper.usesScriptedAttackCooldown(player)) {
            cir.setReturnValue(1.0F);
        }
    }

    @Inject(method = "getWeaponItem", at = @At("HEAD"), cancellable = true)
    private void hns$overrideWeaponItem(CallbackInfoReturnable<ItemStack> cir) {
        ItemStack override = AttackContext.getOverride();
        if (override != null) {
            cir.setReturnValue(override);
        }
    }

    @ModifyVariable(
            method = "attack(Lnet/minecraft/world/entity/Entity;)V",
            at = @At("STORE"),
            ordinal = 3
    )
    private boolean hns$disableVanillaSweeping(boolean originalIsSweeping) {
        Player player = (Player) (Object) this;

        PlayerHelper.lastComboStep(player);

        return false;
    }

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void hns$chooseAttackHand(Entity target, CallbackInfo ci) {
        Player player = (Player) (Object) this;

        boolean allowOffhandSwap = AttackContext.isHitboxAttack()
                || (PlayerHelper.wasLastAttackLeftHanded(player) && ItemHelper.usesScriptedAttackCooldown(player));
        boolean useOffhand = AttackContext.isHitboxAttack()
                ? AttackContext.isOffhand()
                : allowOffhandSwap;
        boolean isPairedSecondary = useOffhand && SynergyHelper.hasPairedWeapon(player.getMainHandItem());
        ItemStack usedItem = isPairedSecondary
                ? SynergyHelper.getSecondaryWeaponCopy(player.getMainHandItem())
                : SynergyHelper.getWeaponForHand(player, useOffhand);

        boolean isHnSWeapon = ItemHelper.resolveScriptStats(usedItem) != null;

        if (isHnSWeapon && !EntityHelper.isDecorativeOrNonCombatEntity(target)) {
            if (!AttackContext.isHitboxAttack() && !AttackContext.isIsSweepAttack()) {
                ci.cancel();
                return;
            }
        }

        PlayerHelper.setLastAttackItem(player, usedItem);
        AttackContext.setPairedSecondaryAttack(isPairedSecondary);
        AttackContext.setOverride(usedItem);
    }

    @Redirect(
            method = "attack(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Player;setItemInHand(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"
            )
    )
    private void hns$guardPairedSecondaryBreak(Player instance, InteractionHand hand, ItemStack stack) {
        if (AttackContext.isPairedSecondaryAttack() && hand == InteractionHand.OFF_HAND) {
            return;
        }
        instance.setItemInHand(hand, stack);
    }

    @Inject(method = "attack", at = @At("TAIL"))
    private void hns$clearAttackContext(Entity target, CallbackInfo ci) {
        if (AttackContext.isPairedSecondaryAttack()) {
            Player player = (Player) (Object) this;
            ItemStack updatedSecondary = AttackContext.getOverride();
            ItemStack mainHand = player.getMainHandItem();
            if (!player.level().isClientSide() && SynergyHelper.hasPairedWeapon(mainHand)) {
                SynergyManager.updateSecondaryWeapon(mainHand, prev -> updatedSecondary);
                if (updatedSecondary == null || updatedSecondary.isEmpty()) {
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.ITEM_BREAK, player.getSoundSource(), 0.8F, 0.8F + player.level().random.nextFloat() * 0.4F);
                }
            }
        }
        AttackContext.clear();
    }

}
