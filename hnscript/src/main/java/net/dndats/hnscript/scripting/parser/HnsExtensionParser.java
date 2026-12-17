package net.dndats.hnscript.scripting.parser;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.exception.ErrorCodeEnum;
import net.dndats.hnscript.exception.HnsParseException;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.ast.ScriptExpression;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.loaders.AnnotatedScriptObjectLoader;
import net.dndats.hnscript.scripting.reflection.HnsPropertyBinder;
import net.dndats.hnscript.scripting.registry.HnsObjectRegistry;
import net.dndats.hnscript.scripting.registry.ScriptDomainRegistry;
import net.dndats.hnscript.utils.helper.CombatEventParser;
import net.dndats.hnscript.utils.helper.HnsParserHelper;
import net.dndats.hnscript.utils.helper.HnsStringHelper;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class HnsExtensionParser {

    private record ParsedKey(String name, boolean isQuoted) {}

    private record ExtractedBlock(String content, int startLine, int startCol) {}

    public static final String HNS_EVENT_SOURCE_KEY = "__hns_source";
    public static final String HNS_EVENT_LINE_KEY = "__hns_line";
    public static final String HNS_EVENT_COL_KEY = "__hns_col";
    public static final String HNS_EVENT_SYMBOLS_KEY = "__hns_symbols";

    private final String input;
    private final String sourceName;
    private final int length;
    private int pos = 0;
    private int line = 1;
    private int col = 1;

    private final Map<String, Object> staticVariables = new HashMap<>();
    private final Map<String, Object> initialLocalVariables = new HashMap<>();
    private final Map<String, Object> persistentVariables = new HashMap<>();
    private final Map<String, ScriptEventBlock> eventBlocks = new HashMap<>();
    private final Map<String, Object> abilityParameters = new LinkedHashMap<>();
    private final Set<String> publicVariables = new LinkedHashSet<>();
    private String currentRootType = null;
    private boolean insideAbilitySetup = false;
    private int objectDepth = 0;

    private HnsExtensionParser(String input, @Nullable String sourceName) {
        this.input = input != null ? input : "";
        this.sourceName = (sourceName != null && !sourceName.isBlank()) ? sourceName : "anonymous";
        this.length = this.input.length();
    }

    /**
     * Resolves a raw root type name into its standardized canonical type string.
     *
     * @param rawType The string identifier from script declaration.
     * @return Canonical type name, or null if unrecognized.
     */
    public static String canonicalizeRootType(String rawType) {
        return ScriptDomainRegistry.canonicalizeRootType(rawType);
    }

    /**
     * Parses raw .hns content into a structured ParsedHnsScript object.
     * Enforces exactly one declared root object block and registers file-level static variables.
     *
     * @param rawContent The script string to parse.
     * @param sourceName Descriptive file or resource identifier for diagnostics.
     * @return The parsed script result.
     * @throws HnsParseException If a syntax or structural violation occurs.
     */
    public static ParsedHnsScript parseScript(String rawContent, String sourceName) throws HnsParseException {
        HnsBootstrapManager.ensureBootstrapped();
        if (rawContent == null || rawContent.isBlank()) {
            throw new HnsParseException("Script file is empty", ErrorCodeEnum.EMPTY_SCRIPT, sourceName, 1, 1);
        }
        HnsExtensionParser parser = new HnsExtensionParser(rawContent, sourceName);
        try {
            return parser.parseScriptRoot(sourceName);
        } catch (HnsParseException e) {
            if (e.getSourceName() != null) {
                throw e;
            }
            throw new HnsParseException(e.getRawMessage(), e.getCause(), e.getErrorCode(), parser.sourceName, e.getLine(), e.getColumn());
        }
    }

    /**
     * Backwards-compatible parser method converting directly into a JsonObject.
     *
     * @param rawContent The script string to parse.
     * @return Parsed JsonObject.
     * @throws HnsParseException If a syntax error is encountered.
     */
    public static JsonObject parse(String rawContent) throws HnsParseException {
        if (rawContent == null || rawContent.isBlank()) {
            return new JsonObject();
        }
        HnsExtensionParser parser = new HnsExtensionParser(rawContent, "anonymous");
        return parser.parseScriptRoot("anonymous").rootObject();
    }

    private ParsedHnsScript parseScriptRoot(String sourceName) throws HnsParseException {
        skipWhitespaceAndComments(true);
        if (pos >= length) {
            throw error(ErrorCodeEnum.EMPTY_SCRIPT, "Script file is empty", 1, 1);
        }

        // Skip UTF-8 BOM if present
        if (peek() == '\uFEFF') {
            advance();
            skipWhitespaceAndComments(true);
        }

        String declaredRootType = null;
        JsonObject declaredRootObject = null;

        while (pos < length) {
            skipWhitespaceAndComments(true);
            if (pos >= length) {
                break;
            }

            // Check for file-scope static variable declaration: [public|private] static var <name> = <val> or [public|private] var <name> = <val>
            Boolean rootPublic = tryConsumeVisibilityModifier();
            if (isKeyword("static") && isFollowedByKeyword(6, "var")) {
                advance(6);
                skipWhitespaceAndComments(false);
                advance(3);
                parseVariableInto(this.staticVariables, true, Boolean.TRUE.equals(rootPublic));
                continue;
            } else if (isKeyword("var")) {
                advance(3);
                parseVariableInto(this.staticVariables, true, Boolean.TRUE.equals(rootPublic));
                continue;
            } else if (isKeyword("local") || isKeyword("persistent") || isKeyword("param")) {
                throw error(ErrorCodeEnum.INVALID_VARIABLE_SCOPE, "Cannot declare 'local var', 'persistent var', or 'param var' in file root scope. Only 'static var' or 'var' are allowed outside root objects.");
            }

            // If not a var statement and we already have a root object, disallow multiple declarations
            if (declaredRootObject != null) {
                throw error(ErrorCodeEnum.MULTIPLE_ROOT_OBJECTS, "Script contains multiple root object blocks. Only exactly one root object block is allowed per file.");
            }

            int declLine = line;
            int declCol = col;
            ParsedKey typeKey = readKey();
            String rawType = typeKey.name();
            String canonicalType = canonicalizeRootType(rawType);

            if (canonicalType == null) {
                throw error(ErrorCodeEnum.UNKNOWN_ROOT_TYPE, "Unknown root object type '" + rawType + "'. Supported types: " + ScriptDomainRegistry.formatSupportedRootTypes() + ".", declLine, declCol);
            }

            skipWhitespaceAndComments(false);
            if (pos < length && (peek() == '=' || peek() == ':')) {
                advance(); // consume optional '=' or ':'
                skipWhitespaceAndComments(false);
            }

            if (pos >= length || peek() != '{') {
                throw error(ErrorCodeEnum.EXPECTED_OPENING_BRACE, "Expected '{' block following root object declaration '" + rawType + "', but found '" + (pos < length ? peek() : "EOF") + "'");
            }

            this.currentRootType = canonicalType;
            declaredRootObject = readObjectBlock();
            declaredRootType = canonicalType;

            skipWhitespaceAndComments(true);
            if (pos < length) {
                // Peek if another block or token exists
                throw error(ErrorCodeEnum.MULTIPLE_ROOT_OBJECTS, "Script contains multiple root object blocks or unexpected content after closing brace of '" + rawType + "'");
            }
        }

        if (declaredRootObject == null) {
            throw error(ErrorCodeEnum.MISSING_OBJECT, "No scriptable root object block declared in script (expected one of: " + ScriptDomainRegistry.formatSupportedRootTypes() + ")", 1, 1);
        }

        return new ParsedHnsScript(
                declaredRootType,
                declaredRootObject,
                sourceName,
                this.staticVariables,
                this.initialLocalVariables,
                this.persistentVariables,
                this.eventBlocks,
                this.abilityParameters,
                this.publicVariables
        );
    }

    private static boolean isParameterizedSetupRootType(@Nullable String canonicalType) {
        return "ability".equals(canonicalType)
                || ScriptEventCapability.forRootType(canonicalType) == ScriptEventCapability.CLIENT_SIDE;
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
        this.objectDepth++;
        try {
            while (pos < length) {
                skipWhitespaceAndComments(true);
                if (pos >= length) {
                    if (expectClosingBrace) {
                        throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' object block; expected '}'", openLine, openCol);
                    }
                    break;
                }

                char c = peek();
                if (c == '}') {
                    if (!expectClosingBrace) {
                        throw error(ErrorCodeEnum.UNEXPECTED_CLOSING_BRACE, "Unexpected '}' without matching '{'");
                    }
                    advance(); // consume '}'
                    return obj;
                }

                // Check for variable declarations inside object ([public|private] static|local|persistent|param|var)
                Boolean memberPublic = tryConsumeVisibilityModifier();
                boolean isPublic = Boolean.TRUE.equals(memberPublic);
                if (isKeyword("static") && isFollowedByKeyword(6, "var")) {
                    if (this.objectDepth > 1) {
                        throw error(ErrorCodeEnum.INVALID_VARIABLE_SCOPE, "'static var' must be declared at the top level of the file or root object, not inside nested blocks");
                    }
                    advance(6);
                    skipWhitespaceAndComments(false);
                    advance(3);
                    parseVariableInto(this.staticVariables, true, isPublic);
                    continue;
                }
                if (isKeyword("local") && isFollowedByKeyword(5, "var")) {
                    if (isPublic && this.objectDepth > 1 && !this.insideAbilitySetup) {
                        throw error(ErrorCodeEnum.INVALID_VISIBILITY_SCOPE, "'public' variables can only be declared at file root or top-level object scope");
                    }
                    advance(5);
                    skipWhitespaceAndComments(false);
                    advance(3);
                    parseVariableInto(this.initialLocalVariables, false, isPublic);
                    continue;
                }
                if (isKeyword("persistent") && isFollowedByKeyword(10, "var")) {
                    if (isPublic && this.objectDepth > 1 && !this.insideAbilitySetup) {
                        throw error(ErrorCodeEnum.INVALID_VISIBILITY_SCOPE, "'public' variables can only be declared at file root or top-level object scope");
                    }
                    advance(10);
                    skipWhitespaceAndComments(false);
                    advance(3);
                    parseVariableInto(this.persistentVariables, false, isPublic);
                    continue;
                }
                if (isKeyword("var")) {
                    if (isPublic && this.objectDepth > 1 && !this.insideAbilitySetup) {
                        throw error(ErrorCodeEnum.INVALID_VISIBILITY_SCOPE, "'public' variables can only be declared at file root or top-level object scope");
                    }
                    advance(3);
                    // Inside object scope, 'var' is inferred as local var
                    parseVariableInto(this.initialLocalVariables, false, isPublic);
                    continue;
                }
                if (isKeyword("param")) {
                    if (!this.insideAbilitySetup) {
                        throw error(ErrorCodeEnum.INVALID_VARIABLE_SCOPE, "'param var' is only allowed inside an ability 'setup' block");
                    }
                    advance(5);
                    skipWhitespaceAndComments(false);
                    if (!isKeyword("var")) {
                        throw error(ErrorCodeEnum.EXPECTED_VAR_KEYWORD, "Expected 'var' after 'param'");
                    }
                    advance(3);
                    parseAbilityParamInto(isPublic);
                    continue;
                }

                ParsedKey key = readKey();
                skipWhitespaceAndComments(false);

                if (key.name().equalsIgnoreCase("events")) {
                    ScriptEventCapability rootCapability = ScriptEventCapability.forRootType(this.currentRootType);
                    if (this.objectDepth == 1 && !rootCapability.supportsEvents()) {
                        throw error(ErrorCodeEnum.EVENTS_NOT_ALLOWED, "'events' blocks are not allowed inside '" + this.currentRootType + "' definitions");
                    }
                    skipWhitespaceAndComments(false);
                    if (pos < length && (peek() == '=' || peek() == ':')) {
                        advance();
                        skipWhitespaceAndComments(false);
                    }
                    if (pos >= length || peek() != '{') {
                        throw error(ErrorCodeEnum.EXPECTED_OPENING_BRACE, "Expected '{' block following 'events'");
                    }
                    // Only register top-level script events onto the root ScriptableObject;
                    // nested combo step / power-attack events remain scoped to their step JSON.
                    boolean registerRootBlocks = (this.objectDepth == 1);
                    ScriptEventCapability blockCapability = this.objectDepth == 1 ? rootCapability : ScriptEventCapability.BIDIRECTIONAL;
                    JsonObject eventsObj = parseEventsBlock(registerRootBlocks, blockCapability);
                    obj.add("events", eventsObj);
                    continue;
                }

                if (pos >= length) {
                    throw error(ErrorCodeEnum.UNEXPECTED_EOF, "Unexpected end of file after key '" + key.name() + "'");
                }

                char next = peek();
                JsonElement value;
                if (next == '=' || next == ':') {
                    advance(); // consume '=' or ':'
                    skipWhitespaceAndComments(false);
                    value = readValue();
                } else if (next == '{') {
                    boolean enteringAbilitySetup = this.objectDepth == 1
                            && isParameterizedSetupRootType(this.currentRootType)
                            && "setup".equalsIgnoreCase(key.name());
                    boolean previousAbilitySetup = this.insideAbilitySetup;
                    if (enteringAbilitySetup) {
                        this.insideAbilitySetup = true;
                    }
                    try {
                        value = readObjectBlock();
                    } finally {
                        this.insideAbilitySetup = previousAbilitySetup;
                    }
                } else if (next == '[') {
                    value = readArrayBlock();
                } else {
                    throw error(ErrorCodeEnum.EXPECTED_ASSIGNMENT_OR_BLOCK, "Expected '=', ':', or '{' after key '" + key.name() + "', but found '" + next + "'");
                }

                // Consume optional trailing semicolon or comma
                skipWhitespaceAndComments(false);
                if (pos < length && (peek() == ';' || peek() == ',')) {
                    advance();
                }

                HnsParserHelper.putValueWithDotPath(obj, key.name(), key.isQuoted(), value);
            }

            if (expectClosingBrace) {
                throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' object block; expected '}'", openLine, openCol);
            }

            return obj;
        } finally {
            this.objectDepth--;
        }
    }

    private void parseVariableInto(Map<String, Object> targetMap, boolean staticOnly, boolean isPublic) throws HnsParseException {
        skipWhitespaceAndComments(false);
        ParsedKey varKey = readKey();
        String varName = varKey.name();
        if ("event".equals(varName) || varName.startsWith("event.")) {
            throw error(ErrorCodeEnum.RESERVED_IDENTIFIER, "Reserved identifier '" + varName + "' cannot be declared as a variable");
        }
        skipWhitespaceAndComments(false);
        if (pos >= length || (peek() != '=' && peek() != ':')) {
            throw error(ErrorCodeEnum.EXPECTED_ASSIGNMENT_OR_BLOCK, "Expected '=' after variable name '" + varName + "'");
        }
        advance(); // consume '=' or ':'
        skipWhitespaceAndComments(false);

        int exprLine = this.line;
        int exprCol = this.col;
        String exprSource = readExpressionSource();
        if (exprSource.isEmpty()) {
            throw error(ErrorCodeEnum.EXPECTED_INITIALIZER, "Expected initializer expression for variable '" + varName + "'");
        }

        ScriptSymbolTable symTable = staticOnly
                ? ScriptSymbolTable.fromObjectVariables(this.staticVariables, Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap())
                : buildCurrentSymbolTable();
        ScriptExpression expr = ScriptStatementParser.parseExpression(exprSource, exprLine, exprCol, null, symTable);
        Object evaluated = HnsStringHelper.normalizeConstantValue(expr.evaluate(createCompileTimeContext(!staticOnly)), exprSource);
        targetMap.put(varName, evaluated);
        if (isPublic) {
            this.publicVariables.add(varName);
        }

        skipWhitespaceAndComments(false);
        if (pos < length && (peek() == ';' || peek() == ',')) {
            advance();
        }
    }

    private void parseAbilityParamInto(boolean isPublic) throws HnsParseException {
        skipWhitespaceAndComments(false);
        ParsedKey paramKey = readKey();
        String paramName = paramKey.name();
        if ("id".equals(paramName) || "event".equals(paramName) || paramName.startsWith("event.")) {
            throw error(ErrorCodeEnum.RESERVED_IDENTIFIER, "Reserved identifier '" + paramName + "' cannot be declared as 'param var'");
        }
        if (paramName.contains(".") || paramName.contains(":")) {
            throw error(ErrorCodeEnum.INVALID_VARIABLE_NAME, "Ability parameter name '" + paramName + "' cannot contain '.' or ':'");
        }
        if (this.abilityParameters.containsKey(paramName)) {
            throw error(ErrorCodeEnum.DUPLICATE_VARIABLE, "Duplicate ability parameter '" + paramName + "'");
        }

        skipWhitespaceAndComments(false);
        Object defaultValue = null;
        if (pos < length && peek() == '{') {
            JsonObject blockVal = readObjectBlock();
            defaultValue = HnsParserHelper.jsonElementToJavaObject(blockVal);
            skipWhitespaceAndComments(false);
        } else if (pos < length && (peek() == '=' || peek() == ':')) {
            advance(); // consume '=' or ':'
            skipWhitespaceAndComments(false);
            int exprLine = this.line;
            int exprCol = this.col;
            String exprSource = readExpressionSource();
            if (exprSource.isEmpty()) {
                throw error(ErrorCodeEnum.EXPECTED_INITIALIZER, "Expected default expression after '=' for parameter '" + paramName + "'");
            }
            ScriptExpression expr = ScriptStatementParser.parseExpression(
                    exprSource, exprLine, exprCol, null, buildCurrentSymbolTable(), paramName
            );
            defaultValue = HnsStringHelper.normalizeConstantValue(expr.evaluate(createCompileTimeContext(true)), exprSource);
            skipWhitespaceAndComments(false);
        }
        if (pos < length && (peek() == ';' || peek() == ',')) {
            advance();
        }
        this.abilityParameters.put(paramName, defaultValue);
        if (isPublic) {
            this.publicVariables.add(paramName);
        }
    }

    private JsonObject parseEventsBlock(boolean registerRootBlocks, ScriptEventCapability capability) throws HnsParseException {
        int openLine = line;
        int openCol = col;
        advance(); // consume '{'
        JsonObject eventsObj = new JsonObject();

        while (pos < length) {
            skipWhitespaceAndComments(true);
            if (pos >= length) {
                break;
            }
            if (peek() == '}') {
                advance(); // consume '}'
                return eventsObj;
            }

            ParsedKey eventKey = readKey();
            skipWhitespaceAndComments(false);
            if (pos < length && (peek() == '=' || peek() == ':')) {
                advance();
                skipWhitespaceAndComments(false);
            }

            if (pos >= length || peek() != '{') {
                throw error(ErrorCodeEnum.EXPECTED_OPENING_BRACE, "Expected '{' block after event name '" + eventKey.name() + "'");
            }

            ExtractedBlock eventBlock = extractBalancedBracesContent();
            CombatEventTrigger eventTrigger = CombatEventParser.parse(eventKey.name());
            if (capability == ScriptEventCapability.CLIENT_SIDE
                    && (eventTrigger == null || !capability.allowsDomain(eventTrigger.domain()))) {
                throw error(ErrorCodeEnum.EVENT_NOT_ALLOWED_IN_VISUAL, "Event '" + eventKey.name() + "' is not allowed inside visual-only '" + this.currentRootType + "' definitions");
            }

            ScriptSymbolTable symbolTable = buildCurrentSymbolTable();
            Set<String> ownerEventParams = resolveOwnerPropertyNames(this.currentRootType);
            ScriptEventBlock scriptBlock = ScriptStatementParser.parseEventBlock(
                    eventBlock.content(),
                    eventBlock.startLine(),
                    eventBlock.startCol(),
                    eventTrigger,
                    capability,
                    symbolTable,
                    ownerEventParams
            );
            if (registerRootBlocks) {
                this.eventBlocks.put(eventKey.name(), scriptBlock);
            }

            // Populate legacy actions JsonObject for backwards compatibility and nested combo step recompilation
            JsonObject legacyActions = new JsonObject();
            if (!registerRootBlocks) {
                legacyActions.addProperty(HNS_EVENT_SOURCE_KEY, eventBlock.content());
                legacyActions.addProperty(HNS_EVENT_LINE_KEY, eventBlock.startLine());
                legacyActions.addProperty(HNS_EVENT_COL_KEY, eventBlock.startCol());
                JsonObject symbolsObj = new JsonObject();
                for (Map.Entry<String, String> symEntry : symbolTable.serializeVisibleKinds().entrySet()) {
                    symbolsObj.addProperty(symEntry.getKey(), symEntry.getValue());
                }
                legacyActions.add(HNS_EVENT_SYMBOLS_KEY, symbolsObj);
            }
            for (ScriptStatement statement : scriptBlock.getStatements()) {
                if (statement instanceof ScriptStatement.ActionStatement action) {
                    JsonObject actionParams = new JsonObject();
                    for (Map.Entry<String, ScriptExpression> entry : action.parameters().entrySet()) {
                        JsonElement evaluated = evaluateStaticExpression(entry.getValue());
                        if (evaluated != null && !evaluated.isJsonNull()) {
                            actionParams.add(entry.getKey(), evaluated);
                        }
                    }
                    legacyActions.add(action.actionName(), actionParams);
                } else if (statement instanceof ScriptStatement.AssignmentStatement assign) {
                    if (assign.expression() instanceof ScriptExpression.LiteralExpression lit) {
                        Object litVal = lit.value();
                        if (litVal instanceof Number n) legacyActions.addProperty(assign.variableName(), n);
                        else if (litVal instanceof Boolean b) legacyActions.addProperty(assign.variableName(), b);
                        else if (litVal != null) legacyActions.addProperty(assign.variableName(), String.valueOf(litVal));
                    }
                }
            }
            eventsObj.add(eventKey.name(), legacyActions);

            skipWhitespaceAndComments(false);
            if (pos < length && (peek() == ';' || peek() == ',')) {
                advance();
            }
        }

        throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in 'events' block; expected '}'", openLine, openCol);
    }

    private JsonElement evaluateStaticExpression(ScriptExpression expression) {
        if (expression instanceof ScriptExpression.LiteralExpression lit) {
            return ScriptStatement.ActionStatement.toJsonElement(lit.value());
        }
        if (expression instanceof ScriptExpression.VariableExpression varExpr) {
            return ScriptStatement.ActionStatement.toJsonElement(this.staticVariables.get(varExpr.variableName()));
        }
        if (expression instanceof ScriptExpression.ArrayExpression arrExpr) {
            JsonArray arr = new JsonArray();
            for (ScriptExpression elem : arrExpr.elements()) {
                JsonElement child = evaluateStaticExpression(elem);
                if (!child.isJsonNull()) {
                    arr.add(child);
                }
            }
            return arr;
        }
        if (expression instanceof ScriptExpression.ObjectExpression objExpr) {
            JsonObject obj = new JsonObject();
            for (Map.Entry<String, ScriptExpression> entry : objExpr.entries().entrySet()) {
                JsonElement child = evaluateStaticExpression(entry.getValue());
                if (!child.isJsonNull()) {
                    obj.add(entry.getKey(), child);
                }
            }
            return obj;
        }
        if (expression instanceof ScriptExpression.InterpolatedStringExpression
                || expression instanceof ScriptExpression.BinaryExpression
                || expression instanceof ScriptExpression.UnaryExpression) {
            try {
                Object val = expression.evaluate(createCompileTimeContext(false));
                return ScriptStatement.ActionStatement.toJsonElement(val);
            } catch (Exception ignored) {
                return JsonNull.INSTANCE;
            }
        }
        return JsonNull.INSTANCE;
    }

    private ExtractedBlock extractBalancedBracesContent() throws HnsParseException {
        skipWhitespaceAndComments(true);
        if (pos >= length || peek() != '{') {
            throw error(ErrorCodeEnum.EXPECTED_OPENING_BRACE, "Expected '{' to start block, found '" + (pos < length ? peek() : "EOF") + "'");
        }
        advance(); // consume opening '{'
        int startPos = pos;
        int openLine = line;
        int openCol = col;
        int depth = 1;

        while (pos < length && depth > 0) {
            char c = peek();
            if (c == '"' || c == '\'') {
                HnsStringHelper.QuotedStringResult strResult = HnsStringHelper.readQuotedString(this.input, this.pos, this.line, this.col);
                this.pos = strResult.nextPos();
                this.line = strResult.nextLine();
                this.col = strResult.nextCol();
            } else if (c == '/' && peek(1) == '/') {
                skipSingleLineComment();
            } else if (c == '#' && peek(1) != '#') {
                skipSingleLineComment();
            } else if (c == '/' && peek(1) == '*') {
                skipMultiLineComment();
            } else if (c == '{') {
                depth++;
                advance();
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    String content = input.substring(startPos, pos);
                    advance(); // consume closing '}'
                    return new ExtractedBlock(content, openLine, openCol);
                }
                advance();
            } else {
                advance();
            }
        }

        throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' block; expected '}'", openLine, openCol);
    }

    private JsonArray readArrayBlock() throws HnsParseException {
        int openLine = line;
        int openCol = col;
        advance(); // consume '['
        JsonArray array = new JsonArray();

        while (pos < length) {
            skipWhitespaceAndComments(true);
            if (pos >= length) {
                throw error(ErrorCodeEnum.UNCLOSED_ARRAY, "Unclosed '[' array block; expected ']'", openLine, openCol);
            }

            if (peek() == ']') {
                advance(); // consume ']'
                return array;
            }

            JsonElement element = readValue();
            array.add(element);

            skipWhitespaceAndComments(false);
            if (pos < length && (peek() == ',' || peek() == ';')) {
                advance();
            }
        }

        throw error(ErrorCodeEnum.UNCLOSED_ARRAY, "Unclosed '[' array block; expected ']'", openLine, openCol);
    }

    private JsonElement readValue() throws HnsParseException {
        skipWhitespaceAndComments(false);
        if (pos >= length) {
            throw error(ErrorCodeEnum.UNEXPECTED_EOF, "Unexpected end of file while expecting a value");
        }

        char c = peek();
        if (c == '{') {
            return readObjectBlock();
        }
        if (c == '[') {
            return readArrayBlock();
        }
        if (c == '"' || c == '\'') {
            int strLine = this.line;
            int strCol = this.col;
            String strVal = interpolateString(readQuotedString(), strLine, strCol);
            skipWhitespaceAndComments(false);
            if (pos < length && peek() == '|' && peek(1) != '|') {
                strVal = readFallbackChain(strVal);
                skipWhitespaceAndComments(false);
            }
            if (pos < length && peek() == '{') {
                JsonObject prefixedObj = readObjectBlock();
                if (prefixedObj.has("id")) {
                    throw error(ErrorCodeEnum.REDECLARED_ID_IN_BLOCK, "Cannot redeclare 'id' inside parameterized block for '" + strVal + "'");
                }
                prefixedObj.addProperty("id", strVal);
                return prefixedObj;
            }
            return new JsonPrimitive(strVal);
        }

        String raw = readUnquotedValue();
        if (raw.isEmpty()) {
            throw error(ErrorCodeEnum.EXPECTED_VALUE, "Expected value but found '" + c + "'");
        }

        skipWhitespaceAndComments(false);
        if (pos < length && peek() == '|' && peek(1) != '|') {
            raw = readFallbackChain(raw);
            skipWhitespaceAndComments(false);
        }
        if (pos < length && peek() == '{') {
            JsonObject prefixedObj = readObjectBlock();
            if (prefixedObj.has("id")) {
                throw error(ErrorCodeEnum.REDECLARED_ID_IN_BLOCK, "Cannot redeclare 'id' inside parameterized block for '" + raw + "'");
            }
            prefixedObj.addProperty("id", raw);
            return prefixedObj;
        }

        // Static variable substitution
        if (staticVariables.containsKey(raw)) {
            return HnsParserHelper.javaObjectToJsonElement(staticVariables.get(raw));
        }

        return HnsParserHelper.parsePrimitiveValue(raw);
    }

    private String readFallbackChain(String firstSegment) throws HnsParseException {
        StringBuilder chain = new StringBuilder(firstSegment.trim());
        while (pos < length && peek() == '|' && peek(1) != '|') {
            advance(); // consume '|'
            skipWhitespaceAndComments(false);
            if (pos >= length) {
                throw error(ErrorCodeEnum.EXPECTED_FALLBACK_IDENTIFIER, "Expected fallback identifier after '|'");
            }
            String segment;
            if (peek() == '"' || peek() == '\'') {
                int sLine = this.line;
                int sCol = this.col;
                segment = interpolateString(readQuotedString(), sLine, sCol);
            } else {
                segment = readUnquotedValue();
            }
            if (segment.isBlank()) {
                throw error(ErrorCodeEnum.EXPECTED_FALLBACK_IDENTIFIER, "Expected fallback identifier after '|'");
            }
            chain.append(" | ").append(segment.trim());
            skipWhitespaceAndComments(false);
        }
        return chain.toString();
    }

    private ParsedKey readKey() throws HnsParseException {
        char c = peek();
        if (c == '"' || c == '\'') {
            String quoted = readQuotedString();
            if (quoted.isEmpty()) {
                throw error(ErrorCodeEnum.EMPTY_PROPERTY_KEY, "Object key cannot be empty");
            }
            skipWhitespaceAndComments(false);
            if (pos < length && peek() == '|' && peek(1) != '|') {
                quoted = readFallbackKeyChain(quoted);
            }
            return new ParsedKey(quoted, true);
        }

        int startLine = line;
        int startCol = col;
        StringBuilder sb = new StringBuilder();
        while (pos < length) {
            char ch = peek();
            if (ch == '=' || ch == ':' || ch == '{' || ch == '[' || ch == '}' || ch == ']'
                    || ch == ';' || ch == ',' || ch == '#' || ch == '\n' || ch == '\r'
                    || (ch == '/' && (peek(1) == '/' || peek(1) == '*'))) {
                break;
            }
            sb.append(advance());
        }

        String key = sb.toString().trim();
        if (key.isEmpty()) {
            throw error(ErrorCodeEnum.EXPECTED_PROPERTY_KEY, "Expected property key but found '" + peek() + "'", startLine, startCol);
        }
        return new ParsedKey(key, false);
    }

    private String readFallbackKeyChain(String firstSegment) throws HnsParseException {
        StringBuilder chain = new StringBuilder(firstSegment.trim());
        while (pos < length && peek() == '|' && peek(1) != '|') {
            advance(); // consume '|'
            skipWhitespaceAndComments(false);
            if (pos >= length) {
                throw error(ErrorCodeEnum.EXPECTED_FALLBACK_IDENTIFIER, "Expected fallback key identifier after '|'");
            }
            String segment;
            if (peek() == '"' || peek() == '\'') {
                segment = readQuotedString();
            } else {
                StringBuilder segBuf = new StringBuilder();
                while (pos < length) {
                    char ch = peek();
                    if (ch == '=' || ch == ':' || ch == '{' || ch == '[' || ch == '}' || ch == ']'
                            || ch == ';' || ch == ',' || ch == '#' || ch == '\n' || ch == '\r'
                            || (ch == '|' && peek(1) != '|')
                            || (ch == '/' && (peek(1) == '/' || peek(1) == '*'))) {
                        break;
                    }
                    segBuf.append(advance());
                }
                segment = segBuf.toString().trim();
            }
            if (segment.isBlank()) {
                throw error(ErrorCodeEnum.EXPECTED_FALLBACK_IDENTIFIER, "Expected fallback key identifier after '|'");
            }
            chain.append(" | ").append(segment.trim());
            skipWhitespaceAndComments(false);
        }
        return chain.toString();
    }

    private String readUnquotedValue() {
        StringBuilder sb = new StringBuilder();
        while (pos < length) {
            char ch = peek();
            if (ch == '\n' || ch == '\r' || ch == ';' || ch == ',' || ch == '{' || ch == '}' || ch == ']' || ch == '#'
                    || (ch == '|' && peek(1) != '|')
                    || (ch == '/' && (peek(1) == '/' || peek(1) == '*'))) {
                break;
            }
            sb.append(advance());
        }
        return sb.toString().trim();
    }

    private String readExpressionSource() throws HnsParseException {
        int startPos = this.pos;
        int parenDepth = 0;
        int bracketDepth = 0;
        int braceDepth = 0;

        while (pos < length) {
            char c = peek();
            if (c == '"' || c == '\'') {
                HnsStringHelper.QuotedStringResult strResult = HnsStringHelper.readQuotedString(this.input, this.pos, this.line, this.col);
                this.pos = strResult.nextPos();
                this.line = strResult.nextLine();
                this.col = strResult.nextCol();
                continue;
            }
            if (c == '/' && peek(1) == '*') {
                skipMultiLineComment();
                continue;
            }
            if (parenDepth == 0 && bracketDepth == 0 && braceDepth == 0) {
                if (c == '\n' || c == '\r' || c == ';' || c == ',' || c == '}' || c == ']' || c == '#'
                        || (c == '/' && peek(1) == '/')) {
                    break;
                }
            }
            if (c == '(') {
                parenDepth++;
            } else if (c == ')' && parenDepth > 0) {
                parenDepth--;
            } else if (c == '[') {
                bracketDepth++;
            } else if (c == ']' && bracketDepth > 0) {
                bracketDepth--;
            } else if (c == '{') {
                braceDepth++;
            } else if (c == '}' && braceDepth > 0) {
                braceDepth--;
            }
            advance();
        }
        return input.substring(startPos, pos).trim();
    }

    private ScriptSymbolTable buildCurrentSymbolTable() {
        return ScriptSymbolTable.fromObjectVariables(
                this.staticVariables,
                this.initialLocalVariables,
                this.persistentVariables,
                this.abilityParameters
        );
    }

    private ScriptExecutionContext createCompileTimeContext(boolean includeObjectVars) {
        Map<String, Object> env = new HashMap<>(this.staticVariables);
        if (includeObjectVars) {
            env.putAll(this.abilityParameters);
            env.putAll(this.persistentVariables);
            env.putAll(this.initialLocalVariables);
        }
        return new ScriptExecutionContext(
                null, null, null, null, null, env, Collections.emptySet()
        );
    }

    private String readQuotedString() throws HnsParseException {
        HnsStringHelper.QuotedStringResult result = HnsStringHelper.readQuotedString(this.input, this.pos, this.line, this.col);
        this.pos = result.nextPos();
        this.line = result.nextLine();
        this.col = result.nextCol();
        return result.value();
    }

    /**
     * Interpolates {@code ${expression}} blocks inside a declarative string literal using declared
     * compile-time variables and validating expressions against the current symbol table.
     *
     * @param text      The raw string literal text.
     * @param startLine 1-based line where the string literal started.
     * @param startCol  1-based column where the string literal started.
     * @return Interpolated string with evaluated expression results substituted.
     * @throws HnsParseException If an embedded interpolation expression fails syntax or symbol checks.
     */
    private String interpolateString(String text, int startLine, int startCol) throws HnsParseException {
        if (!HnsStringHelper.containsInterpolation(text)) {
            return text;
        }

        List<HnsStringHelper.InterpolationSegment> segments = HnsStringHelper.splitInterpolation(text);
        ScriptSymbolTable symTable = buildCurrentSymbolTable();
        ScriptExecutionContext context = createCompileTimeContext(true);

        StringBuilder sb = new StringBuilder();
        for (HnsStringHelper.InterpolationSegment segment : segments) {
            if (!segment.isExpression()) {
                sb.append(segment.content());
                continue;
            }
            int segLine = startLine + segment.lineOffset();
            int segCol = segment.lineOffset() == 0
                    ? (startCol + 1 + segment.colOffset())
                    : (segment.colOffset() + 1);
            ScriptExpression expr = ScriptStatementParser.parseExpression(
                    segment.content(), segLine, segCol, null, symTable
            );
            sb.append(HnsStringHelper.formatInterpolatedValue(expr.evaluate(context)));
        }
        return sb.toString();
    }

    private void skipWhitespaceAndComments(boolean allowNewlines) throws HnsParseException {
        while (pos < length) {
            char c = peek();
            if (c == ' ' || c == '\t') {
                advance();
            } else if (c == '\r' || c == '\n') {
                if (allowNewlines) {
                    advance();
                } else {
                    break;
                }
            } else if (c == '#') {
                skipSingleLineComment();
            } else if (c == '/' && peek(1) == '/') {
                skipSingleLineComment();
            } else if (c == '/' && peek(1) == '*') {
                skipMultiLineComment();
            } else if (c == ',') {
                advance(); // Commas are treated as whitespace separators
            } else {
                break;
            }
        }
    }

    private void skipSingleLineComment() {
        while (pos < length) {
            char c = advance();
            if (c == '\n') {
                break;
            }
        }
    }

    private void skipMultiLineComment() throws HnsParseException {
        int startLine = line;
        int startCol = col;
        advance(); // consume '/'
        advance(); // consume '*'

        while (pos < length) {
            if (peek() == '*' && peek(1) == '/') {
                advance();
                advance();
                return;
            }
            advance();
        }

        throw error(ErrorCodeEnum.UNCLOSED_COMMENT, "Unclosed multi-line comment '/*'", startLine, startCol);
    }

    private boolean isKeyword(String kw) {
        int kwLen = kw.length();
        if (pos + kwLen > length) return false;
        for (int i = 0; i < kwLen; i++) {
            if (input.charAt(pos + i) != kw.charAt(i)) return false;
        }
        if (pos + kwLen < length) {
            char next = input.charAt(pos + kwLen);
            return Character.isWhitespace(next) || next == '/' || next == '#';
        }
        return true;
    }

    @Nullable
    private Boolean tryConsumeVisibilityModifier() throws HnsParseException {
        if (isKeyword("public") && isFollowedByAnyDeclarationKeyword(6)) {
            advance(6);
            skipWhitespaceAndComments(false);
            return Boolean.TRUE;
        }
        if (isKeyword("private") && isFollowedByAnyDeclarationKeyword(7)) {
            advance(7);
            skipWhitespaceAndComments(false);
            return Boolean.FALSE;
        }
        return null;
    }

    private boolean isFollowedByAnyDeclarationKeyword(int offset) {
        return isFollowedByKeyword(offset, "var")
                || isFollowedByKeyword(offset, "local")
                || isFollowedByKeyword(offset, "persistent")
                || isFollowedByKeyword(offset, "static")
                || isFollowedByKeyword(offset, "param");
    }

    private boolean isFollowedByKeyword(int offset, String kw) {
        int tempPos = pos + offset;
        while (tempPos < length && Character.isWhitespace(input.charAt(tempPos))) {
            tempPos++;
        }
        int kwLen = kw.length();
        if (tempPos + kwLen > length) return false;
        for (int i = 0; i < kwLen; i++) {
            if (input.charAt(tempPos + i) != kw.charAt(i)) return false;
        }
        if (tempPos + kwLen < length) {
            char next = input.charAt(tempPos + kwLen);
            return Character.isWhitespace(next) || next == '/' || next == '#' || next == '=';
        }
        return true;
    }

    private char peek() {
        return pos < length ? input.charAt(pos) : '\0';
    }

    private char peek(int offset) {
        return (pos + offset) < length ? input.charAt(pos + offset) : '\0';
    }

    private char advance() {
        char c = input.charAt(pos++);
        if (c == '\n') {
            line++;
            col = 1;
        } else {
            col++;
        }
        return c;
    }

    private void advance(int count) {
        for (int i = 0; i < count; i++) {
            advance();
        }
    }

    private HnsParseException error(ErrorCodeEnum errorCode, String message) {
        return error(errorCode, message, this.line, this.col);
    }

    private HnsParseException error(ErrorCodeEnum errorCode, String message, int errLine, int errCol) {
        return new HnsParseException(message, errorCode, this.sourceName, errLine, errCol);
    }

    private static Set<String> resolveOwnerPropertyNames(@Nullable String rootType) {
        AnnotatedScriptObjectLoader<?> loader = HnsObjectRegistry.getLoaderByRootType(rootType);
        if (loader == null || loader.getSchema() == null) {
            return Collections.emptySet();
        }
        Set<String> names = new LinkedHashSet<>();
        for (HnsPropertyBinder.PropertyBinding binding : loader.getSchema().getPropertyBindings()) {
            names.add(binding.primaryKey());
        }
        return names;
    }
}
