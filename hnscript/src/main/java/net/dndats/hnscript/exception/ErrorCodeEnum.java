package net.dndats.hnscript.exception;

public enum ErrorCodeEnum {

    EMPTY_SCRIPT("HNS-101", "Empty script file", "Write at least one top-level HnScript object declaration inside the .hns file."),
    MISSING_OBJECT("HNS-102", "Missing root object", "Wrap the script in a valid top-level HnScript object block (e.g. 'event_emitter { ... }' or a registered domain object)."),
    UNKNOWN_ROOT_TYPE("HNS-103", "Unknown root object type", "Declare a registered root object type supported by the active HnScript domains (e.g. 'event_emitter' or a host-mod domain)."),
    MULTIPLE_ROOT_OBJECTS("HNS-104", "Multiple root object blocks", "Keep only one top-level object declaration per .hns file."),
    UNEXPECTED_TRAILING_CONTENT("HNS-105", "Unexpected trailing content", "Remove extra tokens or characters after the closing '}' of the root block."),
    EXPECTED_OPENING_BRACE("HNS-106", "Expected opening '{'", "Open the declared block with '{'."),
    UNCLOSED_BRACE("HNS-107", "Unclosed '{' block", "Add a matching '}' to close the opened block."),
    UNEXPECTED_CLOSING_BRACE("HNS-108", "Unexpected '}'", "Remove the stray '}' or check brace matching in the surrounding block."),
    UNCLOSED_ARRAY("HNS-109", "Unclosed '[' array", "Add a matching ']' to close the array literal."),
    UNEXPECTED_EOF("HNS-110", "Unexpected end of file", "Complete the unfinished declaration, value, or block before the end of the file."),

    UNCLOSED_STRING("HNS-201", "Unclosed string literal", "Close the string literal with a matching quote before the end of the line or file."),
    UNCLOSED_TRIPLE_STRING("HNS-202", "Unclosed multi-line string literal", "Close the multi-line string literal with '\"\"\"'."),
    UNTERMINATED_ESCAPE("HNS-203", "Unterminated escape sequence", "Complete the escape sequence after '\\' (e.g. '\\n', '\\\"', '\\\\')."),
    INVALID_UNICODE_ESCAPE("HNS-204", "Invalid unicode escape sequence", "Provide four hexadecimal digits after '\\u' (e.g. '\\u00A7')."),
    UNCLOSED_COMMENT("HNS-205", "Unclosed multi-line comment", "Close the multi-line comment with '*/'."),
    UNCLOSED_INTERPOLATION("HNS-206", "Unclosed string interpolation", "Close the '${...}' interpolation expression with '}'."),
    EMPTY_INTERPOLATION("HNS-207", "Empty string interpolation", "Provide an expression inside '${...}'."),

    EXPECTED_PROPERTY_KEY("HNS-301", "Expected property key", "Provide a valid identifier or quoted key name."),
    EMPTY_PROPERTY_KEY("HNS-302", "Empty property key", "Use a non-empty key name before '=', ':', or '{'."),
    EXPECTED_ASSIGNMENT_OR_BLOCK("HNS-303", "Expected '=', ':', or '{'", "Follow the property key with '=', ':', or a '{ ... }' block."),
    EXPECTED_VALUE("HNS-304", "Expected value", "Provide a literal, array, object block, or expression on the right-hand side."),
    EXPECTED_FALLBACK_IDENTIFIER("HNS-305", "Expected fallback identifier after '|'", "Specify a valid fallback ID or key after the '|' operator."),
    INVALID_IDENTIFIER("HNS-306", "Invalid identifier", "Use a valid HnScript identifier matching syntax rules."),
    REDECLARED_ID_IN_BLOCK("HNS-307", "Cannot redeclare 'id' inside parameterized block", "Only supply parameter overrides inside '{ ... }'; the ID is already bound by the outer reference."),
    UNEXPECTED_TOKEN("HNS-308", "Unexpected token", "Check the syntax and delimiters around this token."),

    INVALID_VARIABLE_SCOPE("HNS-401", "Invalid variable scope", "Place 'static var', 'local var', 'persistent var', and 'param var' only in their permitted scopes."),
    INVALID_VISIBILITY_SCOPE("HNS-402", "Invalid visibility modifier placement", "Use 'public' or 'private' only at file root or top-level object scope."),
    RESERVED_IDENTIFIER("HNS-403", "Reserved identifier", "Choose a variable or parameter name that is not a reserved HnScript keyword."),
    INVALID_VARIABLE_NAME("HNS-404", "Invalid variable name", "Variable and parameter names cannot contain '.' or ':' characters."),
    DUPLICATE_VARIABLE("HNS-405", "Duplicate variable or parameter declaration", "Rename the declaration or reuse the existing variable."),
    UNDECLARED_VARIABLE("HNS-406", "Undeclared variable", "Declare the variable with 'local var', 'persistent var', 'static var', or 'param var' before using or assigning it."),
    IMMUTABLE_STATIC_REASSIGN("HNS-407", "Cannot reassign 'static var'", "Use 'local var' or 'persistent var' for values that change at runtime."),
    EXPECTED_VAR_KEYWORD("HNS-408", "Expected 'var' keyword", "Follow 'param', 'local', 'static', or 'persistent' with 'var'."),
    EXPECTED_INITIALIZER("HNS-409", "Expected variable initializer", "Provide an initial expression after '=' when declaring the variable."),

    EVENTS_NOT_ALLOWED("HNS-501", "'events' block not allowed", "Remove the 'events' block or move it into a script type that supports events."),
    EVENT_NOT_ALLOWED_IN_VISUAL("HNS-502", "Combat event not allowed in visual-only script", "Use only visual-safe events (such as 'onImpact') inside visual-only scripts."),
    UNKNOWN_EVENT("HNS-503", "Unknown event trigger", "Use a registered combat, ability, or lifecycle event trigger name."),
    INVALID_ACTION("HNS-504", "Invalid or unsupported action", "Verify the action name and capability rules (gameplay actions cannot run in visual-only blocks)."),
    INVALID_AUDIENCE("HNS-505", "Invalid action audience modifier", "Use 'for self' or 'for all' only on audiovisual actions that support audience targeting."),
    INVALID_CONDITION_SYNTAX("HNS-506", "Invalid control-flow syntax", "Check delimiters and blocks in 'if', 'else if', 'else', 'switch', 'repeatWhile', 'afterTicks', or 'onEveryInteraction'."),
    DUPLICATE_SWITCH_DEFAULT("HNS-507", "Duplicate 'default' branch in 'switch'", "Keep at most one 'default { ... }' branch inside a 'switch' block."),
    MISSING_SRS_STOP_WHEN("HNS-508", "Missing mandatory 'stopWhen' clause", "Add a 'stopWhen' condition to the 'onEveryInteraction' Safe Repetition Structure."),
    INVALID_LIBRARY_CALL("HNS-509", "Invalid library or built-in function call", "Check the library namespace, function name, argument count, and call syntax."),
    INVALID_EXPRESSION("HNS-510", "Invalid expression", "Check operators, parentheses, dotted references, and operands in this expression."),
    INVALID_AT_SCOPE("HNS-511", "Invalid 'at' target scope", "Use a valid entity event parameter or spatial selector in the 'at <target> { ... }' block."),
    GENERAL_SYNTAX_ERROR("HNS-599", "HnScript syntax error", "Check .hns syntax, unmatched braces, or unclosed quotes.");

    private final String code;
    private final String message;
    private final String solutionSuggestion;

    ErrorCodeEnum(String code, String message, String solutionSuggestion) {
        this.code = code;
        this.message = message;
        this.solutionSuggestion = solutionSuggestion;
    }

    public String getCode() {
        return code;
    }

    public String getSolutionSuggestion() {
        return solutionSuggestion;
    }

    public String getMessage() {
        return message;
    }
}
