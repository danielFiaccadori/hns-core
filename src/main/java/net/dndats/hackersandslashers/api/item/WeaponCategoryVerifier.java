package net.dndats.hackersandslashers.api.item;

import net.dndats.hackersandslashers.utils.ItemHelper;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class WeaponCategoryVerifier {

    public static final Set<String> lightSwordWeapons = new HashSet<>(
            Arrays.asList("dagger", "knife", "saï", "sai", "sickle", "stiletto", "dirk", "poniard", "switchblade", "shiv")
    );

    public static final Set<String> genericSwordWeapons = new HashSet<>(
            Arrays.asList("sword", "cutlass", "blade", "gladius", "falchion", "broadsword", "sabre", "backsword")
    );

    public static final Set<String> longSwordWeapons = new HashSet<>(
            Arrays.asList("claymore", "longsword", "zweihander", "greatsword", "flamberge", "bastard", "broadsword")
    );

    public static final Set<String> nimbleSwordWeapons = new HashSet<>(
            Arrays.asList("rapier", "saber", "foil", "épée", "estoc", "smallsword", "tuck", "quarterstaff")
    );

    public static final Set<String> slicerSwordWeapons = new HashSet<>(
            Arrays.asList("katana", "uchigatana", "nodachi", "tachi", "falx", "dao")
    );

    public static final Set<String> heavySwordWeapons = new HashSet<>(
            Arrays.asList("hammer", "axe", "mace", "war", "poleaxe", "maul", "flail", "morningstar", "club", "scythe", "spear", "glaive")
    );

    //Getter used exclusively for parry animations
    private static String getParryAnimationName(String mainHandName) {
        if (lightSwordWeapons.stream().anyMatch(mainHandName::contains)) return "parry_short";
        if (genericSwordWeapons.stream().anyMatch(mainHandName::contains)) return "parry_generic";
        if (longSwordWeapons.stream().anyMatch(mainHandName::contains)) return "parry_long";
        if (nimbleSwordWeapons.stream().anyMatch(mainHandName::contains)) return "parry_slim";
        if (slicerSwordWeapons.stream().anyMatch(mainHandName::contains)) return "parry_slicer";
        if (heavySwordWeapons.stream().anyMatch(mainHandName::contains)) return "parry_heavy";
        return "parry_generic";
    }

    public static String getUsingSwordParryAnimation(ItemStack itemStack) {
        return getParryAnimationName(ItemHelper.getRegistryName(itemStack));
    }

    //Getter used to verify weapon classes
    private static WeaponCategory getTooltipWeaponCategory(String mainHandName) {
        if (lightSwordWeapons.stream().anyMatch(mainHandName::contains)) return WeaponCategory.SHORT;
        if (genericSwordWeapons.stream().anyMatch(mainHandName::contains)) return WeaponCategory.MEDIUM;
        if (longSwordWeapons.stream().anyMatch(mainHandName::contains)) return WeaponCategory.HEAVY;
        if (nimbleSwordWeapons.stream().anyMatch(mainHandName::contains)) return WeaponCategory.MEDIUM;
        if (slicerSwordWeapons.stream().anyMatch(mainHandName::contains)) return WeaponCategory.MEDIUM;
        if (heavySwordWeapons.stream().anyMatch(mainHandName::contains)) return WeaponCategory.HEAVY;
        return WeaponCategory.MEDIUM;
    }

    public static WeaponCategory getUsingSwordType(ItemStack itemStack) {
        return getTooltipWeaponCategory(ItemHelper.getRegistryName(itemStack));
    }

}
