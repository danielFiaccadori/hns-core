package net.dndats.hnscript.utils.helper;

import net.dndats.hnscript.exception.ErrorCodeEnum;
import net.dndats.hnscript.exception.HnsParseException;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class HnsStringHelper {

    public record QuotedStringResult(String value, int nextPos, int nextLine, int nextCol) {}

    public record InterpolationSegment(boolean isExpression, String content, int lineOffset, int colOffset) {}

    private HnsStringHelper() {
    }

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

    public static boolean containsInterpolation(@Nullable String text) {
        return text != null && text.contains("${");
    }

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

