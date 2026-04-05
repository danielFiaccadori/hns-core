package net.dndats.hackersandslashers.datapacks.enums;

import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public enum WeaponStyle {
    // ONE-HANDED
    DAGGER(WeaponHandedness.ONE_HANDED, "dagger",  "parry_short", List.of("dagger", "knife", "sai", "sickle", "shiv")),
    SWORD(WeaponHandedness.ONE_HANDED, "sword",  "parry_generic", List.of("sword", "cutlass", "sabre")),
    RAPIER(WeaponHandedness.ONE_HANDED, "rapier",  "parry_slim", List.of("rapier")),
    AXE(WeaponHandedness.ONE_HANDED, "axe",  "parry_heavy", List.of("axe", "hatchet")),
    MACE(WeaponHandedness.ONE_HANDED, "mace",  "parry_heavy", List.of("mace", "club", "hammer", "morningstar")),

    // TWO-HANDED
    SLICER(WeaponHandedness.ONE_HANDED, "slicer",  "parry_slicer", List.of("katana", "uchigatana")),
    GREATSWORD(WeaponHandedness.TWO_HANDED, "greatsword", "parry_long", List.of("claymore", "greatsword", "zweihander")),
    BROADSWORD(WeaponHandedness.TWO_HANDED, "broadsword", "parry_long", List.of("broadsword")),
    SPEAR(WeaponHandedness.TWO_HANDED, "spear", "parry_staff", List.of("spear", "glaive", "halberd", "pike", "lance", "trident")),
    BATTLEAXE(WeaponHandedness.TWO_HANDED, "battleaxe",  "parry_heavy", List.of("battleaxe", "warhammer", "maul")),
    STAFF(WeaponHandedness.TWO_HANDED, "staff",  "parry_staff", List.of("staff", "pole")),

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
