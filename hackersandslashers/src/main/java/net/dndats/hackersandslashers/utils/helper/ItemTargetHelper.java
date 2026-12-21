package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.scripting.components.ApplyToConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ItemTargetHelper {

    public interface TargetOwner {
        @Nullable ResourceLocation targetId();

        @Nullable List<String> byIdentifier();

        @Nullable List<String> byKeywords();
    }

    public record NormalizedTargets(List<String> byIdentifier, List<String> byKeywords) {
        public boolean isEmpty() {
            return (this.byIdentifier == null || this.byIdentifier.isEmpty())
                    && (this.byKeywords == null || this.byKeywords.isEmpty());
        }
    }

    private ItemTargetHelper() {
    }

    public static NormalizedTargets normalizeTargets(
            @Nullable ApplyToConfig config,
            @Nullable List<String> existingIdentifiers,
            @Nullable List<String> existingKeywords
    ) {
        List<String> identifiers = existingIdentifiers;
        List<String> keywords = existingKeywords;

        if (config != null) {
            if (config.byIdentifier != null && !config.byIdentifier.isEmpty()) {
                List<String> cleaned = new ArrayList<>(config.byIdentifier.size());
                for (String raw : config.byIdentifier) {
                    if (raw != null && !raw.isBlank()) {
                        cleaned.add(raw.trim());
                    }
                }
                identifiers = cleaned;
            }
            if (config.byKeywords != null && !config.byKeywords.isEmpty()) {
                List<String> cleaned = new ArrayList<>(config.byKeywords.size());
                for (String raw : config.byKeywords) {
                    if (raw != null && !raw.isBlank()) {
                        cleaned.add(raw.trim().toLowerCase(Locale.ROOT));
                    }
                }
                keywords = cleaned;
            }
        }
        return new NormalizedTargets(identifiers, keywords);
    }

    @Nullable
    public static <T extends TargetOwner> T findMatch(
            @Nullable ItemStack stack,
            @Nullable Map<ResourceLocation, T> directMap,
            @Nullable Collection<T> candidates
    ) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (directMap != null) {
            T direct = directMap.get(itemId);
            if (direct != null) {
                return direct;
            }
        }
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }

        String itemIdString = itemId.toString();
        for (T candidate : candidates) {
            List<String> identifiers = candidate.byIdentifier();
            if (identifiers != null && identifiers.contains(itemIdString)) {
                return candidate;
            }
        }

        for (T candidate : candidates) {
            List<String> identifiers = candidate.byIdentifier();
            if (identifiers == null) {
                continue;
            }
            for (String rawTag : identifiers) {
                if (rawTag != null && rawTag.startsWith("#") && rawTag.length() > 1) {
                    ResourceLocation tagLoc = ResourceLocation.tryParse(rawTag.substring(1));
                    if (tagLoc != null) {
                        TagKey<Item> tagKey = TagKey.create(Registries.ITEM, tagLoc);
                        if (stack.is(tagKey)) {
                            return candidate;
                        }
                    }
                }
            }
        }

        String regPath = itemId.getPath().toLowerCase(Locale.ROOT);
        String[] words = regPath.split("[^a-z0-9]+");
        T bestKeywordMatch = null;
        int longestMatch = 0;

        for (T candidate : candidates) {
            List<String> keywords = candidate.byKeywords();
            if (keywords == null) {
                continue;
            }
            for (String kw : keywords) {
                if (matchesKeyword(regPath, words, kw) && kw.length() > longestMatch) {
                    bestKeywordMatch = candidate;
                    longestMatch = kw.length();
                }
            }
        }

        return bestKeywordMatch;
    }

    public static boolean matchesKeyword(String regPath, String[] words, @Nullable String keyword) {
        if (keyword == null) {
            return false;
        }
        String cleanKw = keyword.toLowerCase(Locale.ROOT).trim();
        if (cleanKw.isEmpty()) {
            return false;
        }
        if (cleanKw.contains("_") || cleanKw.contains("-")) {
            return regPath.equals(cleanKw)
                    || regPath.startsWith(cleanKw + "_")
                    || regPath.endsWith("_" + cleanKw)
                    || regPath.contains("_" + cleanKw + "_")
                    || regPath.startsWith(cleanKw + "-")
                    || regPath.endsWith("-" + cleanKw)
                    || regPath.contains("-" + cleanKw + "-");
        }
        for (String word : words) {
            if (word.equals(cleanKw)) {
                return true;
            }
        }
        return false;
    }
}
