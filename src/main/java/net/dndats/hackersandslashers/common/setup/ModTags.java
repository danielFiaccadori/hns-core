package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;


public class ModTags {
    public static class Effects {
        public static final TagKey<MobEffect> ABSOLUTE_STEALTH = TagKey.create(Registries.MOB_EFFECT, ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "absolute_stealth"));
    }

    public static class Items {
        public static final TagKey<Item> DAGGER = create("dagger");
        public static final TagKey<Item> SWORD = create("sword");
        public static final TagKey<Item> KATANA = create("katana");
        public static final TagKey<Item> AXE = create("axe");
        public static final TagKey<Item> RAPIER = create("rapier");
        public static final TagKey<Item> GAUNTLET = create("gauntlet");
        public static final TagKey<Item> MACE = create("mace");
        public static final TagKey<Item> HAMMER = create("hammer");
        public static final TagKey<Item> GREATSWORD = create("greatsword");
        public static final TagKey<Item> BATTLEAXE = create("battleaxe");
        public static final TagKey<Item> SPEAR = create("spear");
        public static final TagKey<Item> TRIDENT = create("trident");
        public static final TagKey<Item> CHAKRAM = create("chakram");
        public static final TagKey<Item> BOW = create("bow");
        public static final TagKey<Item> CROSSBOW = create("crossbow");
        public static final TagKey<Item> PICKAXE = create("pickaxe");
        public static final TagKey<Item> STAFF = create("staff");
        public static final TagKey<Item> SHOVEL = create("shovel");
        public static final TagKey<Item> HOE = create("hoe");
        public static final TagKey<Item> GLAIVE = create("glaive");
        public static final TagKey<Item> SCYTHE = create("scythe");
        public static final TagKey<Item> SHIELD = create("shield");

        private static TagKey<Item> create(String name) {
            return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, name));
        }
    }
}
