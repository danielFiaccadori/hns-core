package net.dndats.hnscript.utils.helper;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.scripting.events.ScriptEventRegistry;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.events.EventDomain;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility helper responsible for parsing and resolving JPA-style event trigger strings
 * into canonical CombatEventTrigger instances.
 */
public class CombatEventParser {

    private static final Map<String, CombatEventTrigger> PARSE_CACHE = new ConcurrentHashMap<>();
    private static final Pattern EVERY_PREFIX_PATTERN = Pattern.compile("^(?:every)?(\\d+)(.*)$");
    private static final Pattern RANDOM_PREFIX_PATTERN = Pattern.compile("^(?:random|chance)(\\d+)(.*)$");

    /**
     * Parses an event name string into a validated CombatEventTrigger.
     * Supports JPA-style naming (e.g. "onAttackPost", "on3AttackHit"), snake_case, and registered legacy aliases.
     *
     * @param rawEvent The event name string from datapack JSON.
     * @return The resolved CombatEventTrigger, or null if invalid or unrecognized.
     */
    public static CombatEventTrigger parse(String rawEvent) {
        HnsBootstrapManager.ensureBootstrapped();
        if (rawEvent == null || rawEvent.isBlank()) {
            return null;
        }

        CombatEventTrigger cached = PARSE_CACHE.get(rawEvent);
        if (cached != null) {
            return cached;
        }

        CombatEventTrigger resolved = resolveInternal(rawEvent);
        if (resolved != null) {
            PARSE_CACHE.put(rawEvent, resolved);
        }
        return resolved;
    }

    /**
     * Resolves the event trigger from registered aliases, prefix stripping, cadence parsing, and domain/phase matching.
     */
    private static CombatEventTrigger resolveInternal(String raw) {
        String trimmed = raw.trim();

        // 1. Direct alias check without modification
        for (EventDomain domain : ScriptEventRegistry.getAllDomains()) {
            EventPhase aliasPhase = domain.getAliasPhase(trimmed);
            if (aliasPhase != null) {
                return new CombatEventTrigger(domain, aliasPhase);
            }
        }

        // 2. Strip "on" prefix (case-insensitive) if present
        String candidate = trimmed;
        if (candidate.toLowerCase(Locale.ROOT).startsWith("on")) {
            candidate = candidate.substring(2);
        }
        candidate = candidate.replace("_", "").toLowerCase(Locale.ROOT);

        // 3. Extract cadence and chance modifiers
        int everyCount = 1;
        float chance = 1.0f;
        boolean modified = true;
        while (modified) {
            modified = false;
            Matcher everyMatcher = EVERY_PREFIX_PATTERN.matcher(candidate);
            if (everyMatcher.matches()) {
                try {
                    int parsed = Integer.parseInt(everyMatcher.group(1));
                    if (parsed > 0) {
                        everyCount = parsed;
                    }
                } catch (NumberFormatException ignored) {}
                candidate = everyMatcher.group(2);
                modified = true;
                continue;
            }

            Matcher randomMatcher = RANDOM_PREFIX_PATTERN.matcher(candidate);
            if (randomMatcher.matches()) {
                try {
                    int pct = Integer.parseInt(randomMatcher.group(1));
                    if (pct > 0 && pct <= 100) {
                        chance = pct / 100.0f;
                    }
                } catch (NumberFormatException ignored) {}
                candidate = randomMatcher.group(2);
                modified = true;
                continue;
            }
        }

        // 4. Check aliases with stripped candidate (e.g. "on" + candidate or candidate)
        for (EventDomain domain : ScriptEventRegistry.getAllDomains()) {
            EventPhase aliasPhase = domain.getAliasPhase(candidate);
            if (aliasPhase == null) {
                aliasPhase = domain.getAliasPhase("on" + candidate);
            }
            if (aliasPhase != null) {
                return new CombatEventTrigger(domain, aliasPhase, everyCount, chance);
            }
        }

        // 5. Match registered domain prefix
        for (EventDomain domain : ScriptEventRegistry.getAllDomains()) {
            String domainName = domain.getName().toLowerCase(Locale.ROOT);
            if (candidate.startsWith(domainName)) {
                String phaseSuffix = candidate.substring(domainName.length());
                EventPhase phase = EventPhase.fromString(phaseSuffix);

                if (phase != null) {
                    if (domain.isSupported(phase)) {
                        return new CombatEventTrigger(domain, phase, everyCount, chance);
                    } else {
                        HnScriptMod.LOGGER.warn("Combat domain '{}' does not support phase '{}' (from event '{}'). Supported: {}",
                                domain.getName(), phase, raw, domain.getSupportedPhases());
                        return null;
                    }
                }
            }
        }

        return null;
    }

    /**
     * Clears the trigger parse cache (useful during datapack reload).
     */
    public static void clearCache() {
        PARSE_CACHE.clear();
    }
}
