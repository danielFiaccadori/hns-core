package net.dndats.hackersandslashers.datapacks.enums;

import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public enum WeaponStyle {
    // ONE-HANDED
    DAGGER(WeaponHandedness.ONE_HANDED, "dagger",  "parry_light", List.of("dagger", "knife", "sai", "sickle", "shiv")),
    SWORD(WeaponHandedness.ONE_HANDED, "sword",  "parry_generic", List.of("sword", "cutlass", "sabre")),
    KATANA(WeaponHandedness.ONE_HANDED, "katana",  "parry_generic", List.of("katana", "wakizashi", "tanto")),
    AXE(WeaponHandedness.ONE_HANDED, "axe",  "parry_heavy", List.of("axe", "hatchet")),
    RAPIER(WeaponHandedness.ONE_HANDED, "rapier",  "parry_generic", List.of("rapier")),

    // TWO-HANDED
    MACE(WeaponHandedness.TWO_HANDED, "mace",  "parry_heavy", List.of("mace", "club", "hammer", "morningstar")),
    GREATSWORD(WeaponHandedness.TWO_HANDED, "greatsword", "parry_heavy", List.of("claymore", "greatsword", "broadsword", "zweihander")),
    BATTLEAXE(WeaponHandedness.TWO_HANDED, "battleaxe", "parry_heavy", List.of("battleaxe", "greataxe")),
    SPEAR(WeaponHandedness.TWO_HANDED, "spear", "parry_staff", List.of("spear", "halberd", "pike", "lance", "trident")),

    // RANGED
    BOW(WeaponHandedness.ONE_HANDED, "bow", "parry_generic", List.of("bow")),
    CROSSBOW(WeaponHandedness.ONE_HANDED, "crossbow", "parry_generic", List.of("crossbow")),

    // FALLBACK
    UNKNOWN(WeaponHandedness.ONE_HANDED, "sword", "parry_generic", List.of());

    private final WeaponHandedness handedness;
    private final String presetJsonName;
    private final String parryAnimation;
    private final List<String> keywords;

    WeaponStyle(WeaponHandedness handedness, String presetJsonName, String parryAnimation, List<String> keywords) {
        this.handedness = handedness;
        this.presetJsonName = presetJsonName;
        this.parryAnimation = parryAnimation;
        this.keywords = keywords;
    }

    public WeaponHandedness getHandedness() { return handedness; }
    public String getParryAnimation() { return parryAnimation; }
    public String getPresetJsonName() { return presetJsonName; }

    public static WeaponStyle identify(ItemStack stack) {
        String name = ItemHelper.getRegistryName(stack).toLowerCase();

        WeaponStyle bestMatch = UNKNOWN;
        int longestMatch = 0;

        for (WeaponStyle style : values()) {
            if (style == UNKNOWN) continue;

            for (String keyword : style.keywords) {
                if (name.contains(keyword)) {
                    if (keyword.length() > longestMatch) {
                        bestMatch = style;
                        longestMatch = keyword.length();
                    }
                }
            }
        }

        return bestMatch;
    }

}
