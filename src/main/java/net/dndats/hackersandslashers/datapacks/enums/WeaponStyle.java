package net.dndats.hackersandslashers.datapacks.enums;

import net.dndats.hackersandslashers.common.setup.ModTags;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public enum WeaponStyle {
    // ONE-HANDED
    DAGGER("dagger", List.of("dagger", "knife", "sai", "sickle", "shiv"), ModTags.Items.DAGGER),
    SWORD("sword", List.of("sword", "cutlass", "sabre"), ModTags.Items.SWORD),
    KATANA("katana", List.of("katana", "wakizashi", "tanto"), ModTags.Items.KATANA),
    AXE("axe", List.of("axe", "hatchet"), ModTags.Items.AXE),
    PICKAXE("pickaxe", List.of("pickaxe"), ModTags.Items.PICKAXE),
    SHOVEL("shovel", List.of("shovel"), ModTags.Items.SHOVEL),
    HOE("hoe", List.of("hoe"), ModTags.Items.HOE),
    RAPIER("rapier", List.of("rapier"), ModTags.Items.RAPIER),
    GAUNTLET("gauntlet", List.of("gauntlet"), ModTags.Items.GAUNTLET),
    MACE("mace", List.of("mace", "club"), ModTags.Items.MACE),

    // TWO-HANDED
    HAMMER("hammer", List.of("hammer", "warhammer", "maul"), ModTags.Items.HAMMER),
    GREATSWORD("greatsword", List.of("claymore", "greatsword", "flamberge", "broadsword", "zweihander"), ModTags.Items.GREATSWORD),
    BATTLEAXE("battleaxe", List.of("battleaxe", "greataxe"), ModTags.Items.BATTLEAXE),
    SPEAR("spear", List.of("spear", "halberd", "pike", "lance"), ModTags.Items.SPEAR),
    TRIDENT("trident", List.of("trident"), ModTags.Items.TRIDENT),
    CHAKRAM("chakram", List.of("chakram"), ModTags.Items.CHAKRAM),
    STAFF("staff", List.of("staff", "rod", "cane"), ModTags.Items.STAFF),
    GLAIVE("glaive", List.of("glaive"), ModTags.Items.GLAIVE),
    SCYTHE("scythe", List.of("scythe"), ModTags.Items.SCYTHE),

    // RANGED
    BOW("bow", List.of("bow"), ModTags.Items.BOW),
    CROSSBOW("crossbow", List.of("crossbow"), ModTags.Items.CROSSBOW),

    // DEFENSIVE
    SHIELD("shield", List.of("shield", "buckler", "tower_shield"), ModTags.Items.SHIELD),

    // FALLBACK
    UNKNOWN("sword", List.of(), null);

    private final String presetJsonName;
    private final List<String> keywords;
    private final TagKey<Item> tag;

    WeaponStyle(String presetJsonName, List<String> keywords, TagKey<Item> tag) {
        this.presetJsonName = presetJsonName;
        this.keywords = keywords;
        this.tag = tag;
    }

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
