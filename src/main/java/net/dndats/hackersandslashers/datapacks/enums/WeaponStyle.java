package net.dndats.hackersandslashers.datapacks.enums;

import net.dndats.hackersandslashers.common.setup.ModTags;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public enum WeaponStyle {
    // ONE-HANDED
    DAGGER(WeaponHandedness.ONE_HANDED, "dagger",  "parry_light", List.of("dagger", "knife", "sai", "sickle", "shiv"), ModTags.Items.DAGGER),
    SWORD(WeaponHandedness.ONE_HANDED, "sword",  "parry_generic", List.of("sword", "cutlass", "sabre"), ModTags.Items.SWORD),
    KATANA(WeaponHandedness.ONE_HANDED, "katana",  "parry_generic", List.of("katana", "wakizashi", "tanto"), ModTags.Items.KATANA),
    AXE(WeaponHandedness.ONE_HANDED, "axe",  "parry_heavy", List.of("axe", "hatchet"), ModTags.Items.AXE),
    PICKAXE(WeaponHandedness.ONE_HANDED, "pickaxe",  "parry_heavy", List.of("pickaxe"), ModTags.Items.PICKAXE),
    RAPIER(WeaponHandedness.ONE_HANDED, "rapier",  "parry_generic", List.of("rapier"), ModTags.Items.RAPIER),

    // TWO-HANDED
    MACE(WeaponHandedness.TWO_HANDED, "mace",  "parry_heavy", List.of("mace", "club", "hammer", "morningstar"), ModTags.Items.MACE),
    GREATSWORD(WeaponHandedness.TWO_HANDED, "greatsword", "parry_heavy", List.of("claymore", "greatsword", "flamberge", "broadsword", "zweihander"), ModTags.Items.GREATSWORD),
    BATTLEAXE(WeaponHandedness.TWO_HANDED, "battleaxe", "parry_heavy", List.of("battleaxe", "greataxe"), ModTags.Items.BATTLEAXE),
    SPEAR(WeaponHandedness.TWO_HANDED, "spear", "parry_staff", List.of("spear", "halberd", "pike", "lance", "trident"), ModTags.Items.SPEAR),
    CHAKRAM(WeaponHandedness.TWO_HANDED, "chakram", "parry_generic", List.of("chakram"), ModTags.Items.CHAKRAM),
    STAFF(WeaponHandedness.TWO_HANDED, "staff", "parry_staff", List.of("staff", "rod", "cane"), ModTags.Items.STAFF),

    // RANGED
    BOW(WeaponHandedness.ONE_HANDED, "bow", "parry_generic", List.of("bow"), ModTags.Items.BOW),
    CROSSBOW(WeaponHandedness.ONE_HANDED, "crossbow", "parry_generic", List.of("crossbow"), ModTags.Items.CROSSBOW),

    // FALLBACK
    UNKNOWN(WeaponHandedness.ONE_HANDED, "sword", "parry_generic", List.of(), null);

    private final WeaponHandedness handedness;
    private final String presetJsonName;
    private final String parryAnimation;
    private final List<String> keywords;
    private final TagKey<Item> tag;

    WeaponStyle(WeaponHandedness handedness, String presetJsonName, String parryAnimation, List<String> keywords, TagKey<Item> tag) {
        this.handedness = handedness;
        this.presetJsonName = presetJsonName;
        this.parryAnimation = parryAnimation;
        this.keywords = keywords;
        this.tag = tag;
    }

    public WeaponHandedness getHandedness() { return handedness; }
    public String getParryAnimation() { return parryAnimation; }
    public String getPresetJsonName() { return presetJsonName; }
    public TagKey<Item> getTag() { return tag; }

    public static WeaponStyle identify(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return UNKNOWN;

        // 1. Check tag matches first
        for (WeaponStyle style : values()) {
            if (style == UNKNOWN || style.tag == null) continue;
            if (stack.is(style.tag)) {
                return style;
            }
        }

        // 2. Keyword fallback match
        String name = ItemHelper.getRegistryName(stack).toLowerCase();
        
        // Extract all alphabetic words from the registry name (e.g. "modid:corrupted_arcane_crystal" -> "modid", "corrupted", "arcane", "crystal")
        String[] words = name.split("[^a-z]+");

        WeaponStyle bestMatch = UNKNOWN;
        int longestMatch = 0;

        for (WeaponStyle style : values()) {
            if (style == UNKNOWN) continue;

            for (String keyword : style.keywords) {
                for (String word : words) {
                    if (word.equals(keyword)) {
                        if (keyword.length() > longestMatch) {
                            bestMatch = style;
                            longestMatch = keyword.length();
                        }
                    }
                }
            }
        }

        return bestMatch;
    }

}
