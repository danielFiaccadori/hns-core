package net.dndats.hackersandslashers.utils;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.LevelAccessor;

import java.util.Objects;

public class ItemHelper {

    public static void damageBlockWeapon(LivingEntity livingEntity, int amount) {
        if (livingEntity.getOffhandItem().getItem() instanceof SwordItem &&
                livingEntity.getMainHandItem().getItem() instanceof SwordItem) {
            ItemHelper.damageAndDistribute(livingEntity.level(),
                    livingEntity.getMainHandItem(),
                    livingEntity.getOffhandItem(),
                    amount);
        } else {
            ItemHelper.damage(livingEntity.level(),
                    livingEntity.getMainHandItem(),
                    amount);
        }
    }

    private static void damage(LevelAccessor world, ItemStack item, int amount) {
        if (item == null || world == null)
            return;
        if (world instanceof ServerLevel level) {
            item.hurtAndBreak(amount, level, null, stackProvider -> {});
        }
    }

    private static void damageAndDistribute(LevelAccessor world, ItemStack item1, ItemStack item2, int amount) {
        if ((item1 == null || item2 == null) || world == null)
            return;
        if (world instanceof ServerLevel level) {
            item1.hurtAndBreak(amount/2, level, null, stackProvider -> {});
            item2.hurtAndBreak(amount/2, level, null, stackProvider -> {});
        }
    }

    public static boolean isHoldingWeaponItem(Player player) {
        if (player == null) return false;
        ItemStack item = player.getWeaponItem();
        return item.getAttributeModifiers().modifiers().stream()
                .anyMatch(entry -> entry.attribute() == Attributes.ATTACK_SPEED || entry.attribute() == Attributes.ATTACK_DAMAGE)
                && (item.getUseDuration(player) == 0 && item.getUseAnimation() != UseAnim.SPEAR);
    }

    public static boolean isWeaponItem(ItemStack item) {
        return item.getAttributeModifiers().modifiers().stream()
                .anyMatch(entry -> entry.attribute() == Attributes.ATTACK_SPEED || entry.attribute() == Attributes.ATTACK_DAMAGE);
    }

    public static float getAttackSpeed(ItemStack item, Player player) {
        if (item == null) return 0;
        for (var entry : item.getAttributeModifiers().modifiers()) {
            if (entry.attribute() == Attributes.ATTACK_SPEED) {
                double baseAttackSpeed = Objects.requireNonNull(
                        player.getAttribute(Attributes.ATTACK_SPEED)).getBaseValue();
                double additionalAttackSpeed = entry.modifier().amount();
                double finalValue = baseAttackSpeed + additionalAttackSpeed;
                return (float) finalValue;
            }
        }
        return 0;
    }

    public static float getBaseAttackSpeed(ItemStack item) {
        if (item == null) return 0;
        for (var entry : item.getAttributeModifiers().modifiers()) {
            if (entry.attribute() == Attributes.ATTACK_SPEED) {
                return (float) (entry.modifier().amount() + 4f);
            }
        }
        return 0;
    }

    public static float getAttackDamage(ItemStack item, Player player) {
        if (item == null) return 0;
        for (var entry : item.getAttributeModifiers().modifiers()) {
            if (entry.attribute() == Attributes.ATTACK_DAMAGE) {
                return (float) entry.modifier().amount();
            }
        }
        return 0;
    }

    public static String getRegistryName(ItemStack itemStack) {
        return itemStack.getItem().toString().toLowerCase();
    }

}
