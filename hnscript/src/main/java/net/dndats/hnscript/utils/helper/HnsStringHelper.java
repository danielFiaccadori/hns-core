package net.dndats.hnscript.utils.helper;

import net.dndats.hnscript.exception.ErrorCodeEnum;
import net.dndats.hnscript.exception.HnsParseException;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Stateless helper centralizing quoted string scanning, escape sequence decoding,
 * string interpolation segmentation, and numeric interpolation formatting for HnScript parsers and AST.
 */
public final class HnsStringHelper {

    /**
     * Result of reading a quoted or triple-quoted string literal along with updated cursor coordinates.
     *
     * @param value    Decoded string content without outer quotes.
     * @param nextPos  Index immediately after the closing quote sequence.
     * @param nextLine 1-based line number immediately after the closing quote sequence.
     * @param nextCol  1-based column number immediately after the closing quote sequence.
     */
    public record QuotedStringResult(String value, int nextPos, int nextLine, int nextCol) {}

    /**
     * Segment produced when splitting a string with {@code ${...}} interpolation blocks.
     *
     * @param isExpression {@code true} when {@code content} is an embedded expression inside {@code ${...}}.
     * @param content      Literal text or raw expression text.
     * @param lineOffset   0-based line offset relative to the start of the enclosing string.
     * @param colOffset    0-based column offset when on {@code lineOffset == 0}, or 1-based column on subsequent lines.
     */
    public record InterpolationSegment(boolean isExpression, String content, int lineOffset, int colOffset) {}

    private HnsStringHelper() {
    }

    /**
     * Reads a quoted ({@code "..."} or {@code '...'}) or triple-quoted ({@code """..."""}) string literal
     * starting at {@code startPos}, decoding escape sequences and preserving accurate line/column positions.
     *
     * @param input     Full source buffer.
     * @param startPos  Index of the opening quote character.
     * @param startLine 1-based line number at {@code startPos}.
     * @param startCol  1-based column number at {@code startPos}.
     * @return Decoded string and updated cursor position.
     * @throws HnsParseException If the string literal or an escape sequence is malformed.
     */
    public static QuotedStringResult readQuotedString(
            String input,
            int startPos,
            int startLine,
            int startCol
    ) throws HnsParseException {
        int length = input.length();
        int pos = startPos;
        int line = startLine;
        int col = startCol;

        char quoteChar = input.charAt(pos++);
        col++;

        if (quoteChar == '"'
                && pos + 1 < length
                && input.charAt(pos) == '"'
                && input.charAt(pos + 1) == '"') {
            pos += 2;
            col += 2;
            StringBuilder multi = new StringBuilder();
            while (pos < length) {
                if (pos + 2 < length
                        && input.charAt(pos) == '"'
                        && input.charAt(pos + 1) == '"'
                        && input.charAt(pos + 2) == '"') {
                    pos += 3;
                    col += 3;
                    return new QuotedStringResult(multi.toString(), pos, line, col);
                }
                char ch = input.charAt(pos++);
                if (ch == '\n') {
                    line++;
                    col = 1;
                } else {
                    col++;
                }
                multi.append(ch);
            }
            throw new HnsParseException("Unclosed triple-quoted string literal", ErrorCodeEnum.UNCLOSED_TRIPLE_STRING, startLine, startCol);
        }

        StringBuilder sb = new StringBuilder();
        while (pos < length) {
            char c = input.charAt(pos++);
            if (c == '\n') {
                line++;
                col = 1;
                throw new HnsParseException("Unclosed string literal before end of line", ErrorCodeEnum.UNCLOSED_STRING, startLine, startCol);
            }
            if (c == '\r') {
                col++;
                throw new HnsParseException("Unclosed string literal before end of line", ErrorCodeEnum.UNCLOSED_STRING, startLine, startCol);
            }
            col++;

            if (c == quoteChar) {
                return new QuotedStringResult(sb.toString(), pos, line, col);
            }

            if (c == '\\') {
                if (pos >= length) {
                    throw new HnsParseException("Unterminated escape sequence", ErrorCodeEnum.UNTERMINATED_ESCAPE, line, col);
                }
                char esc = input.charAt(pos++);
                col++;
                switch (esc) {
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case '"' -> sb.append('"');
                    case '\'' -> sb.append('\'');
                    case '\\' -> sb.append('\\');
                    case 'u' -> {
                        if (pos + 4 > length) {
                            throw new HnsParseException("Incomplete unicode escape sequence", ErrorCodeEnum.INVALID_UNICODE_ESCAPE, line, col);
                        }
                        String hex = input.substring(pos, pos + 4);
                        pos += 4;
                        col += 4;
                        try {
                            sb.append((char) Integer.parseInt(hex, 16));
                        } catch (NumberFormatException e) {
                            throw new HnsParseException("Invalid unicode escape: \\u" + hex, ErrorCodeEnum.INVALID_UNICODE_ESCAPE, line, col);
                        }
                    }
                    default -> sb.append(esc);
                }
            } else {
                sb.append(c);
            }
        }

        throw new HnsParseException("Unclosed string literal", ErrorCodeEnum.UNCLOSED_STRING, startLine, startCol);
    }

    /**
     * Checks whether the string contains at least one {@code ${...}} interpolation token.
     *
     * @param text The raw decoded string value.
     * @return {@code true} if an interpolation sequence may be present.
     */
    public static boolean containsInterpolation(@Nullable String text) {
        return text != null && text.contains("${");
    }

    /**
     * Splits a string into alternating literal text and {@code ${expression}} segments.
     * Respects nested braces and string literals inside embedded expressions.
     *
     * @param text The string to segment.
     * @return Ordered list of literal and expression segments.
     * @throws HnsParseException If an interpolation block is unclosed or empty.
     */
    public static List<InterpolationSegment> splitInterpolation(String text) throws HnsParseException {
        List<InterpolationSegment> segments = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return segments;
        }

        StringBuilder literalBuffer = new StringBuilder();
        int len = text.length();
        int lineOffset = 0;
        int colOffset = 0;

        int literalStartLineOffset = 0;
        int literalStartColOffset = 0;

        int i = 0;
        while (i < len) {
            char c = text.charAt(i);
            if (c == '$' && i + 1 < len && text.charAt(i + 1) == '{') {
                if (!literalBuffer.isEmpty()) {
                    segments.add(new InterpolationSegment(false, literalBuffer.toString(), literalStartLineOffset, literalStartColOffset));
                    literalBuffer.setLength(0);
                }

                int exprStartLineOffset = lineOffset;
                int exprStartColOffset = colOffset + 2;
                i += 2;
                colOffset += 2;

                int exprStart = i;
                int braceDepth = 1;
                while (i < len && braceDepth > 0) {
                    char inner = text.charAt(i);
                    if (inner == '"' || inner == '\'') {
                        char quote = inner;
                        i++;
                        colOffset++;
                        while (i < len && text.charAt(i) != quote) {
                            if (text.charAt(i) == '\\' && i + 1 < len) {
                                i++;
                                colOffset++;
                            }
                            if (text.charAt(i) == '\n') {
                                lineOffset++;
                                colOffset = 0;
                            } else {
                                colOffset++;
                            }
                            i++;
                        }
                        if (i < len) {
                            i++;
                            colOffset++;
                        }
                        continue;
                    }
                    if (inner == '{') {
                        braceDepth++;
                    } else if (inner == '}') {
                        braceDepth--;
                        if (braceDepth == 0) {
                            break;
                        }
                    }
                    if (inner == '\n') {
                        lineOffset++;
                        colOffset = 0;
                    } else {
                        colOffset++;
                    }
                    i++;
                }

                if (braceDepth > 0) {
                    throw new HnsParseException("Unclosed '${...}' string interpolation expression", ErrorCodeEnum.UNCLOSED_INTERPOLATION, exprStartLineOffset + 1, exprStartColOffset + 1);
                }

                String exprText = text.substring(exprStart, i).trim();
                if (exprText.isEmpty()) {
                    throw new HnsParseException("Empty '${}' string interpolation expression", ErrorCodeEnum.EMPTY_INTERPOLATION, exprStartLineOffset + 1, exprStartColOffset + 1);
                }
                segments.add(new InterpolationSegment(true, exprText, exprStartLineOffset, exprStartColOffset));

                i++; // consume closing '}'
                colOffset++;
                literalStartLineOffset = lineOffset;
                literalStartColOffset = colOffset;
            } else {
                literalBuffer.append(c);
                if (c == '\n') {
                    lineOffset++;
                    colOffset = 0;
                } else {
                    colOffset++;
                }
                i++;
            }
        }

        if (!literalBuffer.isEmpty()) {
            segments.add(new InterpolationSegment(false, literalBuffer.toString(), literalStartLineOffset, literalStartColOffset));
        }

        return segments;
    }

    /**
     * Formats an evaluated expression value into a clean string suitable for interpolation output.
     *
     * @param val Evaluated runtime or static value.
     * @return Formatted representation (empty string for {@code null}, clean integers for whole numbers).
     */
    public static String formatInterpolatedValue(@Nullable Object val) {
        if (val == null) {
            return "";
        }
        if (val instanceof Number n) {
            double d = n.doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                return String.valueOf(d);
            }
            if (d == 0.0) {
                return "0";
            }
            if (Math.floor(d) == d) {
                return String.valueOf((long) d);
            }
            return BigDecimal.valueOf(d).stripTrailingZeros().toPlainString();
        }
        return String.valueOf(val);
    }

    /**
     * Preserves 32-bit integer representation for whole-number constants whose source expression
     * contains no decimal point, while keeping decimal-point literals and fractional values as {@link Double}.
     *
     * @param value      Evaluated value from an expression.
     * @param exprSource Raw expression source text.
     * @return Normalized constant value.
     */
    @Nullable
    public static Object normalizeConstantValue(@Nullable Object value, @Nullable String exprSource) {
        if ((exprSource == null || !exprSource.contains("."))
                && value instanceof Double d
                && !Double.isNaN(d)
                && !Double.isInfinite(d)
                && Math.rint(d) == d
                && d >= Integer.MIN_VALUE
                && d <= Integer.MAX_VALUE) {
            return d.intValue();
        }
        return value;
    }
}

