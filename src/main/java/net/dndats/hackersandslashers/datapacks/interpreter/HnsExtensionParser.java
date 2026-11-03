package net.dndats.hackersandslashers.datapacks.interpreter;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.dndats.hackersandslashers.utils.helper.HnsParserHelper;

/**
 * Dedicated pure-Java recursive descent parser for the .hns (HOCON-like) and .json formats.
 * Zero external dependencies; converts script content directly into a Gson JsonObject.
 */
public final class HnsExtensionParser {

    private final String input;
    private final int length;
    private int pos = 0;
    private int line = 1;
    private int col = 1;

    private HnsExtensionParser(String input) {
        this.input = input != null ? input : "";
        this.length = this.input.length();
    }

    /**
     * Parses raw .hns or .json content into a Gson JsonObject.
     *
     * @param rawContent The script string to parse.
     * @return The parsed JsonObject.
     * @throws HnsParseException If a syntax error is encountered.
     */
    public static JsonObject parse(String rawContent) throws HnsParseException {
        if (rawContent == null || rawContent.isBlank()) {
            return new JsonObject();
        }
        HnsExtensionParser parser = new HnsExtensionParser(rawContent);
        return parser.parseRoot();
    }

    private JsonObject parseRoot() throws HnsParseException {
        skipWhitespaceAndComments(true);
        if (pos >= length) {
            return new JsonObject();
        }

        // Skip UTF-8 BOM if present
        if (peek() == '\uFEFF') {
            advance();
            skipWhitespaceAndComments(true);
        }

        if (peek() == '{') {
            JsonObject root = readObjectBlock();
            skipWhitespaceAndComments(true);
            if (pos < length) {
                throw error("Unexpected character '" + peek() + "' after root '}'");
            }
            return root;
        }

        return parseObjectEntries(false);
    }

    private JsonObject readObjectBlock() throws HnsParseException {
        int openLine = line;
        int openCol = col;
        advance(); // consume '{'
        return parseObjectEntries(true, openLine, openCol);
    }

    private JsonObject parseObjectEntries(boolean expectClosingBrace) throws HnsParseException {
        return parseObjectEntries(expectClosingBrace, line, col);
    }

    private JsonObject parseObjectEntries(boolean expectClosingBrace, int openLine, int openCol) throws HnsParseException {
        JsonObject obj = new JsonObject();

        while (pos < length) {
            skipWhitespaceAndComments(true);
            if (pos >= length) {
                if (expectClosingBrace) {
                    throw new HnsParseException("Unclosed '{' object block; expected '}'", openLine, openCol);
                }
                break;
            }

            char c = peek();
            if (c == '}') {
                if (!expectClosingBrace) {
                    throw error("Unexpected '}' without matching '{'");
                }
                advance(); // consume '}'
                return obj;
            }

            ParsedKey key = readKey();
            skipWhitespaceAndComments(false);

            if (pos >= length) {
                throw error("Unexpected end of file after key '" + key.name() + "'");
            }

            char next = peek();
            JsonElement value;
            if (next == '=' || next == ':') {
                advance(); // consume '=' or ':'
                skipWhitespaceAndComments(false);
                value = readValue();
            } else if (next == '{') {
                value = readObjectBlock();
            } else if (next == '[') {
                value = readArrayBlock();
            } else {
                throw error("Expected '=', ':', or '{' after key '" + key.name() + "', but found '" + next + "'");
            }

            HnsParserHelper.putValueWithDotPath(obj, key.name(), key.isQuoted(), value);
        }

        if (expectClosingBrace) {
            throw new HnsParseException("Unclosed '{' object block; expected '}'", openLine, openCol);
        }

        return obj;
    }

    private JsonArray readArrayBlock() throws HnsParseException {
        int openLine = line;
        int openCol = col;
        advance(); // consume '['
        JsonArray array = new JsonArray();

        while (pos < length) {
            skipWhitespaceAndComments(true);
            if (pos >= length) {
                throw new HnsParseException("Unclosed '[' array block; expected ']'", openLine, openCol);
            }

            if (peek() == ']') {
                advance(); // consume ']'
                return array;
            }

            JsonElement element = readValue();
            array.add(element);
        }

        throw new HnsParseException("Unclosed '[' array block; expected ']'", openLine, openCol);
    }

    private JsonElement readValue() throws HnsParseException {
        skipWhitespaceAndComments(false);
        if (pos >= length) {
            throw error("Unexpected end of file while expecting a value");
        }

        char c = peek();
        if (c == '{') {
            return readObjectBlock();
        }
        if (c == '[') {
            return readArrayBlock();
        }
        if (c == '"' || c == '\'') {
            return new JsonPrimitive(readQuotedString());
        }

        String raw = readUnquotedValue();
        if (raw.isEmpty()) {
            throw error("Expected value but found '" + c + "'");
        }
        return HnsParserHelper.parsePrimitiveValue(raw);
    }

    private ParsedKey readKey() throws HnsParseException {
        char c = peek();
        if (c == '"' || c == '\'') {
            String quoted = readQuotedString();
            if (quoted.isEmpty()) {
                throw error("Object key cannot be empty");
            }
            return new ParsedKey(quoted, true);
        }

        int startLine = line;
        int startCol = col;
        StringBuilder sb = new StringBuilder();
        while (pos < length) {
            char ch = peek();
            if (ch == '=' || ch == ':' || ch == '{' || ch == '[' || ch == '}' || ch == ']'
                    || ch == ',' || ch == '#' || ch == '\n' || ch == '\r'
                    || (ch == '/' && (peek(1) == '/' || peek(1) == '*'))) {
                break;
            }
            sb.append(advance());
        }

        String key = sb.toString().trim();
        if (key.isEmpty()) {
            throw new HnsParseException("Expected property key but found '" + peek() + "'", startLine, startCol);
        }
        return new ParsedKey(key, false);
    }

    private String readUnquotedValue() {
        StringBuilder sb = new StringBuilder();
        while (pos < length) {
            char ch = peek();
            if (ch == '\n' || ch == '\r' || ch == ',' || ch == '}' || ch == ']' || ch == '#'
                    || (ch == '/' && (peek(1) == '/' || peek(1) == '*'))) {
                break;
            }
            sb.append(advance());
        }
        return sb.toString().trim();
    }

    private String readQuotedString() throws HnsParseException {
        int startLine = line;
        int startCol = col;
        char quoteChar = advance(); // consume opening '"' or '\''

        // Check for triple-quoted multi-line string """..."""
        if (quoteChar == '"' && peek() == '"' && peek(1) == '"') {
            advance();
            advance();
            StringBuilder multi = new StringBuilder();
            while (pos < length) {
                if (peek() == '"' && peek(1) == '"' && peek(2) == '"') {
                    advance();
                    advance();
                    advance();
                    return multi.toString();
                }
                multi.append(advance());
            }
            throw new HnsParseException("Unclosed triple-quoted string literal", startLine, startCol);
        }

        StringBuilder sb = new StringBuilder();
        while (pos < length) {
            char c = advance();
            if (c == quoteChar) {
                return sb.toString();
            }
            if (c == '\n' || c == '\r') {
                throw new HnsParseException("Unclosed string literal before end of line", startLine, startCol);
            }
            if (c == '\\') {
                if (pos >= length) {
                    throw new HnsParseException("Unclosed string escape sequence", startLine, startCol);
                }
                char esc = advance();
                switch (esc) {
                    case '"' -> sb.append('"');
                    case '\'' -> sb.append('\'');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (pos + 4 > length) {
                            throw error("Invalid unicode escape sequence in string");
                        }
                        String hex = input.substring(pos, pos + 4);
                        try {
                            sb.append((char) Integer.parseInt(hex, 16));
                        } catch (NumberFormatException e) {
                            throw error("Invalid hex digits in unicode escape: \\u" + hex);
                        }
                        for (int i = 0; i < 4; i++) {
                            advance();
                        }
                    }
                    default -> sb.append(esc);
                }
            } else {
                sb.append(c);
            }
        }

        throw new HnsParseException("Unclosed string literal", startLine, startCol);
    }

    private void skipWhitespaceAndComments(boolean skipCommas) throws HnsParseException {
        while (pos < length) {
            char c = peek();
            if (c == ' ' || c == '\t' || c == '\r' || c == '\n' || (skipCommas && c == ',')) {
                advance();
            } else if (c == '#') {
                skipLineComment();
            } else if (c == '/' && peek(1) == '/') {
                advance();
                advance();
                skipLineComment();
            } else if (c == '/' && peek(1) == '*') {
                int commentLine = line;
                int commentCol = col;
                advance();
                advance();
                boolean closed = false;
                while (pos < length) {
                    if (peek() == '*' && peek(1) == '/') {
                        advance();
                        advance();
                        closed = true;
                        break;
                    }
                    advance();
                }
                if (!closed) {
                    throw new HnsParseException("Unclosed '/*' block comment", commentLine, commentCol);
                }
            } else {
                break;
            }
        }
    }

    private void skipLineComment() {
        while (pos < length && peek() != '\n') {
            advance();
        }
    }

    private char peek() {
        return pos < length ? input.charAt(pos) : '\0';
    }

    private char peek(int offset) {
        int idx = pos + offset;
        return idx < length ? input.charAt(idx) : '\0';
    }

    private char advance() {
        char c = input.charAt(pos++);
        if (c == '\n') {
            line++;
            col = 1;
        } else if (c != '\r') {
            col++;
        }
        return c;
    }

    private HnsParseException error(String message) {
        return new HnsParseException(message, line, col);
    }

    private record ParsedKey(String name, boolean isQuoted) {
    }

    /**
     * Exception thrown when a syntax error is detected during .hns or .json parsing.
     */
    public static class HnsParseException extends Exception {
        private final int line;
        private final int column;

        public HnsParseException(String message, int line, int column) {
            super(message);
            this.line = line;
            this.column = column;
        }

        public int getLine() {
            return line;
        }

        public int getColumn() {
            return column;
        }
    }
}

