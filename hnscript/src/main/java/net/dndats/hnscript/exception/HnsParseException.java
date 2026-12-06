package net.dndats.hnscript.exception;

import org.jetbrains.annotations.Nullable;

/**
 * Exception thrown when lexing, parsing, or validating an {@code .hns} script fails,
 * carrying a structured {@link ErrorCodeEnum}, source identifier, and 1-based line/column coordinates.
 */
public class HnsParseException extends Exception {

    private final ErrorCodeEnum errorCode;
    @Nullable
    private final String sourceName;
    private final int line;
    private final int column;
    @Nullable
    private final String detailMessage;

    public HnsParseException(ErrorCodeEnum errorCode, @Nullable String sourceName, int line, int column) {
        this(null, null, errorCode, sourceName, line, column);
    }

    public HnsParseException(@Nullable String message, ErrorCodeEnum errorCode, @Nullable String sourceName, int line, int column) {
        this(message, null, errorCode, sourceName, line, column);
    }

    public HnsParseException(@Nullable String message, ErrorCodeEnum errorCode, int line, int column) {
        this(message, null, errorCode, null, line, column);
    }

    public HnsParseException(@Nullable String message, int line, int column) {
        this(message, null, ErrorCodeEnum.GENERAL_SYNTAX_ERROR, null, line, column);
    }

    public HnsParseException(
            @Nullable String message,
            @Nullable Throwable cause,
            @Nullable ErrorCodeEnum errorCode,
            @Nullable String sourceName,
            int line,
            int column
    ) {
        super(formatMessage(
                errorCode != null ? errorCode : ErrorCodeEnum.GENERAL_SYNTAX_ERROR,
                message,
                sourceName,
                line,
                column
        ), cause);
        this.errorCode = errorCode != null ? errorCode : ErrorCodeEnum.GENERAL_SYNTAX_ERROR;
        this.sourceName = sourceName;
        this.line = line;
        this.column = column;
        this.detailMessage = message;
    }

    private static String formatMessage(
            ErrorCodeEnum errorCode,
            @Nullable String detailMessage,
            @Nullable String sourceName,
            int line,
            int column
    ) {
        String location = (sourceName != null && !sourceName.isBlank())
                ? sourceName + ":" + line + ":" + column
                : "line " + line + ", column " + column;
        String detail = (detailMessage != null && !detailMessage.isBlank())
                ? detailMessage
                : errorCode.getMessage();
        return "[" + errorCode.getCode() + "] " + detail + " at " + location
                + " (Suggestion: " + errorCode.getSolutionSuggestion() + ")";
    }

    public ErrorCodeEnum getErrorCode() {
        return errorCode;
    }

    @Nullable
    public String getSourceName() {
        return sourceName;
    }

    public int getLine() {
        return line;
    }

    public int getColumn() {
        return column;
    }

    /**
     * Returns the raw detail message without the formatted code/location/suggestion prefix.
     */
    public String getRawMessage() {
        return (this.detailMessage != null && !this.detailMessage.isBlank())
                ? this.detailMessage
                : this.errorCode.getMessage();
    }
}
