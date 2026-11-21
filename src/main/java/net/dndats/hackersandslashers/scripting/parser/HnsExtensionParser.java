package net.dndats.hackersandslashers.scripting.parser;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.ast.ScriptExpression;
import net.dndats.hackersandslashers.scripting.ast.ScriptLibraryFunction;
import net.dndats.hackersandslashers.scripting.ast.ScriptParameter;
import net.dndats.hackersandslashers.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.events.CombatEventTrigger;
import net.dndats.hackersandslashers.scripting.events.ScriptEventCapability;
import net.dndats.hackersandslashers.utils.helper.CombatEventParser;
import net.dndats.hackersandslashers.utils.helper.HnsParserHelper;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dedicated pure-Java recursive descent parser for the .hns and .json script formats.
 * Enforces mandatory single top-level root object declarations, variable scoping qualifiers
 * (static, local, persistent), and procedural event blocks.
 */
public final class HnsExtensionParser {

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

    private record ParsedKey(String name, boolean isQuoted) {}

    private static final Set<String> COMBAT_ITEM_TYPES = Set.of("combat_item", "combat_items", "combat_script", "weapon_stat", "preset", "combat_scripts");
    private static final Set<String> AUGMENT_TYPES = Set.of("augment", "rune", "fragment", "soul_gem", "augments");
    private static final Set<String> FIGHTSTYLE_TYPES = Set.of("fightstyle", "fight_style", "fightstyles");
    private static final Set<String> MOVE_TYPES = Set.of("move", "move_definition", "moves");
    private static final Set<String> MOB_MODIFIERS_TYPES = Set.of("mob_modifiers", "mob_modifier", "mob_behavior");
    private static final Set<String> ENVELOPMENT_TYPES = Set.of("envelopment", "envelopments");
    private static final Set<String> WEAPON_VFX_TYPES = Set.of("weapon_vfx");
    private static final Set<String> ULTIMATE_TYPES = Set.of("ultimate", "ultimate_ability", "ultimates");
    private static final Set<String> BASIC_ABILITY_TYPES = Set.of("basic_ability", "basic_abilities", "ability", "abilities");
    private static final Set<String> PASSIVE_ABILITY_TYPES = Set.of("passive_ability", "passive_abilities", "passive");
    private static final Set<String> ANIMATABLE_CHANNEL_TYPES = Set.of("animatablechannel", "animatable_channel", "vfx_channel", "vfx_channels", "channel_profile");
    private static final Set<String> LIBRARY_TYPES = Set.of("library", "libraries", "script_library", "script_libraries", "utils");
    private static final Pattern INTERPOLATION_PATTERN = Pattern.compile("\\$\\{([^}]+)\\}");

    private final String input;
    private final int length;
    private int pos = 0;
    private int line = 1;
    private int col = 1;

    private final Map<String, Object> staticVariables = new HashMap<>();
    private final Map<String, Object> initialLocalVariables = new HashMap<>();
    private final Map<String, Object> persistentVariables = new HashMap<>();
    private final Map<String, ScriptEventBlock> eventBlocks = new HashMap<>();
    private final Map<String, ScriptLibraryFunction> libraryFunctions = new LinkedHashMap<>();
    private final Map<String, Object> abilityParameters = new LinkedHashMap<>();
    private String currentRootType = null;
    private boolean insideAbilitySetup = false;
    private boolean inRawJson = false;
    private int objectDepth = 0;

    private HnsExtensionParser(String input) {
        this.input = input != null ? input : "";
        this.length = this.input.length();
    }

    /**
     * Resolves a raw root type name into its standardized canonical type string.
     *
     * @param rawType The string identifier from script declaration.
     * @return Canonical type name, or null if unrecognized.
     */
    public static String canonicalizeRootType(String rawType) {
        if (rawType == null) {
            return null;
        }
        String normalized = rawType.toLowerCase(Locale.ROOT);
        if (COMBAT_ITEM_TYPES.contains(normalized)) return "combat_item";
        if (AUGMENT_TYPES.contains(normalized)) return "augment";
        if (FIGHTSTYLE_TYPES.contains(normalized)) return "fightstyle";
        if (MOVE_TYPES.contains(normalized)) return "move";
        if (MOB_MODIFIERS_TYPES.contains(normalized)) return "mob_modifiers";
        if (ENVELOPMENT_TYPES.contains(normalized)) return "envelopment";
        if (WEAPON_VFX_TYPES.contains(normalized)) return "weapon_vfx";
        if (ULTIMATE_TYPES.contains(normalized)) return "ultimate";
        if (BASIC_ABILITY_TYPES.contains(normalized)) return "basic_ability";
        if (PASSIVE_ABILITY_TYPES.contains(normalized)) return "passive_ability";
        if (ANIMATABLE_CHANNEL_TYPES.contains(normalized)) return "animatable_channel";
        if (LIBRARY_TYPES.contains(normalized)) return "library";
        return null;
    }

    /**
     * Parses raw .hns or .json content into a structured ParsedHnsScript object.
     * Enforces exactly one declared root object block and registers file-level static variables.
     *
     * @param rawContent The script string to parse.
     * @param sourceName Descriptive file or resource identifier for diagnostics.
     * @return The parsed script result.
     * @throws HnsParseException If a syntax or structural violation occurs.
     */
    public static ParsedHnsScript parseScript(String rawContent, String sourceName) throws HnsParseException {
        if (rawContent == null || rawContent.isBlank()) {
            throw new HnsParseException("Script file is empty", 1, 1);
        }
        HnsExtensionParser parser = new HnsExtensionParser(rawContent);
        return parser.parseScriptRoot(sourceName);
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
        HnsExtensionParser parser = new HnsExtensionParser(rawContent);
        return parser.parseScriptRoot("anonymous").rootObject();
    }

    private ParsedHnsScript parseScriptRoot(String sourceName) throws HnsParseException {
        skipWhitespaceAndComments(true);
        if (pos >= length) {
            throw new HnsParseException("Script file is empty", 1, 1);
        }

        // Skip UTF-8 BOM if present
        if (peek() == '\uFEFF') {
            advance();
            skipWhitespaceAndComments(true);
        }

        // Backward compatibility: If the file begins directly with '{', it is raw standard JSON
        if (peek() == '{') {
            this.inRawJson = true;
            JsonObject root = readObjectBlock();
            skipWhitespaceAndComments(true);
            if (pos < length) {
                throw error("Unexpected character '" + peek() + "' after root '}'");
            }
            return new ParsedHnsScript("json", root, sourceName, Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap());
        }

        String declaredRootType = null;
        JsonObject declaredRootObject = null;

        while (pos < length) {
            skipWhitespaceAndComments(true);
            if (pos >= length) {
                break;
            }

            // Check for file-scope static variable declaration: static var <name> = <val> or var <name> = <val>
            if (isKeyword("static") && isFollowedByKeyword(6, "var")) {
                advance(6);
                skipWhitespaceAndComments(false);
                advance(3);
                parseVariableInto(this.staticVariables);
                continue;
            } else if (isKeyword("var")) {
                advance(3);
                parseVariableInto(this.staticVariables);
                continue;
            } else if (isKeyword("local") || isKeyword("persistent") || isKeyword("param")) {
                throw error("Cannot declare 'local var', 'persistent var', or 'param var' in file root scope. Only 'static var' or 'var' are allowed outside root objects.");
            }

            // If not a var statement and we already have a root object, disallow multiple declarations
            if (declaredRootObject != null) {
                throw error("Script contains multiple root object blocks. Only exactly one root object block is allowed per file.");
            }

            int declLine = line;
            int declCol = col;
            ParsedKey typeKey = readKey();
            String rawType = typeKey.name();
            String canonicalType = canonicalizeRootType(rawType);

            if (canonicalType == null) {
                throw new HnsParseException("Unknown root object type '" + rawType + "'. Supported types: combat_item, augment, fightstyle, move, mob_modifiers, envelopment, trail, ultimate, basic_ability, passive_ability, animatableChannel, library.", declLine, declCol);
            }

            skipWhitespaceAndComments(false);
            if (pos < length && (peek() == '=' || peek() == ':')) {
                advance(); // consume optional '=' or ':'
                skipWhitespaceAndComments(false);
            }

            if (pos >= length || peek() != '{') {
                throw error("Expected '{' block following root object declaration '" + rawType + "', but found '" + (pos < length ? peek() : "EOF") + "'");
            }

            this.currentRootType = canonicalType;
            declaredRootObject = readObjectBlock();
            declaredRootType = canonicalType;

            skipWhitespaceAndComments(true);
            if (pos < length) {
                // Peek if another block or token exists
                throw error("Script contains multiple root object blocks or unexpected content after closing brace of '" + rawType + "'");
            }
        }

        if (declaredRootObject == null) {
            throw new HnsParseException("No scriptable root object block declared in script (expected one of: combat_item, augment, fightstyle, move, mob_modifiers, envelopment, weapon_vfx, ultimate, basic_ability, passive_ability, animatableChannel, library)", 1, 1);
        }

        return new ParsedHnsScript(
                declaredRootType,
                declaredRootObject,
                sourceName,
                this.staticVariables,
                this.initialLocalVariables,
                this.persistentVariables,
                this.eventBlocks,
                this.libraryFunctions,
                this.abilityParameters
        );
    }

    private static boolean isAbilityRootType(@Nullable String canonicalType) {
        return "passive_ability".equals(canonicalType)
                || "basic_ability".equals(canonicalType)
                || "ultimate".equals(canonicalType);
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

                // Check for variable declarations inside object
                if (isKeyword("static") && isFollowedByKeyword(6, "var")) {
                    advance(6);
                    skipWhitespaceAndComments(false);
                    advance(3);
                    parseVariableInto(this.staticVariables);
                    continue;
                }
                if (isKeyword("local") && isFollowedByKeyword(5, "var")) {
                    advance(5);
                    skipWhitespaceAndComments(false);
                    advance(3);
                    parseVariableInto(this.initialLocalVariables);
                    continue;
                }
                if (isKeyword("persistent") && isFollowedByKeyword(10, "var")) {
                    advance(10);
                    skipWhitespaceAndComments(false);
                    advance(3);
                    parseVariableInto(this.persistentVariables);
                    continue;
                }
                if (isKeyword("var")) {
                    advance(3);
                    // Inside object scope, 'var' is inferred as local var
                    parseVariableInto(this.initialLocalVariables);
                    continue;
                }
                if (isKeyword("param")) {
                    if (!this.insideAbilitySetup) {
                        throw error("'param var' outside library actions is only allowed inside an ability 'setup' block");
                    }
                    advance(5);
                    skipWhitespaceAndComments(false);
                    if (!isKeyword("var")) {
                        throw error("Expected 'var' after 'param'");
                    }
                    advance(3);
                    parseAbilityParamInto();
                    continue;
                }
                if (!this.inRawJson && this.objectDepth == 1 && "library".equals(this.currentRootType)) {
                    if (isKeyword("action")) {
                        advance(6);
                        parseLibraryActionInto(obj);
                        continue;
                    }
                    if (isKeyword("function")) {
                        advance(8);
                        parseLibraryActionInto(obj);
                        continue;
                    }
                    if (isKeyword("func")) {
                        advance(4);
                        parseLibraryActionInto(obj);
                        continue;
                    }
                }

                ParsedKey key = readKey();
                skipWhitespaceAndComments(false);

                if (!this.inRawJson && key.name().equalsIgnoreCase("events")) {
                    ScriptEventCapability rootCapability = ScriptEventCapability.forRootType(this.currentRootType);
                    if (this.objectDepth == 1 && !rootCapability.supportsEvents()) {
                        throw error("'events' blocks are not allowed inside '" + this.currentRootType + "' definitions");
                    }
                    skipWhitespaceAndComments(false);
                    if (pos < length && (peek() == '=' || peek() == ':')) {
                        advance();
                        skipWhitespaceAndComments(false);
                    }
                    if (pos >= length || peek() != '{') {
                        throw error("Expected '{' block following 'events'");
                    }
                    // Only register top-level script events onto the root ScriptableObject;
                    // nested combo step / power-attack events remain scoped to their step JSON.
                    boolean registerRootBlocks = (this.objectDepth == 1);
                    ScriptEventCapability blockCapability = this.objectDepth == 1 ? rootCapability : ScriptEventCapability.COMBAT_AND_VISUAL;
                    JsonObject eventsObj = parseEventsBlock(registerRootBlocks, blockCapability);
                    obj.add("events", eventsObj);
                    continue;
                }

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
                    boolean enteringAbilitySetup = !this.inRawJson
                            && this.objectDepth == 1
                            && isAbilityRootType(this.currentRootType)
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
                    throw error("Expected '=', ':', or '{' after key '" + key.name() + "', but found '" + next + "'");
                }

                // Consume optional trailing semicolon or comma
                skipWhitespaceAndComments(false);
                if (pos < length && (peek() == ';' || peek() == ',')) {
                    advance();
                }

                HnsParserHelper.putValueWithDotPath(obj, key.name(), key.isQuoted(), value);
            }

            if (expectClosingBrace) {
                throw new HnsParseException("Unclosed '{' object block; expected '}'", openLine, openCol);
            }

            return obj;
        } finally {
            this.objectDepth--;
        }
    }

    private void parseVariableInto(Map<String, Object> targetMap) throws HnsParseException {
        skipWhitespaceAndComments(false);
        ParsedKey varKey = readKey();
        skipWhitespaceAndComments(false);
        if (pos >= length || (peek() != '=' && peek() != ':')) {
            throw error("Expected '=' after variable name '" + varKey.name() + "'");
        }
        advance(); // consume '=' or ':'
        skipWhitespaceAndComments(false);
        JsonElement varVal = readValue();
        skipWhitespaceAndComments(false);
        if (pos < length && (peek() == ';' || peek() == ',')) {
            advance();
        }
        if (varVal.isJsonPrimitive()) {
            JsonPrimitive p = varVal.getAsJsonPrimitive();
            if (p.isBoolean()) targetMap.put(varKey.name(), p.getAsBoolean());
            else if (p.isNumber()) targetMap.put(varKey.name(), p.getAsNumber());
            else targetMap.put(varKey.name(), p.getAsString());
        } else {
            targetMap.put(varKey.name(), varVal.toString());
        }
    }

    private void parseAbilityParamInto() throws HnsParseException {
        skipWhitespaceAndComments(false);
        ParsedKey paramKey = readKey();
        String paramName = paramKey.name();
        if ("id".equals(paramName) || "event".equals(paramName) || paramName.startsWith("event.")) {
            throw error("Reserved identifier '" + paramName + "' cannot be declared as 'param var'");
        }
        if (paramName.contains(".") || paramName.contains(":")) {
            throw error("Ability parameter name '" + paramName + "' cannot contain '.' or ':'");
        }
        if (this.abilityParameters.containsKey(paramName)) {
            throw error("Duplicate ability parameter '" + paramName + "'");
        }

        skipWhitespaceAndComments(false);
        Object defaultValue = null;
        if (pos < length && (peek() == '=' || peek() == ':')) {
            advance(); // consume '=' or ':'
            skipWhitespaceAndComments(false);
            JsonElement defaultElement = readValue();
            defaultValue = HnsParserHelper.jsonElementToJavaObject(defaultElement);
            skipWhitespaceAndComments(false);
        }
        if (pos < length && (peek() == ';' || peek() == ',')) {
            advance();
        }
        this.abilityParameters.put(paramName, defaultValue);
    }

    private void parseLibraryActionInto(JsonObject libraryObj) throws HnsParseException {
        skipWhitespaceAndComments(false);
        ParsedKey fnKey = readKey();
        String fnName = fnKey.name();
        if (fnName.contains(".") || fnName.contains(":")) {
            throw error("Library action name '" + fnName + "' cannot contain '.' or ':'");
        }

        skipWhitespaceAndComments(false);
        if (pos < length && (peek() == '=' || peek() == ':')) {
            advance(); // consume optional '=' or ':'
            skipWhitespaceAndComments(false);
        }

        String bodyContent = extractBalancedBracesContent();
        ScriptLibraryFunction fn = ScriptStatementParser.parseLibraryFunction(fnName, bodyContent);
        if (this.libraryFunctions.containsKey(fnName)) {
            throw error("Duplicate library action '" + fnName + "'");
        }
        this.libraryFunctions.put(fnName, fn);

        JsonObject fnMeta = libraryObj.has("actions") && libraryObj.get("actions").isJsonObject()
                ? libraryObj.getAsJsonObject("actions")
                : new JsonObject();
        JsonArray paramNames = new JsonArray();
        for (ScriptParameter param : fn.getParameters()) {
            paramNames.add(param.name());
        }
        fnMeta.add(fnName, paramNames);
        libraryObj.add("actions", fnMeta);

        skipWhitespaceAndComments(false);
        if (pos < length && (peek() == ';' || peek() == ',')) {
            advance();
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
                throw error("Expected '{' block after event name '" + eventKey.name() + "'");
            }

            String blockContent = extractBalancedBracesContent();
            CombatEventTrigger eventTrigger = CombatEventParser.parse(eventKey.name());
            if (capability == ScriptEventCapability.VISUAL_ONLY
                    && (eventTrigger == null || !capability.allowsDomain(eventTrigger.domain()))) {
                throw error("Event '" + eventKey.name() + "' is not allowed inside visual-only '" + this.currentRootType + "' definitions");
            }
            ScriptEventBlock scriptBlock = ScriptStatementParser.parseEventBlock(blockContent, eventTrigger, capability);
            if (registerRootBlocks) {
                this.eventBlocks.put(eventKey.name(), scriptBlock);
            }

            // Populate legacy actions JsonObject for backwards compatibility
            JsonObject legacyActions = new JsonObject();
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

        throw new HnsParseException("Unclosed '{' in 'events' block; expected '}'", openLine, openCol);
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
        return JsonNull.INSTANCE;
    }

    private String extractBalancedBracesContent() throws HnsParseException {
        skipWhitespaceAndComments(true);
        if (pos >= length || peek() != '{') {
            throw error("Expected '{' to start block, found '" + (pos < length ? peek() : "EOF") + "'");
        }
        advance(); // consume opening '{'
        int startPos = pos;
        int depth = 1;
        int openLine = line;
        int openCol = col;

        while (pos < length && depth > 0) {
            char c = peek();
            if (c == '"' || c == '\'') {
                char quote = advance();
                while (pos < length && peek() != quote) {
                    if (peek() == '\\') advance();
                    advance();
                }
                if (pos < length) advance(); // consume closing quote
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
                    return content;
                }
                advance();
            } else {
                advance();
            }
        }

        if (depth > 0) {
            throw new HnsParseException("Unclosed '{' block; expected '}'", openLine, openCol);
        }
        return "";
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

            skipWhitespaceAndComments(false);
            if (pos < length && (peek() == ',' || peek() == ';')) {
                advance();
            }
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
            String strVal = interpolateString(readQuotedString());
            skipWhitespaceAndComments(false);
            if (!this.inRawJson && pos < length && peek() == '{') {
                JsonObject prefixedObj = readObjectBlock();
                if (prefixedObj.has("id")) {
                    throw error("Cannot redeclare 'id' inside parameterized block for '" + strVal + "'");
                }
                prefixedObj.addProperty("id", strVal);
                return prefixedObj;
            }
            return new JsonPrimitive(strVal);
        }

        String raw = readUnquotedValue();
        if (raw.isEmpty()) {
            throw error("Expected value but found '" + c + "'");
        }

        // Static variable substitution
        if (staticVariables.containsKey(raw)) {
            Object val = staticVariables.get(raw);
            if (val instanceof Number n) {
                return new JsonPrimitive(n);
            } else if (val instanceof Boolean b) {
                return new JsonPrimitive(b);
            } else {
                return new JsonPrimitive(String.valueOf(val));
            }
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
                    || ch == ';' || ch == ',' || ch == '#' || ch == '\n' || ch == '\r'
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
            if (ch == '\n' || ch == '\r' || ch == ';' || ch == ',' || ch == '}' || ch == ']' || ch == '#'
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
        char quoteChar = advance(); // consume opening quote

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
                    throw new HnsParseException("Unterminated escape sequence", line, col);
                }
                char esc = advance();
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
                            throw new HnsParseException("Incomplete unicode escape sequence", line, col);
                        }
                        String hex = input.substring(pos, pos + 4);
                        pos += 4;
                        col += 4;
                        try {
                            sb.append((char) Integer.parseInt(hex, 16));
                        } catch (NumberFormatException e) {
                            throw new HnsParseException("Invalid unicode escape: \\u" + hex, line, col);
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

    /**
     * Interpolates ${expression} embedded blocks inside a string literal using the current static variables.
     * Evaluates expressions through the ScriptStatementParser engine.
     *
     * @param text The raw string literal text.
     * @return Interpolated string with evaluated expression results substituted.
     */
    private String interpolateString(String text) {
        if (text == null || !text.contains("${")) {
            return text;
        }
        Matcher matcher = INTERPOLATION_PATTERN.matcher(text);
        if (!matcher.find()) {
            return text;
        }

        ScriptExecutionContext context = new ScriptExecutionContext(
                null, null, null, null, null, this.staticVariables, Collections.emptySet()
        );

        StringBuilder sb = new StringBuilder();
        int lastEnd = 0;
        matcher.reset();
        while (matcher.find()) {
            sb.append(text, lastEnd, matcher.start());
            String exprString = matcher.group(1).trim();
            try {
                ScriptExpression expr = ScriptStatementParser.parseExpression(exprString);
                Object evaluated = expr.evaluate(context);
                sb.append(formatInterpolatedValue(evaluated));
            } catch (Exception e) {
                // On evaluation failure, preserve raw ${...} pattern
                sb.append(matcher.group(0));
            }
            lastEnd = matcher.end();
        }
        sb.append(text, lastEnd, text.length());
        return sb.toString();
    }

    private static String formatInterpolatedValue(Object val) {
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

        throw new HnsParseException("Unclosed multi-line comment '/*'", startLine, startCol);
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

    private HnsParseException error(String message) {
        return new HnsParseException(message, line, col);
    }
}
