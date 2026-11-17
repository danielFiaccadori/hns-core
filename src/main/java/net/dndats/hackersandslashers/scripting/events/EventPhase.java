package net.dndats.hackersandslashers.scripting.events;

import java.util.Locale;

/**
 * Enumeration representing the execution phase of a combat event.
 */
public enum EventPhase {
    PRE,
    DURING,
    POST,
    HIT,
    CRIT,
    SUCCESS,
    FAIL,
    PULL,
    BREAK,
    RECOVER,
    INSTANT,
    INPUT;

    /**
     * Resolves an EventPhase from a string identifier, supporting common synonyms.
     *
     * @param str The string name or alias.
     * @return The matched EventPhase, or null if unrecognized.
     */
    public static EventPhase fromString(String str) {
        if (str == null || str.isEmpty()) {
            return null;
        }

        String normalized = str.toUpperCase(Locale.ROOT).replace("_", "");
        return switch (normalized) {
            case "PRE", "START", "PRESS", "BEGIN", "WINDUP" -> PRE;
            case "DURING", "ACTIVE", "TICK", "HOLD", "LOOP", "CHARGING" -> DURING;
            case "POST", "RELEASE", "END", "FINISH", "RECOVERY" -> POST;
            case "HIT", "IMPACT" -> HIT;
            case "CRIT", "CRITICAL" -> CRIT;
            case "SUCCESS", "SUCCEED" -> SUCCESS;
            case "FAIL", "FAILED", "FAILURE" -> FAIL;
            case "PULL" -> PULL;
            case "BREAK" -> BREAK;
            case "RECOVER", "RECOVERYPHASE" -> RECOVER;
            case "INSTANT", "ANY" -> INSTANT;
            case "INPUT" -> INPUT;
            default -> {
                try {
                    yield EventPhase.valueOf(normalized);
                } catch (IllegalArgumentException e) {
                    yield null;
                }
            }
        };
    }
}
