package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;

public class ModTags {
    public static class Effects {
        public static final TagKey<MobEffect> ABSOLUTE_STEALTH = TagKey.create(Registries.MOB_EFFECT, ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "absolute_stealth"));
    }

    public static class Items {
        public static final TagKey<net.minecraft.world.item.Item> DAGGER = create("dagger");
        public static final TagKey<net.minecraft.world.item.Item> SWORD = create("sword");
        public static final TagKey<net.minecraft.world.item.Item> KATANA = create("katana");
        public static final TagKey<net.minecraft.world.item.Item> AXE = create("axe");
        public static final TagKey<net.minecraft.world.item.Item> RAPIER = create("rapier");
        public static final TagKey<net.minecraft.world.item.Item> MACE = create("mace");
        public static final TagKey<net.minecraft.world.item.Item> GREATSWORD = create("greatsword");
        public static final TagKey<net.minecraft.world.item.Item> BATTLEAXE = create("battleaxe");
        public static final TagKey<net.minecraft.world.item.Item> SPEAR = create("spear");
        public static final TagKey<net.minecraft.world.item.Item> CHAKRAM = create("chakram");
        public static final TagKey<net.minecraft.world.item.Item> BOW = create("bow");
        public static final TagKey<net.minecraft.world.item.Item> CROSSBOW = create("crossbow");
        public static final TagKey<net.minecraft.world.item.Item> PICKAXE = create("pickaxe");
        public static final TagKey<net.minecraft.world.item.Item> STAFF = create("staff");

        private static TagKey<net.minecraft.world.item.Item> create(String name) {
            return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, name));
        }
    }
}
