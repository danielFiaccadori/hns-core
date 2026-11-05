package net.dndats.hackersandslashers.scripting.interpreter;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser.HnsParseException;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.HnsParserHelper;
import org.jetbrains.annotations.Nullable;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

public final class HnsExtensionInterpreter {

    private HnsExtensionInterpreter() {
        // Utility class with static interpreter methods
    }

    /**
     * Interprets an .hns or JSON content stream from a Reader into a JsonObject.
     *
     * @param reader     Reader delivering the script content.
     * @param sourceName Descriptive name or file identifier for diagnostics.
     * @return Parsed JsonObject, or null if parsing failed.
     */
    @Nullable
    public static JsonObject interpret(Reader reader, String sourceName) {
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
            return interpret(contentBuilder.toString(), sourceName);
        } catch (Exception e) {
            FancyLogger.recordDatapackError("HNS_IO_ERROR", sourceName,
                    "Failed to read script stream: " + e.getMessage(),
                    "Check the file encoding (must be UTF-8) and file integrity.");
            HackersAndSlashers.LOGGER.error("Unexpected error reading .hns script {}:", sourceName, e);
            return null;
        }
    }

    /**
     * Interprets an .hns or JSON content stream from an InputStream into a JsonObject.
     *
     * @param stream     InputStream containing UTF-8 script content.
     * @param sourceName Descriptive name or file identifier for diagnostics.
     * @return Parsed JsonObject, or null if parsing failed.
     */
    @Nullable
    public static JsonObject interpret(InputStream stream, String sourceName) {
        if (stream == null) {
            FancyLogger.recordDatapackError("HNS_INTERPRETER", sourceName,
                    "InputStream provided for interpretation was null.",
                    "Verify that the resource stream was properly opened.");
            return null;
        }

        try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return interpret(reader, sourceName);
        } catch (Exception e) {
            FancyLogger.recordDatapackError("HNS_IO_ERROR", sourceName,
                    "Failed to read input stream: " + e.getMessage(),
                    "Check file access permissions and resource availability.");
            return null;
        }
    }

    /**
     * Interprets a raw script string directly into a JsonObject via HnsExtensionParser.
     *
     * @param rawContent Raw .hns or JSON content.
     * @param sourceName Descriptive name or file identifier for diagnostics.
     * @return Parsed JsonObject, or null if parsing failed.
     */
    @Nullable
    public static JsonObject interpret(String rawContent, String sourceName) {
        if (rawContent == null || rawContent.isBlank()) {
            return new JsonObject();
        }

        try {
            return HnsExtensionParser.parse(rawContent);
        } catch (HnsParseException e) {
            String errorMsg = HnsParserHelper.formatParseError(sourceName, e.getLine(), e.getColumn(), e.getMessage());
            FancyLogger.recordDatapackError("HNS_SYNTAX_ERROR", sourceName, errorMsg,
                    "Check .hns syntax, unmatched braces, or unclosed quotes.");
            HackersAndSlashers.LOGGER.error("Syntax error in .hns script {}", errorMsg);
            return null;
        } catch (Exception e) {
            FancyLogger.recordDatapackError("HNS_INTERPRETER_ERROR", sourceName,
                    "Error parsing script content: " + e.getMessage(),
                    "Check field formatting and syntax in .hns script.");
            HackersAndSlashers.LOGGER.error("Unexpected error interpreting .hns script {}:", sourceName, e);
            return null;
        }
    }
}
