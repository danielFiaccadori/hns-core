package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.datapacks.*;
import net.dndats.hackersandslashers.impl.tooltips.WeaponWeight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;

import java.util.Objects;

public class ItemHelper {

    private static final float BASE_ATTACK_SPEED_ADJUSTMENT = 4.0f;

    // Damage Methods

    public static void damageBlockWeapon(LivingEntity livingEntity, int amount) {
        if (livingEntity == null) return;

        ItemStack mainHand = livingEntity.getMainHandItem();
        ItemStack offHand = livingEntity.getOffhandItem();

        if (mainHand.getItem() instanceof SwordItem && offHand.getItem() instanceof SwordItem) {
            damageAndDistribute(livingEntity.level(), mainHand, offHand, amount);
        } else {
            damage(livingEntity.level(), mainHand, amount);
        }
    }

    private static void damage(LevelAccessor world, ItemStack item, int amount) {
        if (isNullOrInvalid(world, item)) return;

        if (world instanceof ServerLevel level) {
            SoundEvent breakSound = item.getBreakingSound();

            item.hurtAndBreak(amount, level, null, stackProvider -> {});
            level.playSound(null, BlockPos.ZERO, breakSound, SoundSource.PLAYERS, 1.0f, 1.0f);
        }
    }

    private static void damageAndDistribute(LevelAccessor world, ItemStack item1, ItemStack item2, int amount) {
        if (isNullOrInvalid(world, item1) || isNullOrInvalid(world, item2)) return;

        if (world instanceof ServerLevel level) {
            int halfAmount = amount / 2;
            item1.hurtAndBreak(halfAmount, level, null, stackProvider -> {});
            item2.hurtAndBreak(halfAmount, level, null, stackProvider -> {});
        }
    }

    private static boolean isNullOrInvalid(LevelAccessor world, ItemStack item) {
        return world == null || item == null || item.isEmpty();
    }

    // Item Checks

    public static boolean isHoldingParryItem(Player player) {
        if (player == null) return false;

        ItemStack item = player.getWeaponItem();

        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item.getItem());
        WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(id);

        if (override != null) {
            if (override.parryCooldown != null && override.parryCooldown == 0) {
                return false;
            }
        }

        if (item.getItem() instanceof HoeItem
                || item.getItem() instanceof PickaxeItem
                || item.getItem() instanceof ShovelItem) {
            return false;
        }

        boolean isUsable = switch (item.getUseAnimation()) {
            case BOW, CROSSBOW, DRINK, EAT, SPEAR, BLOCK -> true;
            default -> false;
        };

        return item.getAttributeModifiers().modifiers().stream()
                .anyMatch(entry -> entry.attribute() == Attributes.ATTACK_SPEED || entry.attribute() == Attributes.ATTACK_DAMAGE)
                && !isUsable;
    }

    // HANDLES DATA-DRIVEN WEAPON TYPE

    public static WeaponStatOverride resolvePresetStats(ItemStack stack) {
        if (stack.isEmpty()) return null;

        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());

        WeaponStatOverride specific = WeaponStatOverrideLoader.INSTANCE.getOverride(id);
        if (specific != null) return specific;

        WeaponStyle style = WeaponStyle.identify(stack);
        return WeaponPresetManager.getPreset(style);
    }

    public static boolean isSameStyle(ItemStack stack1, ItemStack stack2) {
        if (stack1.isEmpty() || stack2.isEmpty()) return false;
        return WeaponStyle.identify(stack1).equals(WeaponStyle.identify(stack2));
    }

    public static WeaponHandedness getHandedness(ItemStack stack) {
        if (stack.isEmpty()) return WeaponHandedness.ONE_HANDED;

        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(id);

        if (override != null && override.handedness != null) {
            return override.handedness;
        }

        WeaponStyle style = WeaponStyle.identify(stack);

        if (style != WeaponStyle.UNKNOWN) {
            return style.getHandedness();
        }

        return WeaponHandedness.ONE_HANDED;
    }

    public static WeaponWeight getWeaponWeight(Player player, ItemStack itemStack) {
        if (ItemHelper.getAttackSpeed(itemStack, player) >= 2.25) {
            return WeaponWeight.LIGHT;
        }
        if (ItemHelper.getAttackSpeed(itemStack, player) >= 1.5) {
            return WeaponWeight.MEDIUM;
        }
        if (ItemHelper.getAttackSpeed(itemStack, player) < 1.5) {
            return WeaponWeight.HEAVY;
        }
        return WeaponWeight.MEDIUM;
    }

    public static boolean isRangedWeapon(ItemStack item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item.getItem());
        WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(id);

        if (override != null && override.weaponCategory != null) {
            return override.weaponCategory.equals(WeaponCategory.RANGED);
        }

        return item.getItem() instanceof ProjectileWeaponItem;
    }

    public static boolean isMeleeWeapon(ItemStack item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item.getItem());
        WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(id);

        if (override != null && override.weaponCategory != null) {
            return override.weaponCategory.equals(WeaponCategory.MELEE);
        }

        return item.getAttributeModifiers().modifiers().stream()
                .anyMatch(entry -> entry.attribute() == Attributes.ATTACK_SPEED || entry.attribute() == Attributes.ATTACK_DAMAGE);
    }

    public static Holder<Enchantment> getEnchantmentHolder(Level level, String enchantmentName) {
        Registry<Enchantment> enchantmentRegistry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        ResourceKey<Enchantment> enchantmentKey = ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.parse(enchantmentName));
        return enchantmentRegistry.getHolderOrThrow(enchantmentKey);
    }

    public static boolean isParryItem(ItemStack item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item.getItem());
        WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(id);

        if (override != null && override.parryCooldown != null) {
            return override.parryCooldown > 0;
        }
        boolean isMeleeWeapon = item.getAttributeModifiers().modifiers().stream()
                .anyMatch(entry -> entry.attribute() == Attributes.ATTACK_SPEED || entry.attribute() == Attributes.ATTACK_DAMAGE);

        boolean isUsable = switch (item.getUseAnimation()) {
            case BOW, CROSSBOW, DRINK, EAT, SPEAR, BLOCK -> true;
            default -> false;
        };

        if (item.getItem() instanceof HoeItem
                || item.getItem() instanceof PickaxeItem
                || item.getItem() instanceof ShovelItem
                || item.getItem() instanceof SpyglassItem) {
            return false;
        }

        return isMeleeWeapon && !isUsable;
    }

    public static boolean isHoldingBashItem(Player player) {
        if (player == null) return false;

        return player.getMainHandItem().getItem() instanceof ShieldItem ||
                player.getOffhandItem().getItem() instanceof ShieldItem;
    }

    // Attribute Getters

    public static float getAttackSpeed(ItemStack item, Player player) {
        if (item == null || player == null) return 0;

        return item.getAttributeModifiers().modifiers().stream()
                .filter(entry -> entry.attribute() == Attributes.ATTACK_SPEED)
                .map(entry -> {
                    double baseAttackSpeed = Objects.requireNonNull(player.getAttribute(Attributes.ATTACK_SPEED)).getBaseValue();
                    double additionalAttackSpeed = entry.modifier().amount();
                    return (float) (baseAttackSpeed + additionalAttackSpeed);
                })
                .findFirst()
                .orElse(0f);
    }

    public static float getBaseAttackSpeedFromItem(ItemStack item) {
        if (item == null) return 0;

        return item.getAttributeModifiers().modifiers().stream()
                .filter(entry -> entry.attribute() == Attributes.ATTACK_SPEED)
                .map(entry -> (float) (entry.modifier().amount() + BASE_ATTACK_SPEED_ADJUSTMENT))
                .findFirst()
                .orElse(0f);
    }

    public static float getBaseAttack(ItemStack item, Player player) {
        if (item == null || player == null) return 0;

        return item.getAttributeModifiers().modifiers().stream()
                        .filter(entry -> entry.attribute() == Attributes.ATTACK_DAMAGE)
                        .map(entry -> (float) entry.modifier().amount())
                        .findFirst()
                        .orElse(0f);
    }

    // Utility

    public static String getRegistryName(ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty()) return "unknown_item";

        return itemStack.getItem().toString().toLowerCase();
    }
}
