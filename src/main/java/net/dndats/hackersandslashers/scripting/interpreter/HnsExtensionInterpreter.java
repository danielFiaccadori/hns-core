package net.dndats.hackersandslashers.scripting.interpreter;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser.HnsParseException;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.HnsParserHelper;
import org.jetbrains.annotations.Nullable;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/**
 * Diagnostic and execution gateway for interpreting HnS script resources.
 * Validates root object declaration integrity and routes parsing errors to FancyLogger.
 */
public final class HnsExtensionInterpreter {

    private HnsExtensionInterpreter() {
        // Utility class with static interpreter methods
    }

    /**
     * Interprets a script stream from a Reader into a structured ParsedHnsScript.
     *
     * @param reader     Reader delivering script text.
     * @param sourceName Descriptive file or resource identifier for diagnostics.
     * @return The ParsedHnsScript, or null if parsing failed.
     */
    @Nullable
    public static ParsedHnsScript interpretScript(Reader reader, String sourceName) {
        if (reader == null) {
            FancyLogger.recordDatapackError("HNS_INTERPRETER", sourceName,
                    "Reader provided for interpretation was null.",
                    "Verify the resource exists before attempting to parse.");
            return null;
        }

        try {
            StringBuilder contentBuilder = new StringBuilder();
            BufferedReader buffered = reader instanceof BufferedReader br ? br : new BufferedReader(reader);
            char[] buffer = new char[4096];
            int read;
            while ((read = buffered.read(buffer, 0, buffer.length)) != -1) {
                contentBuilder.append(buffer, 0, read);
            }
            return interpretScript(contentBuilder.toString(), sourceName);
        } catch (Exception e) {
            FancyLogger.recordDatapackError("HNS_IO_ERROR", sourceName,
                    "Failed to read script stream: " + e.getMessage(),
                    "Check the file encoding (must be UTF-8) and file integrity.");
            HackersAndSlashers.LOGGER.error("Unexpected error reading .hns script {}:", sourceName, e);
            return null;
        }
    }

    /**
     * Interprets a script stream from an InputStream into a structured ParsedHnsScript.
     *
     * @param stream     InputStream containing UTF-8 script content.
     * @param sourceName Descriptive file or resource identifier for diagnostics.
     * @return The ParsedHnsScript, or null if parsing failed.
     */
    @Nullable
    public static ParsedHnsScript interpretScript(InputStream stream, String sourceName) {
        if (stream == null) {
            FancyLogger.recordDatapackError("HNS_INTERPRETER", sourceName,
                    "InputStream provided for interpretation was null.",
                    "Verify that the resource stream was properly opened.");
            return null;
        }

        try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return interpretScript(reader, sourceName);
        } catch (Exception e) {
            FancyLogger.recordDatapackError("HNS_IO_ERROR", sourceName,
                    "Failed to read input stream: " + e.getMessage(),
                    "Check file access permissions and resource availability.");
            return null;
        }
    }

    /**
     * Interprets raw script text into a structured ParsedHnsScript.
     * Enforces single root object declaration rules and records granular diagnostics.
     *
     * @param rawContent Raw script string.
     * @param sourceName Descriptive file or resource identifier for diagnostics.
     * @return The ParsedHnsScript, or null if parsing failed.
     */
    @Nullable
    public static ParsedHnsScript interpretScript(String rawContent, String sourceName) {
        if (rawContent == null || rawContent.isBlank()) {
            return null;
        }

        try {
            return HnsExtensionParser.parseScript(rawContent, sourceName);
        } catch (HnsParseException e) {
            String msg = e.getMessage();
            String errorMsg = HnsParserHelper.formatParseError(sourceName, e.getLine(), e.getColumn(), msg);

            if (msg.contains("No scriptable root object block declared")) {
                FancyLogger.recordDatapackError("HNS_MISSING_ROOT_OBJECT", sourceName, errorMsg,
                        "Wrap your script in an explicit root object block (e.g. 'combat_script { ... }', 'augment { ... }', 'fightstyle { ... }').");
            } else if (msg.contains("multiple root object blocks")) {
                FancyLogger.recordDatapackError("HNS_MULTIPLE_ROOT_OBJECTS", sourceName, errorMsg,
                        "Only one root object declaration is permitted per .hns file.");
            } else if (msg.contains("Unknown root object type")) {
                FancyLogger.recordDatapackError("HNS_UNKNOWN_ROOT_TYPE", sourceName, errorMsg,
                        "Declare a supported root object type: combat_script, augment, fightstyle, move, mob_modifiers, envelopment, trail.");
            } else {
                FancyLogger.recordDatapackError("HNS_SYNTAX_ERROR", sourceName, errorMsg,
                        "Check .hns syntax, unmatched braces, or unclosed quotes.");
            }

            HackersAndSlashers.LOGGER.error("Failed to parse .hns script {}: {}", sourceName, errorMsg);
            return null;
        } catch (Exception e) {
            FancyLogger.recordDatapackError("HNS_INTERPRETER_ERROR", sourceName,
                    "Error parsing script content: " + e.getMessage(),
                    "Check field formatting and syntax in .hns script.");
            HackersAndSlashers.LOGGER.error("Unexpected error interpreting .hns script {}:", sourceName, e);
            return null;
        }
    }

    /**
     * Interprets a script stream into a JsonObject for backwards compatibility.
     *
     * @param reader     Reader delivering script text.
     * @param sourceName Descriptive file or resource identifier for diagnostics.
     * @return Parsed JsonObject, or null if parsing failed.
     */
    @Nullable
    public static JsonObject interpret(Reader reader, String sourceName) {
        ParsedHnsScript script = interpretScript(reader, sourceName);
        return script != null ? script.rootObject() : null;
    }

    /**
     * Interprets an InputStream into a JsonObject for backwards compatibility.
     *
     * @param stream     InputStream containing UTF-8 script content.
     * @param sourceName Descriptive file or resource identifier for diagnostics.
     * @return Parsed JsonObject, or null if parsing failed.
     */
    @Nullable
    public static JsonObject interpret(InputStream stream, String sourceName) {
        ParsedHnsScript script = interpretScript(stream, sourceName);
        return script != null ? script.rootObject() : null;
    }

    /**
     * Interprets raw script text into a JsonObject for backwards compatibility.
     *
     * @param rawContent Raw script string.
     * @param sourceName Descriptive file or resource identifier for diagnostics.
     * @return Parsed JsonObject, or null if parsing failed.
     */
    @Nullable
    public static JsonObject interpret(String rawContent, String sourceName) {
        ParsedHnsScript script = interpretScript(rawContent, sourceName);
        return script != null ? script.rootObject() : null;
    }
}
