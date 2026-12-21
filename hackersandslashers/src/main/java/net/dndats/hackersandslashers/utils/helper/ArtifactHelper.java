package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.scripting.loaders.ArtifactLoader;
import net.dndats.hackersandslashers.scripting.script_classes.ArtifactDefinition;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class ArtifactHelper {

    private static final Map<Item, Optional<ArtifactDefinition>> RESOLVED_CACHE = new ConcurrentHashMap<>();

    private ArtifactHelper() {
    }

    public static void clearCache() {
        RESOLVED_CACHE.clear();
    }

    public static boolean isArtifactItem(@Nullable ItemStack stack) {
        return resolveArtifact(stack) != null;
    }

    @Nullable
    public static ArtifactDefinition resolveArtifact(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        Item item = stack.getItem();
        Optional<ArtifactDefinition> cached = RESOLVED_CACHE.get(item);
        if (cached != null) {
            return cached.orElse(null);
        }
        ArtifactDefinition match = ItemTargetHelper.findMatch(
                stack,
                ArtifactLoader.INSTANCE.artifacts,
                ArtifactLoader.INSTANCE.artifacts.values()
        );
        RESOLVED_CACHE.put(item, Optional.ofNullable(match));
        return match;
    }
}
