package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reusable declarative resource cost model shared by {@link AbilityActivationComponent}
 * and {@code WeaponComboStep}. Supports single costs ({@code energy = 2.5}), fallback resource chains
 * ({@code "irons_spellbooks:mana" | "energy" = [25.0, 3.0]}), and {@code requireResource} policy flags.
 */
public record ResourceCostSpec(
        List<CostClause> clauses,
        boolean requireResource
) {

    public static final ResourceCostSpec EMPTY = new ResourceCostSpec(List.of(), false);

    private static final Set<String> NON_RESOURCE_KEYS = Set.of(
            "cooldownTicks",
            "requiredStylePoints",
            "requireResource"
    );

    /**
     * A single ordered fallback clause pairing candidate resource IDs with corresponding costs.
     * Example: {@code "mod_x:mana" | "energy" = [25.0, 3.0]}.
     */
    public record CostClause(List<String> resourceChain, List<Double> amounts) {
        public CostClause {
            resourceChain = resourceChain != null ? Collections.unmodifiableList(resourceChain) : List.of();
            amounts = amounts != null ? Collections.unmodifiableList(amounts) : List.of();
        }

        /**
         * Resolves the cost amount paired with candidate {@code index}, clamping to the final
         * configured value when a single scalar is supplied for multiple candidates.
         */
        public double amountAt(int index) {
            if (this.amounts.isEmpty()) {
                return 0.0;
            }
            int safeIdx = Math.min(Math.max(0, index), this.amounts.size() - 1);
            return Math.max(0.0, this.amounts.get(safeIdx));
        }

        public boolean matchesResource(String targetCanonicalOrAlias) {
            String target = targetCanonicalOrAlias.toLowerCase(Locale.ROOT);
            for (String candidate : this.resourceChain) {
                if (normalizeKey(candidate).equalsIgnoreCase(target) || candidate.equalsIgnoreCase(target)) {
                    return true;
                }
            }
            return false;
        }
    }

    public ResourceCostSpec {
        clauses = clauses != null ? Collections.unmodifiableList(clauses) : List.of();
    }

    public boolean isEmpty() {
        return this.clauses.isEmpty();
    }

    /**
     * Parses a {@link ResourceCostSpec} from a {@code cost { ... }} JSON block.
     *
     * @param costObj Raw JSON object of the {@code cost} section.
     * @return Parsed specification, or {@link #EMPTY} if null/empty.
     */
    public static ResourceCostSpec fromCostJson(@Nullable JsonObject costObj) {
        if (costObj == null) {
            return EMPTY;
        }
        boolean requireResource = readBoolean(costObj, "requireResource", false);
        List<CostClause> parsedClauses = new ArrayList<>();

        for (String rawKey : costObj.keySet()) {
            if (rawKey == null || rawKey.isBlank()) {
                continue;
            }
            if (NON_RESOURCE_KEYS.contains(rawKey.trim())) {
                continue;
            }
            JsonElement val = costObj.get(rawKey);
            if (val == null || val.isJsonNull()) {
                continue;
            }

            List<String> chain = parseResourceChain(rawKey);
            if (chain.isEmpty()) {
                continue;
            }
            List<Double> amounts = parseAmounts(val);
            if (amounts.isEmpty()) {
                continue;
            }
            parsedClauses.add(new CostClause(chain, amounts));
        }

        return parsedClauses.isEmpty() && !requireResource
                ? EMPTY
                : new ResourceCostSpec(parsedClauses, requireResource);
    }

    /**
     * Extracts the direct or first-candidate energy cost for HUD or step inspection.
     */
    public double extractEnergyCost() {
        for (CostClause clause : this.clauses) {
            for (int i = 0; i < clause.resourceChain().size(); i++) {
                if ("hackersandslashers:energy".equalsIgnoreCase(clause.resourceChain().get(i))) {
                    return clause.amountAt(i);
                }
            }
        }
        return 0.0;
    }

    /**
     * Extracts the direct or first-candidate Style Points cost for HUD display compatibility.
     */
    public int extractStyleCost() {
        for (CostClause clause : this.clauses) {
            for (int i = 0; i < clause.resourceChain().size(); i++) {
                if ("hackersandslashers:style".equalsIgnoreCase(clause.resourceChain().get(i))) {
                    return (int) Math.round(clause.amountAt(i));
                }
            }
        }
        return 0;
    }

    /**
     * Returns a copy of this cost specification with direct {@code hackersandslashers:style} clauses
     * excluded so timed ultimates can drain Style Points gradually over their duration while still
     * paying secondary resources (such as energy or mana) upfront.
     */
    public ResourceCostSpec withoutPrimaryStyleClauses() {
        if (this.clauses.isEmpty()) {
            return this;
        }
        List<CostClause> filtered = new ArrayList<>();
        for (CostClause clause : this.clauses) {
            boolean isDirectStyleOnly = clause.resourceChain().size() == 1
                    && clause.matchesResource("hackersandslashers:style");
            if (!isDirectStyleOnly) {
                filtered.add(clause);
            }
        }
        if (filtered.size() == this.clauses.size()) {
            return this;
        }
        return filtered.isEmpty() && !this.requireResource
                ? EMPTY
                : new ResourceCostSpec(filtered, this.requireResource);
    }

    private static List<String> parseResourceChain(String rawKey) {
        String[] parts = rawKey.split("\\|");
        List<String> chain = new ArrayList<>(parts.length);
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                chain.add(normalizeKey(trimmed));
            }
        }
        return chain;
    }

    private static String normalizeKey(String key) {
        String trimmed = key.trim();
        return switch (trimmed.toLowerCase(Locale.ROOT)) {
            case "energy", "hackersandslashers:energy" -> "hackersandslashers:energy";
            case "style", "hackersandslashers:style" -> "hackersandslashers:style";
            default -> trimmed;
        };
    }

    private static List<Double> parseAmounts(JsonElement elem) {
        List<Double> amounts = new ArrayList<>();
        if (elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isNumber()) {
            amounts.add(Math.max(0.0, elem.getAsDouble()));
        } else if (elem.isJsonArray()) {
            JsonArray arr = elem.getAsJsonArray();
            for (JsonElement item : arr) {
                if (item != null && item.isJsonPrimitive() && item.getAsJsonPrimitive().isNumber()) {
                    amounts.add(Math.max(0.0, item.getAsDouble()));
                }
            }
        }
        return amounts;
    }

    private static boolean readBoolean(JsonObject obj, String key, boolean fallback) {
        JsonElement el = obj.get(key);
        if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isBoolean()) {
            return el.getAsBoolean();
        }
        return fallback;
    }
}
