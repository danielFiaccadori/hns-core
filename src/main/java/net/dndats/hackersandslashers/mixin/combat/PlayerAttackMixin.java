package net.dndats.hackersandslashers.mixin.combat;

import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AttackContext;
import net.dndats.hackersandslashers.mixin.accessor.AttackStrengthAccessor;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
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

        boolean isHnSWeapon = ItemHelper.resolvePresetStats(player.getMainHandItem()) != null;
        int sweepingValue = PlayerHelper.getLastAttackItem(player).getEnchantmentLevel(ItemHelper.getEnchantmentHolder(player.level(), "sweeping_edge"));

        if (isHnSWeapon) {
            boolean hasImpactSound = AttackContext.getCurrentImpactSounds() != null && !AttackContext.getCurrentImpactSounds().isEmpty();
            if (hasImpactSound) {
                net.dndats.hackersandslashers.impl.combat.mechanics.mobs.ServerMobCombatManager.SUPPRESS_VANILLA_SOUNDS.set(true);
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
                    net.dndats.hackersandslashers.impl.combat.mechanics.mobs.ServerMobCombatManager.SUPPRESS_VANILLA_SOUNDS.remove();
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

            if (ItemHelper.getHandedness(mainHand).equals(WeaponHandedness.TWO_HANDED)) {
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
        return 1.0F;
    }

    @Inject(method = "resetAttackStrengthTicker", at = @At("TAIL"))
    private void HnS$applyComboRhythm(CallbackInfo ci) {

        Player player = (Player)(Object)this;
        WeaponComboStep step = PlayerHelper.lastComboStep(player);

        if (step == null) {
            return;
        }

        float haste = step.haste != null ? step.haste : 1.0f;
        float baseDelay = player.getCurrentItemAttackStrengthDelay();

        float startValue = baseDelay * (1.0f - (1.0f / haste));

        startValue = Mth.clamp(startValue, -baseDelay, baseDelay);

        AttackStrengthAccessor accessor = (AttackStrengthAccessor) player;

        accessor.setAttackStrengthTicker((int) startValue);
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
        Player player = (Player)(Object)this;

        boolean useOffhand = PlayerHelper.wasLastAttackLeftHanded(player);

        ItemStack usedItem = useOffhand ? player.getOffhandItem() : player.getMainHandItem();

        boolean isHnSWeapon = ItemHelper.resolvePresetStats(usedItem) != null;

        if (isHnSWeapon) {
            if (!AttackContext.isHitboxAttack() && !AttackContext.isIsSweepAttack()) {
                ci.cancel();
                return;
            }
        }

        PlayerHelper.setLastAttackItem(player, usedItem);

        if (useOffhand) {
            AttackContext.setOverride(player.getOffhandItem());
        } else {
            AttackContext.setOverride(player.getMainHandItem());
        }
    }

    @Inject(method = "attack", at = @At("TAIL"))
    private void hns$clearAttackContext(Entity target, CallbackInfo ci) {
        AttackContext.clear();
    }

}
