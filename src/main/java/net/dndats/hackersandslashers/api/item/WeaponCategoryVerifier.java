package net.dndats.hackersandslashers.api.item;

import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class WeaponCategoryVerifier {

    public static final Set<String> lightSwordWeapons = new HashSet<>(
            Arrays.asList("dagger", "knife", "saï", "sai", "sickle", "stiletto", "dirk", "poniard", "switchblade", "shiv")
    );

    public static final Set<String> genericSwordWeapons = new HashSet<>(
            Arrays.asList("sword", "cutlass", "blade", "gladius", "falchion", "broadsword", "sabre", "backsword",  "axe")
    );

    public static final Set<String> longSwordWeapons = new HashSet<>(
            Arrays.asList("claymore", "longsword", "zweihander", "greatsword", "flamberge", "bastard", "broadsword", "battle")
    );

    public static final Set<String> nimbleSwordWeapons = new HashSet<>(
            Arrays.asList("rapier", "saber", "foil", "épée", "estoc", "smallsword", "tuck")
    );

    public static final Set<String> slicerSwordWeapons = new HashSet<>(
            Arrays.asList("katana", "uchigatana", "nodachi", "tachi", "falx", "dao")
    );

    public static final Set<String> heavySwordWeapons = new HashSet<>(
            Arrays.asList("hammer", "mace", "war", "poleaxe", "maul", "flail", "morningstar", "club", "scythe", "spear", "glaive")
    );

    public static final Set<String> staffSwordWeapons = new HashSet<>(
            Arrays.asList("staff", "quarterstaff", "pole")
    );

    //Getter used exclusively for parry animations
    private static String getParryAnimationName(String mainHandName) {
        if (lightSwordWeapons.stream().anyMatch(mainHandName::contains)) return "parry_short";
        if (genericSwordWeapons.stream().anyMatch(mainHandName::contains)) return "parry_generic";
        if (longSwordWeapons.stream().anyMatch(mainHandName::contains)) return "parry_long";
        if (nimbleSwordWeapons.stream().anyMatch(mainHandName::contains)) return "parry_slim";
        if (slicerSwordWeapons.stream().anyMatch(mainHandName::contains)) return "parry_slicer";
        if (heavySwordWeapons.stream().anyMatch(mainHandName::contains)) return "parry_heavy";
        if (staffSwordWeapons.stream().anyMatch(mainHandName::contains)) return "parry_staff";
        return "parry_generic";
    }

    public static String getUsingSwordParryAnimation(ItemStack itemStack) {
        return getParryAnimationName(ItemHelper.getRegistryName(itemStack));
    }

    //Getter used to verify weapon classes
    public static WeaponCategory getUsingWeaponCategory(Player player) {
        ItemStack usedItem = player.getWeaponItem();
        return getThisWeaponCategory(player, usedItem);
    }

    public static WeaponCategory getThisWeaponCategory(Player player, ItemStack itemStack) {
        if (ItemHelper.getAttackSpeed(itemStack, player) >= 2.25) {
            return WeaponCategory.LIGHT;
        }
        if (ItemHelper.getAttackSpeed(itemStack, player) >= 1.5) {
            return WeaponCategory.MEDIUM;
        }
        if (ItemHelper.getAttackSpeed(itemStack, player) < 1.5) {
            return WeaponCategory.HEAVY;
        }
        return WeaponCategory.MEDIUM;
    }

    public static boolean isWeapon(ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty()) {
            return false;
        }

        WeaponCategory category = getWeaponCategory(itemStack);
        return category == WeaponCategory.HEAVY ||
                category == WeaponCategory.MEDIUM ||
                category == WeaponCategory.LIGHT;
    }

    private static WeaponCategory getWeaponCategory(ItemStack item) {
        if (item == null || item.isEmpty()) {
            return WeaponCategory.NONE;
        }

        double attackSpeed = ItemHelper.getBaseAttackSpeed(item);

        if (attackSpeed >= 2.25) {
            return WeaponCategory.LIGHT;
        } else if (attackSpeed >= 1.5) {
            return WeaponCategory.MEDIUM;
        } else {
            return WeaponCategory.HEAVY;
        }
    }


}
