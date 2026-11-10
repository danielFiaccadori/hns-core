package net.dndats.hackersandslashers.scripting.enums;

import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.world.item.ItemStack;

public enum WeaponStyle {
    // ONE-HANDED
    DAGGER("dagger"),
    SWORD("sword"),
    KATANA("katana"),
    AXE("axe"),
    PICKAXE("pickaxe"),
    SHOVEL("shovel"),
    HOE("hoe"),
    RAPIER("rapier"),
    GAUNTLET("gauntlet"),
    MACE("mace"),

    // TWO-HANDED
    HAMMER("hammer"),
    GREATSWORD("greatsword"),
    BATTLEAXE("battleaxe"),
    SPEAR("spear"),
    TRIDENT("trident"),
    CHAKRAM("chakram"),
    STAFF("staff"),
    GLAIVE("glaive"),
    SCYTHE("scythe"),

    // RANGED
    BOW("bow"),
    CROSSBOW("crossbow"),

    // DEFENSIVE
    SHIELD("shield"),

    // FALLBACK
    UNKNOWN("sword");

    private final String presetJsonName;

    WeaponStyle(String presetJsonName) {
        this.presetJsonName = presetJsonName;
    }

    public String getPresetJsonName() {
        return presetJsonName;
    }

    /**
     * Resolves the {@link WeaponStyle} of an item stack by checking its resolved combat script configuration.
     *
     * @param stack the item stack to inspect
     * @return the associated {@link WeaponStyle}, or {@link #UNKNOWN} if none could be identified
     */
    public static WeaponStyle identify(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return UNKNOWN;
        CombatItem resolved = ItemHelper.resolveScriptStats(stack);
        if (resolved != null && resolved.weaponStyle != null) {
            return resolved.weaponStyle;
        }
        return UNKNOWN;
    }
}
