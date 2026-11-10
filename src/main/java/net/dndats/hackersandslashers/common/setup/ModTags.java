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
}
