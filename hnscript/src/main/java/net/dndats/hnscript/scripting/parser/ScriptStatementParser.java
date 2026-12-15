package net.dndats.hnscript.scripting.parser;

import net.dndats.hnscript.exception.ErrorCodeEnum;
import net.dndats.hnscript.exception.HnsParseException;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry;
import net.dndats.hnscript.scripting.ast.ScriptBuiltins;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExpression;
import net.dndats.hnscript.scripting.ast.ScriptExpression.BinaryExpression;
import net.dndats.hnscript.scripting.ast.ScriptExpression.BinaryOp;
import net.dndats.hnscript.scripting.ast.ScriptExpression.BuiltinCallExpression;
import net.dndats.hnscript.scripting.ast.ScriptExpression.EventParameterExpression;
import net.dndats.hnscript.scripting.ast.ScriptExpression.LibraryCallExpression;
import net.dndats.hnscript.scripting.ast.ScriptExpression.LiteralExpression;
import net.dndats.hnscript.scripting.ast.ScriptExpression.QualifiedVariableExpression;
import net.dndats.hnscript.scripting.ast.ScriptExpression.UnaryExpression;
import net.dndats.hnscript.scripting.ast.ScriptExpression.UnaryOp;
import net.dndats.hnscript.scripting.ast.ScriptExpression.VariableExpression;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hnscript.scripting.ast.ScriptStatement.ActionStatement;
import net.dndats.hnscript.scripting.ast.ScriptStatement.AfterTicksStatement;
import net.dndats.hnscript.scripting.ast.ScriptStatement.AssignmentStatement;
import net.dndats.hnscript.scripting.ast.ScriptStatement.CompoundAssignmentStatement;
import net.dndats.hnscript.scripting.ast.ScriptStatement.ElseIfBranch;
import net.dndats.hnscript.scripting.ast.ScriptStatement.IfStatement;
import net.dndats.hnscript.scripting.ast.ScriptStatement.LibraryCallStatement;
import net.dndats.hnscript.scripting.ast.ScriptStatement.QualifiedAssignmentStatement;
import net.dndats.hnscript.scripting.ast.ScriptStatement.QualifiedCompoundAssignmentStatement;
import net.dndats.hnscript.scripting.ast.ScriptStatement.ReturnStatement;
import net.dndats.hnscript.scripting.ast.ScriptStatement.SpatialFilter;
import net.dndats.hnscript.scripting.ast.ScriptStatement.SpatialScopeStatement;
import net.dndats.hnscript.scripting.ast.ScriptStatement.SrsStatement;
import net.dndats.hnscript.scripting.ast.ScriptStatement.SwitchCase;
import net.dndats.hnscript.scripting.ast.ScriptStatement.SwitchStatement;
import net.dndats.hnscript.scripting.ast.ScriptStatement.TargetScopeStatement;
import net.dndats.hnscript.scripting.events.ActionAudience;
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.events.EventParameterSpec;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.scripting.script_classes.ScriptLibrary;
import net.dndats.hnscript.utils.helper.HnsStringHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dedicated parser for procedural statements, conditionals (if/else if/else),
 * Safe Repetition Structures (repeatWhile/stopWhen), library calls, and expressions.
 */
public final class ScriptStatementParser {

    private static final String EVENT_NAMESPACE_PREFIX = "event.";
    private static final Set<String> SCRIPT_REF_PARAM_KEYS = ConcurrentHashMap.newKeySet();

    /**
     * Registers parameter keys whose unquoted identifier values inside object blocks
     * should be treated as script reference literals rather than variable lookups.
     */
    public static void registerScriptRefParamKeys(String... keys) {
        if (keys == null) {
            return;
        }
        for (String key : keys) {
            if (key != null && !key.isBlank()) {
                SCRIPT_REF_PARAM_KEYS.add(key.trim());
            }
        }
    }

    private final String input;
    private final int length;
    @Nullable
    private final CombatEventTrigger eventTrigger;
    private final ScriptEventCapability eventCapability;
    private final ScriptSymbolTable symbolTable;
    private int blockDepth = 0;
    private boolean consumeCommasInWhitespace = true;
    private boolean allowIdentObjectLiterals = true;
    @Nullable
    private String currentObjectParamKey = null;
    private int pos = 0;
    private int line;
    private int col;

    private ScriptStatementParser(
            String input,
            int baseLine,
            int baseCol,
            @Nullable CombatEventTrigger eventTrigger,
            @Nullable ScriptEventCapability eventCapability,
            @Nullable ScriptSymbolTable symbolTable
    ) {
        this.input = input != null ? input : "";
        this.length = this.input.length();
        this.line = Math.max(1, baseLine);
        this.col = Math.max(1, baseCol);
        this.eventTrigger = eventTrigger;
        this.eventCapability = eventCapability != null ? eventCapability : ScriptEventCapability.BIDIRECTIONAL;
        this.symbolTable = symbolTable != null ? symbolTable : new ScriptSymbolTable();
    }

    /**
     * Parses a block of procedural statements into an executable ScriptEventBlock.
     *
     * @param scriptBody The string containing statement code.
     * @return Compiled ScriptEventBlock.
     * @throws HnsParseException If a syntax error is encountered.
     */
    public static ScriptEventBlock parseEventBlock(String scriptBody) throws HnsParseException {
        return parseEventBlock(scriptBody, 1, 1, null, ScriptEventCapability.BIDIRECTIONAL, null);
    }

    /**
     * Parses a block of procedural statements into an executable ScriptEventBlock, validating
     * {@code event.<param>} references and {@code at <target>} scopes against the enclosing
     * event's registered schema when provided.
     *
     * @param scriptBody   The string containing statement code.
     * @param eventTrigger Optional resolved event domain/phase trigger for schema validation.
     * @return Compiled ScriptEventBlock.
     * @throws HnsParseException If a syntax or schema error is encountered.
     */
    public static ScriptEventBlock parseEventBlock(
            String scriptBody,
            @Nullable CombatEventTrigger eventTrigger
    ) throws HnsParseException {
        return parseEventBlock(scriptBody, 1, 1, eventTrigger, ScriptEventCapability.BIDIRECTIONAL, null);
    }

    /**
     * Parses an event block enforcing both event parameter schema validation and the
     * enclosing object's {@link ScriptEventCapability}.
     */
    public static ScriptEventBlock parseEventBlock(
            String scriptBody,
            @Nullable CombatEventTrigger eventTrigger,
            @Nullable ScriptEventCapability eventCapability
    ) throws HnsParseException {
        return parseEventBlock(scriptBody, 1, 1, eventTrigger, eventCapability, null);
    }

    /**
     * Parses an event block with full global file coordinates and compile-time symbol table validation.
     *
     * @param scriptBody      The string containing statement code.
     * @param baseLine        1-based starting line number inside the source file.
     * @param baseCol         1-based starting column number inside the source file.
     * @param eventTrigger    Optional resolved event trigger for schema validation.
     * @param eventCapability Capability guard governing visual-only vs combat actions.
     * @param symbolTable     Pre-populated symbol table containing enclosing file/object variables.
     * @return Compiled ScriptEventBlock.
     * @throws HnsParseException If a syntax, schema, or symbol error is encountered.
     */
    public static ScriptEventBlock parseEventBlock(
            String scriptBody,
            int baseLine,
            int baseCol,
            @Nullable CombatEventTrigger eventTrigger,
            @Nullable ScriptEventCapability eventCapability,
            @Nullable ScriptSymbolTable symbolTable
    ) throws HnsParseException {
        ScriptStatementParser parser = new ScriptStatementParser(
                scriptBody, baseLine, baseCol, eventTrigger, eventCapability, symbolTable
        );
        List<ScriptStatement> statements = parser.parseStatementList(false);
        return new ScriptEventBlock(statements);
    }

    /**
     * Parses a single expression string into an evaluatable ScriptExpression.
     *
     * @param expressionString The raw expression text.
     * @return Evaluatable ScriptExpression instance.
     * @throws HnsParseException If a syntax error is encountered.
     */
    public static ScriptExpression parseExpression(String expressionString) throws HnsParseException {
        return parseExpression(expressionString, 1, 1, null, null);
    }

    /**
     * Parses a single expression string with exact source coordinates, event trigger schema, and symbol validation.
     *
     * @param expressionString The raw expression text.
     * @param baseLine         1-based starting line number.
     * @param baseCol          1-based starting column number.
     * @param eventTrigger     Optional enclosing event trigger schema.
     * @param symbolTable      Symbol table validating referenced identifiers.
     * @return Evaluatable ScriptExpression instance.
     * @throws HnsParseException If a syntax, schema, or symbol error is encountered.
     */
    public static ScriptExpression parseExpression(
            String expressionString,
            int baseLine,
            int baseCol,
            @Nullable CombatEventTrigger eventTrigger,
            @Nullable ScriptSymbolTable symbolTable
    ) throws HnsParseException {
        return parseExpression(expressionString, baseLine, baseCol, eventTrigger, symbolTable, null);
    }

    /**
     * Parses a single expression string with exact source coordinates, event trigger schema,
     * symbol validation, and optional target parameter key context for unquoted script references.
     */
    public static ScriptExpression parseExpression(
            String expressionString,
            int baseLine,
            int baseCol,
            @Nullable CombatEventTrigger eventTrigger,
            @Nullable ScriptSymbolTable symbolTable,
            @Nullable String paramKey
    ) throws HnsParseException {
        ScriptStatementParser parser = new ScriptStatementParser(
                expressionString, baseLine, baseCol, eventTrigger, ScriptEventCapability.BIDIRECTIONAL, symbolTable
        );
        parser.currentObjectParamKey = paramKey;
        ScriptExpression expr = parser.parseExpression();
        parser.skipWhitespaceAndComments();
        if (parser.pos < parser.length) {
            throw parser.error(ErrorCodeEnum.UNEXPECTED_TOKEN, "Unexpected token '" + parser.peek() + "' in expression");
        }
        return expr;
    }

    private List<ScriptStatement> parseStatementList(boolean stopOnClosingBrace) throws HnsParseException {
        List<ScriptStatement> statements = new ArrayList<>();

        while (pos < length) {
            skipWhitespaceAndComments();
            if (pos >= length) {
                break;
            }

            if (stopOnClosingBrace && peek() == '}') {
                break;
            }

            ScriptStatement stmt = parseSingleStatement();
            if (stmt != null) {
                statements.add(stmt);
            }

            // Consume optional trailing semicolon
            skipWhitespaceAndComments();
            if (pos < length && peek() == ';') {
                advance();
            }
        }

        return statements;
    }

    private List<ScriptStatement> parseNestedBlock() throws HnsParseException {
        this.blockDepth++;
        this.symbolTable.pushScope();
        try {
            return parseStatementList(true);
        } finally {
            this.symbolTable.popScope();
            this.blockDepth--;
        }
    }

    @Nullable
    private ScriptStatement parseSingleStatement() throws HnsParseException {
        if (isKeyword("if")) {
            return parseIfStatement();
        } else if (isKeyword("switch") || isKeyword("match")) {
            return parseSwitchStatement();
        } else if (isKeyword("return")) {
            return parseReturnStatement();
        } else if (isKeyword("repeatWhile")) {
            return parseSrsStatement();
        } else if (isKeyword("afterTicks")) {
            return parseAfterTicksStatement();
        } else if (isKeyword("public") || isKeyword("private")) {
            throw error(ErrorCodeEnum.INVALID_VISIBILITY_SCOPE, "Visibility modifiers ('public' / 'private') can only be declared at file or root object scope, not inside event blocks");
        } else if (isKeyword("param")) {
            return parseParamDeclaration();
        } else if (isKeyword("var") || isKeyword("local") || isKeyword("persistent") || isKeyword("static")) {
            return parseVarDeclaration();
        } else {
            return parseAssignmentOrAction();
        }
    }

    private ScriptStatement parseSwitchStatement() throws HnsParseException {
        if (isKeyword("switch")) {
            advance(6);
        } else {
            advance(5); // match
        }
        skipWhitespaceAndComments();

        ScriptExpression selector = parseHeaderExpression();
        skipWhitespaceAndComments();

        if (pos >= length || peek() != '{') {
            throw error(ErrorCodeEnum.INVALID_CONDITION_SYNTAX, "Expected '{' following switch expression");
        }
        advance(); // consume '{'

        List<SwitchCase> cases = new ArrayList<>();
        List<ScriptStatement> defaultBranch = null;

        this.blockDepth++;
        try {
            while (pos < length) {
                skipWhitespaceAndComments();
                if (pos >= length) {
                    throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in 'switch' block; expected '}'");
                }
                if (peek() == '}') {
                    advance(); // consume '}'
                    return new SwitchStatement(selector, cases, defaultBranch);
                }

                if (isKeyword("default")) {
                    if (defaultBranch != null) {
                        throw error(ErrorCodeEnum.DUPLICATE_SWITCH_DEFAULT, "Duplicate 'default' branch in 'switch' statement");
                    }
                    advance(7);
                    skipWhitespaceAndComments();
                    if (pos < length && peek() == ':') {
                        advance();
                        skipWhitespaceAndComments();
                    }
                    if (pos >= length || peek() != '{') {
                        throw error(ErrorCodeEnum.INVALID_CONDITION_SYNTAX, "Expected '{' after 'default' in 'switch' statement");
                    }
                    advance(); // consume '{'
                    defaultBranch = parseNestedBlock();
                    if (pos >= length || peek() != '}') {
                        throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in 'switch' default branch; expected '}'");
                    }
                    advance(); // consume '}'
                } else {
                    if (isKeyword("case")) {
                        advance(4);
                        skipWhitespaceAndComments();
                    }
                    List<ScriptExpression> matchExprs = new ArrayList<>();
                    boolean prevCommaMode = this.consumeCommasInWhitespace;
                    this.consumeCommasInWhitespace = false;
                    try {
                        while (true) {
                            matchExprs.add(parseHeaderExpression());
                            skipWhitespaceAndComments();
                            if (pos < length && peek() == ',') {
                                advance();
                                skipWhitespaceAndComments();
                            } else {
                                break;
                            }
                        }
                    } finally {
                        this.consumeCommasInWhitespace = prevCommaMode;
                    }
                    if (pos < length && peek() == ':') {
                        advance();
                        skipWhitespaceAndComments();
                    }
                    if (pos >= length || peek() != '{') {
                        throw error(ErrorCodeEnum.INVALID_CONDITION_SYNTAX, "Expected '{' after 'switch' case value(s)");
                    }
                    advance(); // consume '{'
                    List<ScriptStatement> caseBody = parseNestedBlock();
                    if (pos >= length || peek() != '}') {
                        throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in 'switch' case block; expected '}'");
                    }
                    advance(); // consume '}'
                    cases.add(new SwitchCase(matchExprs, caseBody));
                }

                skipWhitespaceAndComments();
                if (pos < length && (peek() == ';' || peek() == ',')) {
                    advance();
                }
            }
        } finally {
            this.blockDepth--;
        }

        throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in 'switch' block; expected '}'");
    }

    private ScriptStatement parseIfStatement() throws HnsParseException {
        advance(2); // consume "if"
        skipWhitespaceAndComments();

        ScriptExpression condition = parseHeaderExpression();
        skipWhitespaceAndComments();

        if (pos >= length || peek() != '{') {
            throw error(ErrorCodeEnum.INVALID_CONDITION_SYNTAX, "Expected '{' following 'if' condition");
        }
        advance(); // consume '{'
        List<ScriptStatement> thenBranch = parseNestedBlock();
        if (pos >= length || peek() != '}') {
            throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in 'if' block; expected '}'");
        }
        advance(); // consume '}'

        List<ElseIfBranch> elseIfBranches = new ArrayList<>();
        List<ScriptStatement> elseBranch = null;

        while (pos < length) {
            skipWhitespaceAndComments();
            if (!isKeyword("else")) {
                break;
            }

            advance(4); // consume "else"
            skipWhitespaceAndComments();

            if (isKeyword("if")) {
                advance(2); // consume "if"
                skipWhitespaceAndComments();
                ScriptExpression elseIfCond = parseHeaderExpression();
                skipWhitespaceAndComments();

                if (pos >= length || peek() != '{') {
                    throw error(ErrorCodeEnum.INVALID_CONDITION_SYNTAX, "Expected '{' following 'else if' condition");
                }
                advance(); // consume '{'
                List<ScriptStatement> elseIfStmts = parseNestedBlock();
                if (pos >= length || peek() != '}') {
                    throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in 'else if' block; expected '}'");
                }
                advance(); // consume '}'
                elseIfBranches.add(new ElseIfBranch(elseIfCond, elseIfStmts));
            } else {
                if (pos >= length || peek() != '{') {
                    throw error(ErrorCodeEnum.INVALID_CONDITION_SYNTAX, "Expected '{' following 'else'");
                }
                advance(); // consume '{'
                elseBranch = parseNestedBlock();
                if (pos >= length || peek() != '}') {
                    throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in 'else' block; expected '}'");
                }
                advance(); // consume '}'
                break;
            }
        }

        return new IfStatement(condition, thenBranch, elseIfBranches, elseBranch);
    }

    private ScriptStatement parseSrsStatement() throws HnsParseException {
        advance(11); // consume "repeatWhile"
        skipWhitespaceAndComments();

        ScriptExpression repeatWhile = parseHeaderExpression();
        skipWhitespaceAndComments();

        if (pos >= length || peek() != '{') {
            throw error(ErrorCodeEnum.INVALID_CONDITION_SYNTAX, "Expected '{' following 'repeatWhile' condition");
        }
        advance(); // consume '{'
        List<ScriptStatement> repeatBlock = parseNestedBlock();
        if (pos >= length || peek() != '}') {
            throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in 'repeatWhile' block; expected '}'");
        }
        advance(); // consume '}'

        List<ScriptStatement> onEveryInteraction = null;
        skipWhitespaceAndComments();

        if (isKeyword("onEveryInteraction")) {
            advance(18); // consume "onEveryInteraction"
            skipWhitespaceAndComments();

            if (pos >= length || peek() != '{') {
                throw error(ErrorCodeEnum.INVALID_CONDITION_SYNTAX, "Expected '{' following 'onEveryInteraction'");
            }
            advance(); // consume '{'
            onEveryInteraction = parseNestedBlock();
            if (pos >= length || peek() != '}') {
                throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in 'onEveryInteraction' block; expected '}'");
            }
            advance(); // consume '}'
        }

        skipWhitespaceAndComments();
        if (!isKeyword("stopWhen")) {
            throw error(ErrorCodeEnum.MISSING_SRS_STOP_WHEN, "Missing mandatory 'stopWhen' clause for Safe Repetition Structure (SRS)");
        }
        advance(8); // consume "stopWhen"
        skipWhitespaceAndComments();

        ScriptExpression stopWhen = parseExpression();
        return new SrsStatement(repeatWhile, repeatBlock, onEveryInteraction, stopWhen);
    }

    private ScriptStatement parseAfterTicksStatement() throws HnsParseException {
        advance(10); // consume "afterTicks"
        skipWhitespaceAndComments();

        if (pos >= length || peek() != '{') {
            throw error(ErrorCodeEnum.INVALID_CONDITION_SYNTAX, "Expected '{' following 'afterTicks'");
        }
        advance(); // consume '{'

        ScriptExpression ticksExpr = null;
        List<ScriptStatement> statements = new ArrayList<>();

        this.blockDepth++;
        this.symbolTable.pushScope();
        try {
            while (pos < length) {
                skipWhitespaceAndComments();
                if (pos >= length || peek() == '}') {
                    break;
                }

                if (isKeyword("ticks") || isKeyword("delay")) {
                    advance(5);
                    skipWhitespaceAndComments();
                    if (pos < length && (peek() == '=' || peek() == ':')) {
                        advance(); // consume '=' or ':'
                    }
                    skipWhitespaceAndComments();
                    ticksExpr = parseExpression();
                } else {
                    ScriptStatement stmt = parseSingleStatement();
                    if (stmt != null) {
                        statements.add(stmt);
                    }
                }

                skipWhitespaceAndComments();
                if (pos < length && (peek() == ';' || peek() == ',')) {
                    advance();
                }
            }
        } finally {
            this.symbolTable.popScope();
            this.blockDepth--;
        }

        if (pos >= length || peek() != '}') {
            throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in 'afterTicks' block; expected '}'");
        }
        advance(); // consume '}'

        return new AfterTicksStatement(ticksExpr, statements);
    }

    @Nullable
    private ScriptStatement parseParamDeclaration() throws HnsParseException {
        advance(5); // consume "param"
        throw error(ErrorCodeEnum.INVALID_VARIABLE_SCOPE, "'param var' can only be declared inside an ability 'setup' block");
    }

    private ScriptStatement parseVarDeclaration() throws HnsParseException {
        if (isKeyword("local")) {
            advance(5);
            skipWhitespaceAndComments();
            if (!isKeyword("var")) {
                throw error(ErrorCodeEnum.EXPECTED_VAR_KEYWORD, "Expected 'var' after 'local'");
            }
            advance(3);
        } else if (isKeyword("persistent")) {
            throw error(ErrorCodeEnum.INVALID_VARIABLE_SCOPE, "'persistent var' must be declared in the root object body, not inside event or library action blocks");
        } else if (isKeyword("static")) {
            throw error(ErrorCodeEnum.INVALID_VARIABLE_SCOPE, "'static var' must be declared at the top level of the file or root object, not inside event or library action blocks");
        } else if (isKeyword("var")) {
            advance(3);
        }
        skipWhitespaceAndComments();

        String varName = readIdentifier();
        validateWritableIdentifier(varName);
        if (varName.contains(".") || varName.contains(":")) {
            throw error(ErrorCodeEnum.INVALID_VARIABLE_NAME, "Variable name '" + varName + "' cannot contain '.' or ':'");
        }
        skipWhitespaceAndComments();

        if (pos >= length || (peek() != '=' && peek() != ':')) {
            throw error(ErrorCodeEnum.EXPECTED_ASSIGNMENT_OR_BLOCK, "Expected '=' after variable declaration '" + varName + "'");
        }
        advance(); // consume '=' or ':'
        skipWhitespaceAndComments();

        ScriptExpression initExpr = parseExpression();
        if (!this.symbolTable.declare(varName, ScriptSymbolTable.VariableKind.FRAME_LOCAL)) {
            throw error(ErrorCodeEnum.DUPLICATE_VARIABLE, "Variable '" + varName + "' is already declared in an enclosing scope");
        }
        return new ScriptStatement.FrameLocalDeclarationStatement(varName, initExpr);
    }

    private ScriptStatement parseAssignmentOrAction() throws HnsParseException {
        String identifier = readIdentifier();
        skipWhitespaceAndComments();

        BinaryOp compoundOp = peekCompoundAssignOp();
        if (compoundOp != null) {
            validateWritableIdentifier(identifier);
            if (identifier.contains(".")) {
                QualifiedVariableRef ref = requireWritableQualifiedVariable(identifier);
                advance(2); // consume operator (+=, -=, *=, /=, %=)
                skipWhitespaceAndComments();
                ScriptExpression rhs = parseExpression();
                return new QualifiedCompoundAssignmentStatement(ref.scriptId(), ref.varName(), compoundOp, rhs);
            }
            ScriptSymbolTable.VariableKind declaredKind = this.symbolTable.resolve(identifier);
            if (declaredKind == null) {
                throw error(ErrorCodeEnum.UNDECLARED_VARIABLE, "Undeclared variable '" + identifier + "'. Declare variables with 'local var', 'persistent var', or 'param var' before assigning.");
            }
            if (declaredKind == ScriptSymbolTable.VariableKind.STATIC) {
                throw error(ErrorCodeEnum.IMMUTABLE_STATIC_REASSIGN, "Cannot reassign immutable 'static var' '" + identifier + "'");
            }
            advance(2); // consume operator (+=, -=, *=, /=, %=)
            skipWhitespaceAndComments();
            ScriptExpression rhs = parseExpression();
            return new CompoundAssignmentStatement(identifier, compoundOp, rhs);
        }

        if (pos < length && (peek() == '=' || peek() == ':')) {
            validateWritableIdentifier(identifier);
            if (identifier.contains(".")) {
                QualifiedVariableRef ref = requireWritableQualifiedVariable(identifier);
                advance(); // consume '='
                skipWhitespaceAndComments();
                ScriptExpression expr = parseExpression();
                return new QualifiedAssignmentStatement(ref.scriptId(), ref.varName(), expr);
            }
            ScriptSymbolTable.VariableKind declaredKind = this.symbolTable.resolve(identifier);
            if (declaredKind == null) {
                throw error(ErrorCodeEnum.UNDECLARED_VARIABLE, "Undeclared variable '" + identifier + "'. Declare variables with 'local var', 'persistent var', 'static var', or 'param var' before assigning.");
            }
            if (declaredKind == ScriptSymbolTable.VariableKind.STATIC) {
                throw error(ErrorCodeEnum.IMMUTABLE_STATIC_REASSIGN, "Cannot reassign immutable 'static var' '" + identifier + "'");
            }
            advance(); // consume '='
            skipWhitespaceAndComments();
            ScriptExpression expr = parseExpression();
            return new AssignmentStatement(identifier, expr);
        }

        if ("at".equals(identifier) && pos < length && peek() != '{') {
            String rawTargetParam = readIdentifier();
            skipWhitespaceAndComments();
            SpatialFilter spatialFilter = resolveSpatialFilter(rawTargetParam);
            if (spatialFilter != null) {
                if (pos >= length || peek() != '(') {
                    throw error(ErrorCodeEnum.INVALID_AT_SCOPE, "Expected '(' after spatial selector 'at " + rawTargetParam + "'");
                }
                advance(); // consume '('
                skipWhitespaceAndComments();
                ScriptExpression radiusExpr = parseExpression();
                skipWhitespaceAndComments();
                if (pos >= length || peek() != ')') {
                    throw error(ErrorCodeEnum.INVALID_AT_SCOPE, "Expected closing ')' after radius expression in 'at " + rawTargetParam + "(...)'");
                }
                advance(); // consume ')'
                skipWhitespaceAndComments();
                if (pos >= length || peek() != '{') {
                    throw error(ErrorCodeEnum.INVALID_AT_SCOPE, "Expected '{' after 'at " + rawTargetParam + "(...)'");
                }
                advance(); // consume '{'
                List<ScriptStatement> scopedStatements = parseNestedBlock();
                if (pos >= length || peek() != '}') {
                    throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in 'at " + rawTargetParam + "(...)' block; expected '}'");
                }
                advance(); // consume '}'
                return new SpatialScopeStatement(spatialFilter, radiusExpr, scopedStatements);
            }

            String targetParam = normalizeAndValidateTargetParam(rawTargetParam);
            if (pos >= length || peek() != '{') {
                throw error(ErrorCodeEnum.INVALID_AT_SCOPE, "Expected '{' after 'at " + rawTargetParam + "'");
            }
            advance(); // consume '{'
            List<ScriptStatement> scopedStatements = parseNestedBlock();
            if (pos >= length || peek() != '}') {
                throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in 'at " + rawTargetParam + "' block; expected '}'");
            }
            advance(); // consume '}'
            return new TargetScopeStatement(targetParam, scopedStatements);
        }

        ActionAudience audience = null;
        boolean optional = false;
        if ("optional".equals(identifier) && pos < length && peek() != '{' && peek() != '(') {
            optional = true;
            identifier = readIdentifier();
            skipWhitespaceAndComments();
        }

        if (isKeyword("for")) {
            advance(3); // consume "for"
            skipWhitespaceAndComments();
            String audienceToken = readIdentifier();
            audience = ActionAudience.fromString(audienceToken);
            if (audience == null) {
                throw error(ErrorCodeEnum.INVALID_AUDIENCE, "Unknown audience '" + audienceToken + "' after 'for'; expected 'self' or 'all'");
            }
            skipWhitespaceAndComments();
        }

        if (identifier.contains(".")) {
            if (audience != null) {
                throw error(ErrorCodeEnum.INVALID_AUDIENCE, "Library call '" + identifier + "' does not support 'for " + audience.id() + "' modifier; specify audience inside the library action");
            }
            return parseLibraryCall(identifier, optional);
        }

        if (pos < length && peek() == '{') {
            validateActionInvocation(identifier, audience, optional);
            advance(); // consume '{'
            Map<String, ScriptExpression> params = parseObjectBlockEntries("action '" + identifier + "'");
            advance(); // consume '}'
            return new ActionStatement(identifier, params, audience, optional);
        }

        if (pos < length && peek() == '(') {
            validateActionInvocation(identifier, audience, optional);
            advance(); // consume '('
            skipWhitespaceAndComments();
            if (pos >= length || peek() != ')') {
                throw error(ErrorCodeEnum.INVALID_ACTION, "Action call '" + identifier + "()' does not take positional arguments; use '" + identifier + " { ... }'");
            }
            advance(); // consume ')'
            return new ActionStatement(identifier, Map.of(), audience, optional);
        }

        if (optional || ScriptActionRegistry.isRegistered(identifier)) {
            validateActionInvocation(identifier, audience, optional);
            return new ActionStatement(identifier, Map.of(), audience, optional);
        }

        throw error(ErrorCodeEnum.INVALID_ACTION, "Unexpected token or unknown script action '" + identifier + "'");
    }

    @Nullable
    private BinaryOp peekCompoundAssignOp() {
        if (pos + 1 >= length || peek(1) != '=') {
            return null;
        }
        return switch (peek()) {
            case '+' -> BinaryOp.ADD;
            case '-' -> BinaryOp.SUBTRACT;
            case '*' -> BinaryOp.MULTIPLY;
            case '/' -> BinaryOp.DIVIDE;
            case '%' -> BinaryOp.MODULO;
            default -> null;
        };
    }

    @Nullable
    private static SpatialFilter resolveSpatialFilter(@Nullable String selectorName) {
        if (selectorName == null) {
            return null;
        }
        return switch (selectorName) {
            case "entitiesInRadius" -> SpatialFilter.ALL_LIVING;
            case "hostilesInRadius" -> SpatialFilter.HOSTILES;
            case "alliesInRadius" -> SpatialFilter.ALLIES;
            default -> null;
        };
    }

    private void validateActionInvocation(String identifier, @Nullable ActionAudience audience, boolean optional) throws HnsParseException {
        if (!ScriptActionRegistry.isRegistered(identifier)) {
            if (optional) {
                return;
            }
            throw error(ErrorCodeEnum.INVALID_ACTION, "Unknown script action '" + identifier + "'");
        }
        if (this.eventCapability == ScriptEventCapability.CLIENT_SIDE && !ScriptActionRegistry.isVisualSafeAction(identifier)) {
            throw error(ErrorCodeEnum.INVALID_ACTION, "Gameplay action '" + identifier + "' is not allowed inside visual-only event blocks");
        }
        if (audience != null && !ScriptActionRegistry.supportsAudience(identifier)) {
            throw error(ErrorCodeEnum.INVALID_AUDIENCE, "Action '" + identifier + "' does not support 'for " + audience.id() + "' audience modifier");
        }
    }

    private record QualifiedLibraryTarget(String libraryId, String functionName) {
    }

    private ScriptStatement parseReturnStatement() throws HnsParseException {
        advance(6); // consume "return"
        skipHorizontalWhitespace();
        if (pos >= length) {
            return new ReturnStatement(null);
        }
        char next = peek();
        if (next == '\n' || next == '\r' || next == ';' || next == ',' || next == '}' || next == '#'
                || (next == '/' && (peek(1) == '/' || peek(1) == '*'))) {
            return new ReturnStatement(null);
        }
        return new ReturnStatement(parseExpression());
    }

    private QualifiedLibraryTarget splitQualifiedLibraryCall(String qualifiedCall) throws HnsParseException {
        int dotIdx = qualifiedCall.lastIndexOf('.');
        String libraryId = dotIdx > 0 ? qualifiedCall.substring(0, dotIdx) : "";
        String functionName = dotIdx >= 0 ? qualifiedCall.substring(dotIdx + 1) : "";

        if (ScriptLibrary.RESERVED_EVENT_NAMESPACE.equalsIgnoreCase(libraryId) || libraryId.startsWith(EVENT_NAMESPACE_PREFIX)) {
            throw error(ErrorCodeEnum.INVALID_LIBRARY_CALL, "Cannot invoke library action on reserved '" + ScriptLibrary.RESERVED_EVENT_NAMESPACE + "' namespace: '" + qualifiedCall + "'");
        }
        if (libraryId.isBlank() || functionName.isBlank()) {
            throw error(ErrorCodeEnum.INVALID_LIBRARY_CALL, "Invalid library call syntax '" + qualifiedCall + "'; expected '<libraryId>.<actionName>'");
        }
        return new QualifiedLibraryTarget(libraryId, functionName);
    }

    private ScriptStatement parseLibraryCall(String qualifiedCall, boolean optional) throws HnsParseException {
        QualifiedLibraryTarget target = splitQualifiedLibraryCall(qualifiedCall);

        if (pos < length && peek() == '{') {
            advance(); // consume '{'
            Map<String, ScriptExpression> namedParams = parseObjectBlockEntries("library call '" + qualifiedCall + "'");
            advance(); // consume '}'
            return new LibraryCallStatement(target.libraryId(), target.functionName(), namedParams, List.of(), optional);
        }

        if (pos < length && peek() == '(') {
            List<ScriptExpression> positionalArgs = parsePositionalArguments("library call '" + qualifiedCall + "'");
            return new LibraryCallStatement(target.libraryId(), target.functionName(), Map.of(), positionalArgs, optional);
        }

        throw error(ErrorCodeEnum.INVALID_LIBRARY_CALL, "Expected '{ ... }' or '( ... )' after library action '" + qualifiedCall + "'");
    }

    private ScriptExpression parseLibraryCallExpression(String qualifiedCall, boolean namedBlock, boolean optional) throws HnsParseException {
        QualifiedLibraryTarget target = splitQualifiedLibraryCall(qualifiedCall);
        if (namedBlock) {
            advance(); // consume '{'
            Map<String, ScriptExpression> namedParams = parseObjectBlockEntries("library call '" + qualifiedCall + "'");
            advance(); // consume '}'
            return new LibraryCallExpression(target.libraryId(), target.functionName(), namedParams, List.of(), optional);
        }
        List<ScriptExpression> positionalArgs = parsePositionalArguments("library call '" + qualifiedCall + "'");
        return new LibraryCallExpression(target.libraryId(), target.functionName(), Map.of(), positionalArgs, optional);
    }

    private List<ScriptExpression> parsePositionalArguments(String contextLabel) throws HnsParseException {
        advance(); // consume '('
        List<ScriptExpression> args = new ArrayList<>();
        while (pos < length) {
            skipWhitespaceAndComments();
            if (pos >= length) {
                throw error(ErrorCodeEnum.INVALID_EXPRESSION, "Unclosed '(' in " + contextLabel + "; expected ')'");
            }
            if (peek() == ')') {
                advance(); // consume ')'
                return args;
            }
            args.add(parseExpression());
            skipWhitespaceAndComments();
            if (pos < length && (peek() == ',' || peek() == ';')) {
                advance();
            }
        }
        throw error(ErrorCodeEnum.INVALID_EXPRESSION, "Unclosed '(' in " + contextLabel + "; expected ')'");
    }

    // -------------------------------------------------------------
    // Expression Parsing (Recursive Descent Precedence Climbing)
    // -------------------------------------------------------------

    public ScriptExpression parseExpression() throws HnsParseException {
        return parseLogicalOr();
    }

    private ScriptExpression parseLogicalOr() throws HnsParseException {
        ScriptExpression left = parseLogicalAnd();

        while (pos < length) {
            skipWhitespaceAndComments();
            if (peek() == '|' && peek(1) == '|') {
                advance(2);
                ScriptExpression right = parseLogicalAnd();
                left = new BinaryExpression(left, BinaryOp.OR, right);
            } else {
                break;
            }
        }
        return left;
    }

    private ScriptExpression parseLogicalAnd() throws HnsParseException {
        ScriptExpression left = parseComparison();

        while (pos < length) {
            skipWhitespaceAndComments();
            if (peek() == '&' && peek(1) == '&') {
                advance(2);
                ScriptExpression right = parseComparison();
                left = new BinaryExpression(left, BinaryOp.AND, right);
            } else {
                break;
            }
        }
        return left;
    }

    private ScriptExpression parseComparison() throws HnsParseException {
        ScriptExpression left = parseNullCoalescing();

        while (pos < length) {
            skipWhitespaceAndComments();
            BinaryOp op = null;

            if (peek() == '=' && peek(1) == '=') {
                advance(2);
                op = BinaryOp.EQUAL;
            } else if (peek() == '!' && peek(1) == '=') {
                advance(2);
                op = BinaryOp.NOT_EQUAL;
            } else if (peek() == '<' && peek(1) == '=') {
                advance(2);
                op = BinaryOp.LESS_EQUAL;
            } else if (peek() == '<') {
                advance();
                op = BinaryOp.LESS;
            } else if (peek() == '>' && peek(1) == '=') {
                advance(2);
                op = BinaryOp.GREATER_EQUAL;
            } else if (peek() == '>') {
                advance();
                op = BinaryOp.GREATER;
            } else {
                break;
            }

            ScriptExpression right = parseNullCoalescing();
            left = new BinaryExpression(left, op, right);
        }
        return left;
    }

    private ScriptExpression parseNullCoalescing() throws HnsParseException {
        ScriptExpression left = parseFallbackPipe();

        while (pos < length) {
            skipWhitespaceAndComments();
            if (peek() == '?' && peek(1) == '?') {
                advance(2);
                ScriptExpression right = parseFallbackPipe();
                left = new BinaryExpression(left, BinaryOp.COALESCE, right);
            } else {
                break;
            }
        }
        return left;
    }

    private ScriptExpression parseFallbackPipe() throws HnsParseException {
        ScriptExpression left = parseAdditive();

        while (pos < length) {
            skipWhitespaceAndComments();
            if (peek() == '|' && peek(1) != '|') {
                advance();
                ScriptExpression right = parseAdditive();
                left = new BinaryExpression(left, BinaryOp.PIPE, right);
            } else {
                break;
            }
        }
        return left;
    }

    private ScriptExpression parseAdditive() throws HnsParseException {
        ScriptExpression left = parseMultiplicative();

        while (pos < length) {
            skipWhitespaceAndComments();
            char c = peek();
            if (c == '+' || c == '-') {
                advance();
                BinaryOp op = (c == '+') ? BinaryOp.ADD : BinaryOp.SUBTRACT;
                ScriptExpression right = parseMultiplicative();
                left = new BinaryExpression(left, op, right);
            } else {
                break;
            }
        }
        return left;
    }

    private ScriptExpression parseMultiplicative() throws HnsParseException {
        ScriptExpression left = parsePower();

        while (pos < length) {
            skipWhitespaceAndComments();
            char c = peek();
            if (c == '*' && peek(1) != '*') {
                advance();
                ScriptExpression right = parsePower();
                left = new BinaryExpression(left, BinaryOp.MULTIPLY, right);
            } else if (c == '/' && peek(1) != '/' && peek(1) != '*') {
                advance();
                ScriptExpression right = parsePower();
                left = new BinaryExpression(left, BinaryOp.DIVIDE, right);
            } else if (c == '%') {
                advance();
                ScriptExpression right = parsePower();
                left = new BinaryExpression(left, BinaryOp.MODULO, right);
            } else {
                break;
            }
        }
        return left;
    }

    private ScriptExpression parsePower() throws HnsParseException {
        ScriptExpression left = parseUnary();
        skipWhitespaceAndComments();
        if (peek() == '*' && peek(1) == '*') {
            advance(2);
            ScriptExpression right = parsePower();
            return new BinaryExpression(left, BinaryOp.POWER, right);
        }
        return left;
    }

    private ScriptExpression parseUnary() throws HnsParseException {
        skipWhitespaceAndComments();
        if (pos >= length) {
            throw error(ErrorCodeEnum.INVALID_EXPRESSION, "Unexpected end of expression");
        }

        if (peek() == '!') {
            advance();
            return new UnaryExpression(UnaryOp.NOT, parseUnary());
        }
        if (peek() == '-' && !Character.isDigit(peek(1))) {
            advance();
            return new UnaryExpression(UnaryOp.NEGATE, parseUnary());
        }

        return parsePrimary();
    }

    private ScriptExpression parsePrimary() throws HnsParseException {
        skipWhitespaceAndComments();
        if (pos >= length) {
            throw error(ErrorCodeEnum.INVALID_EXPRESSION, "Unexpected end of expression");
        }

        char c = peek();

        // Array literal
        if (c == '[') {
            return parseArrayLiteral();
        }

        // Object / nested parameter block literal
        if (c == '{') {
            return parseObjectLiteral();
        }

        // Parentheses (unambiguous delimiter allows named library/object blocks inside)
        if (c == '(') {
            advance();
            boolean prevAllow = this.allowIdentObjectLiterals;
            this.allowIdentObjectLiterals = true;
            ScriptExpression expr;
            try {
                expr = parseExpression();
            } finally {
                this.allowIdentObjectLiterals = prevAllow;
            }
            skipWhitespaceAndComments();
            if (pos >= length || peek() != ')') {
                throw error(ErrorCodeEnum.INVALID_EXPRESSION, "Expected closing ')' in expression");
            }
            advance();
            return expr;
        }

        // Quoted or triple-quoted string literal (optionally followed by '{ ... }' object overrides)
        if (c == '"' || c == '\'') {
            ScriptExpression strExpr = parseStringExpression();
            skipWhitespaceAndComments();
            if (this.allowIdentObjectLiterals && strExpr instanceof LiteralExpression lit && lit.value() instanceof String idStr
                    && pos < length && peek() == '{') {
                return parsePrefixedObjectExpression(idStr);
            }
            return strExpr;
        }

        // Number literal (including negative numbers)
        if (Character.isDigit(c) || (c == '-' && Character.isDigit(peek(1)))) {
            return new LiteralExpression(readNumberLiteral());
        }

        // Identifier, keyword, event.<param>, script reference, or boolean/null literal
        int identLine = this.line;
        int identCol = this.col;
        String ident = readIdentifier();
        skipHorizontalWhitespace();

        boolean optionalCall = false;
        if ("optional".equals(ident) && pos < length && (peek() == '"' || peek() == '\'' || Character.isLetter(peek()) || peek() == '_')) {
            optionalCall = true;
            identLine = this.line;
            identCol = this.col;
            ident = readIdentifier();
        }
        skipWhitespaceAndComments();

        if (optionalCall) {
            if (!ident.contains(".") || ident.contains(":")) {
                throw error(
                        ErrorCodeEnum.INVALID_LIBRARY_CALL,
                        "'optional' in expressions must precede a library call (e.g. 'optional mod_x.fn(...)')",
                        identLine,
                        identCol
                );
            }
            if (pos < length && peek() == '(') {
                return parseLibraryCallExpression(ident, false, true);
            }
            if (this.allowIdentObjectLiterals && pos < length && peek() == '{') {
                return parseLibraryCallExpression(ident, true, true);
            }
            throw error(
                    ErrorCodeEnum.INVALID_LIBRARY_CALL,
                    "Expected '(...)' or '{...}' after optional library call '" + ident + "'",
                    identLine,
                    identCol
            );
        }

        if (ident.equalsIgnoreCase("true")) {
            return new LiteralExpression(true);
        }
        if (ident.equalsIgnoreCase("false")) {
            return new LiteralExpression(false);
        }
        if (ident.equalsIgnoreCase("null")) {
            return new LiteralExpression(null);
        }
        if ("event".equals(ident) || ident.startsWith(EVENT_NAMESPACE_PREFIX)) {
            String paramName = parseAndValidateEventParameterName(ident);
            return new EventParameterExpression(paramName);
        }

        if (ident.contains(".")) {
            if (!ident.contains(":") && pos < length && peek() == '(') {
                return parseLibraryCallExpression(ident, false, false);
            }
            if (!ident.contains(":") && this.allowIdentObjectLiterals && pos < length && peek() == '{') {
                return parseLibraryCallExpression(ident, true, false);
            }
            QualifiedVariableRef ref = trySplitQualifiedVariable(ident);
            if (ref != null) {
                if (ScriptLibraryLoader.INSTANCE.getLibrary(ref.scriptId()) != null) {
                    throw error(
                            ErrorCodeEnum.INVALID_LIBRARY_CALL,
                            "Library member '" + ident + "' must be called as a function (e.g. '" + ident + "(...)')",
                            identLine, identCol);
                }
                return new QualifiedVariableExpression(ref.scriptId(), ref.varName());
            }
            throw error(
                    ErrorCodeEnum.INVALID_IDENTIFIER,
                    "Invalid dotted identifier '" + ident + "'", identLine, identCol);
        }
        if (pos < length && peek() == '(') {
            ScriptBuiltins.BuiltinSpec builtin = ScriptBuiltins.getSpec(ident);
            if (builtin == null) {
                throw error(
                        ErrorCodeEnum.INVALID_LIBRARY_CALL,
                        "Unknown built-in function '" + ident + "'", identLine, identCol);
            }
            List<ScriptExpression> args = parsePositionalArguments("function '" + ident + "'");
            if (!builtin.acceptsArgCount(args.size())) {
                throw error(
                        ErrorCodeEnum.INVALID_LIBRARY_CALL,
                        "Built-in function '" + ident + "' does not accept " + args.size() + " argument(s)",
                        identLine, identCol);
            }
            return new BuiltinCallExpression(builtin.name(), args);
        }

        if (this.allowIdentObjectLiterals && pos < length && peek() == '{') {
            return parsePrefixedObjectExpression(ident);
        }

        if (this.symbolTable.isDeclared(ident)) {
            return new VariableExpression(ident);
        }

        if (ident.contains(":") || (this.currentObjectParamKey != null && SCRIPT_REF_PARAM_KEYS.contains(this.currentObjectParamKey))) {
            return new LiteralExpression(ident);
        }

        throw error(
                ErrorCodeEnum.UNDECLARED_VARIABLE,
                "Undeclared variable '" + ident + "' in expression. Declared variables: " + this.symbolTable.getDeclaredNames(),
                identLine,
                identCol
        );
    }

    private ScriptExpression parseHeaderExpression() throws HnsParseException {
        boolean prevAllow = this.allowIdentObjectLiterals;
        this.allowIdentObjectLiterals = false;
        try {
            return parseExpression();
        } finally {
            this.allowIdentObjectLiterals = prevAllow;
        }
    }

    private ScriptExpression parsePrefixedObjectExpression(String idValue) throws HnsParseException {
        advance(); // consume '{'
        Map<String, ScriptExpression> body = parseObjectBlockEntries("parameterized block '" + idValue + "'");
        advance(); // consume '}'
        if (body.containsKey("id")) {
            throw error(ErrorCodeEnum.REDECLARED_ID_IN_BLOCK, "Cannot redeclare 'id' inside parameterized block for '" + idValue + "'");
        }
        Map<String, ScriptExpression> merged = new LinkedHashMap<>();
        merged.put("id", new LiteralExpression(idValue));
        merged.putAll(body);
        return new ScriptExpression.ObjectExpression(merged);
    }

    private ScriptExpression parseStringExpression() throws HnsParseException {
        int strStartLine = this.line;
        int strStartCol = this.col;
        String raw = readQuotedString();
        if (!HnsStringHelper.containsInterpolation(raw)) {
            return new LiteralExpression(raw);
        }

        List<HnsStringHelper.InterpolationSegment> segments = HnsStringHelper.splitInterpolation(raw);
        List<ScriptExpression> parts = new ArrayList<>(segments.size());
        for (HnsStringHelper.InterpolationSegment segment : segments) {
            if (!segment.isExpression()) {
                parts.add(new LiteralExpression(segment.content()));
                continue;
            }
            int segLine = strStartLine + segment.lineOffset();
            int segCol = segment.lineOffset() == 0
                    ? (strStartCol + 1 + segment.colOffset())
                    : (segment.colOffset() + 1);
            ScriptExpression expr = ScriptStatementParser.parseExpression(
                    segment.content(), segLine, segCol, this.eventTrigger, this.symbolTable
            );
            parts.add(expr);
        }
        return new ScriptExpression.InterpolatedStringExpression(parts);
    }

    private ScriptExpression parseArrayLiteral() throws HnsParseException {
        advance(); // consume '['
        List<ScriptExpression> elements = new ArrayList<>();
        while (pos < length) {
            skipWhitespaceAndComments();
            if (pos >= length) {
                throw error(ErrorCodeEnum.UNCLOSED_ARRAY, "Unclosed '[' in array literal; expected ']'");
            }
            if (peek() == ']') {
                advance(); // consume ']'
                return new ScriptExpression.ArrayExpression(elements);
            }
            elements.add(parseExpression());
            skipWhitespaceAndComments();
            if (pos < length && (peek() == ',' || peek() == ';')) {
                advance();
            }
        }
        throw error(ErrorCodeEnum.UNCLOSED_ARRAY, "Unclosed '[' in array literal; expected ']'");
    }

    private ScriptExpression parseObjectLiteral() throws HnsParseException {
        advance(); // consume '{'
        Map<String, ScriptExpression> entries = parseObjectBlockEntries("block literal");
        advance(); // consume '}'
        return new ScriptExpression.ObjectExpression(entries);
    }

    private Map<String, ScriptExpression> parseObjectBlockEntries(String contextLabel) throws HnsParseException {
        Map<String, ScriptExpression> entries = new LinkedHashMap<>();
        while (pos < length) {
            skipWhitespaceAndComments();
            if (pos >= length) {
                throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in " + contextLabel + "; expected '}'");
            }
            if (peek() == '}') {
                return entries;
            }

            String paramKey = readIdentifier();
            skipWhitespaceAndComments();

            if (pos < length && peek() == '{') {
                entries.put(paramKey, parseObjectLiteral());
            } else if (pos < length && (peek() == '=' || peek() == ':')) {
                advance(); // consume '=' or ':'
                skipWhitespaceAndComments();
                String prevKey = this.currentObjectParamKey;
                this.currentObjectParamKey = paramKey;
                try {
                    entries.put(paramKey, parseExpression());
                } finally {
                    this.currentObjectParamKey = prevKey;
                }
            } else {
                throw error(ErrorCodeEnum.EXPECTED_ASSIGNMENT_OR_BLOCK, "Expected '=' or '{' after parameter key '" + paramKey + "'");
            }

            skipWhitespaceAndComments();
            if (pos < length && (peek() == ';' || peek() == ',')) {
                advance();
            }
        }
        throw error(ErrorCodeEnum.UNCLOSED_BRACE, "Unclosed '{' in " + contextLabel + "; expected '}'");
    }

    private double readNumberLiteral() {
        StringBuilder sb = new StringBuilder();
        if (peek() == '-') {
            sb.append(advance());
        }
        while (pos < length && (Character.isDigit(peek()) || peek() == '.')) {
            sb.append(advance());
        }
        try {
            return Double.parseDouble(sb.toString());
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private String readQuotedString() throws HnsParseException {
        HnsStringHelper.QuotedStringResult result = HnsStringHelper.readQuotedString(this.input, this.pos, this.line, this.col);
        this.pos = result.nextPos();
        this.line = result.nextLine();
        this.col = result.nextCol();
        return result.value();
    }

    private String readIdentifier() throws HnsParseException {
        skipWhitespaceAndComments();
        int startLine = line;
        int startCol = col;

        if (peek() == '"' || peek() == '\'') {
            return readQuotedString();
        }

        StringBuilder sb = new StringBuilder();

        while (pos < length) {
            char c = peek();
            if (Character.isLetterOrDigit(c) || c == '_' || c == ':' || c == '.') {
                sb.append(advance());
            } else {
                break;
            }
        }

        String result = sb.toString();
        if (result.isEmpty()) {
            throw error(ErrorCodeEnum.INVALID_IDENTIFIER, "Expected identifier but found '" + peek() + "'", startLine, startCol);
        }
        return result;
    }

    private void skipWhitespaceAndComments() throws HnsParseException {
        while (pos < length) {
            char c = peek();
            if (Character.isWhitespace(c) || (this.consumeCommasInWhitespace && c == ',')) {
                advance();
            } else if (c == '#') {
                while (pos < length && peek() != '\n') advance();
            } else if (c == '/' && peek(1) == '/') {
                while (pos < length && peek() != '\n') advance();
            } else if (c == '/' && peek(1) == '*') {
                advance(2);
                while (pos < length) {
                    if (peek() == '*' && peek(1) == '/') {
                        advance(2);
                        break;
                    }
                    advance();
                }
            } else {
                break;
            }
        }
    }

    private void skipHorizontalWhitespace() {
        while (pos < length) {
            char c = peek();
            if (c == ' ' || c == '\t' || c == '\f') {
                advance();
            } else if (c == '/' && peek(1) == '*') {
                int close = input.indexOf("*/", pos + 2);
                int nl = input.indexOf('\n', pos + 2);
                if (close != -1 && (nl == -1 || close < nl)) {
                    advance((close + 2) - pos);
                } else {
                    break;
                }
            } else {
                break;
            }
        }
    }

    private boolean isKeyword(String kw) {
        int kwLen = kw.length();
        if (pos + kwLen > length) return false;
        for (int i = 0; i < kwLen; i++) {
            if (input.charAt(pos + i) != kw.charAt(i)) return false;
        }
        if (pos + kwLen < length) {
            char next = input.charAt(pos + kwLen);
            return !Character.isLetterOrDigit(next) && next != '_';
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

    private record QualifiedVariableRef(String scriptId, String varName) {
    }

    @Nullable
    private static QualifiedVariableRef trySplitQualifiedVariable(String identifier) {
        if (identifier == null) {
            return null;
        }
        int dotIdx = identifier.indexOf('.');
        if (dotIdx <= 0 || dotIdx >= identifier.length() - 1) {
            return null;
        }
        if (identifier.indexOf('.', dotIdx + 1) >= 0) {
            return null;
        }
        String scriptId = identifier.substring(0, dotIdx);
        String varName = identifier.substring(dotIdx + 1);
        if ("event".equalsIgnoreCase(scriptId) || varName.contains(":")) {
            return null;
        }
        return new QualifiedVariableRef(scriptId, varName);
    }

    private QualifiedVariableRef requireWritableQualifiedVariable(String identifier) throws HnsParseException {
        QualifiedVariableRef ref = trySplitQualifiedVariable(identifier);
        if (ref == null) {
            throw error(ErrorCodeEnum.INVALID_IDENTIFIER, "Cannot assign to invalid dotted identifier '" + identifier + "'");
        }
        if (ScriptLibraryLoader.INSTANCE.getLibrary(ref.scriptId()) != null) {
            throw error(ErrorCodeEnum.INVALID_LIBRARY_CALL, "Cannot assign to library '" + ref.scriptId() + "'");
        }
        return ref;
    }

    private void validateWritableIdentifier(String identifier) throws HnsParseException {
        if ("event".equals(identifier) || identifier.startsWith(EVENT_NAMESPACE_PREFIX)) {
            throw error(ErrorCodeEnum.RESERVED_IDENTIFIER, "Cannot assign to reserved read-only event namespace '" + identifier + "'");
        }
    }

    private String parseAndValidateEventParameterName(String ident) throws HnsParseException {
        if ("event".equals(ident) || EVENT_NAMESPACE_PREFIX.equals(ident)) {
            throw error(ErrorCodeEnum.INVALID_IDENTIFIER, "Expected parameter name after 'event.' (e.g., 'event.isMelee')");
        }
        String paramName = ident.substring(EVENT_NAMESPACE_PREFIX.length());
        if (paramName.isEmpty() || paramName.contains(".")) {
            throw error(ErrorCodeEnum.INVALID_IDENTIFIER, "Invalid event parameter reference '" + ident + "'");
        }
        if (this.eventTrigger != null
                && !"subject".equals(paramName)
                && !this.eventTrigger.domain().hasParameter(this.eventTrigger.phase(), paramName)) {
            throw error(ErrorCodeEnum.INVALID_IDENTIFIER, "Unknown event parameter '" + ident + "' for event '" + formatEventName()
                    + "'. Available parameters: " + this.eventTrigger.domain().getParameters(this.eventTrigger.phase()).keySet());
        }
        return paramName;
    }

    private String normalizeAndValidateTargetParam(String rawTargetParam) throws HnsParseException {
        String normalized = rawTargetParam;
        if ("event".equals(rawTargetParam) || EVENT_NAMESPACE_PREFIX.equals(rawTargetParam)) {
            throw error(ErrorCodeEnum.INVALID_AT_SCOPE, "Expected target parameter name after 'event.' in 'at' block");
        }
        if (rawTargetParam.startsWith(EVENT_NAMESPACE_PREFIX)) {
            normalized = rawTargetParam.substring(EVENT_NAMESPACE_PREFIX.length());
            if (normalized.isEmpty() || normalized.contains(".")) {
                throw error(ErrorCodeEnum.INVALID_AT_SCOPE, "Invalid target parameter reference '" + rawTargetParam + "' in 'at' block");
            }
        }
        if (this.eventTrigger != null
                && !"self".equalsIgnoreCase(normalized)
                && !"subject".equalsIgnoreCase(normalized)) {
            EventParameterSpec spec = this.eventTrigger.domain().getParameters(this.eventTrigger.phase()).get(normalized);
            if (spec == null) {
                throw error(ErrorCodeEnum.INVALID_AT_SCOPE, "Unknown target '" + rawTargetParam + "' for event '" + formatEventName()
                        + "'. Available parameters: " + this.eventTrigger.domain().getParameters(this.eventTrigger.phase()).keySet());
            }
            if (!spec.entityTarget()) {
                throw error(ErrorCodeEnum.INVALID_AT_SCOPE, "Event parameter '" + rawTargetParam + "' on '" + formatEventName()
                        + "' is not an entity target (" + spec.type().getSimpleName() + ")");
            }
        }
        return normalized;
    }

    private String formatEventName() {
        if (this.eventTrigger == null) {
            return "unknown";
        }
        return this.eventTrigger.domain().getName() + "." + this.eventTrigger.phase().name();
    }

    private HnsParseException error(String message) {
        return error(ErrorCodeEnum.GENERAL_SYNTAX_ERROR, message, this.line, this.col);
    }

    private HnsParseException error(ErrorCodeEnum errorCode, String message) {
        return error(errorCode, message, this.line, this.col);
    }

    private HnsParseException error(ErrorCodeEnum errorCode, String message, int errLine, int errCol) {
        return new HnsParseException(message, errorCode, null, errLine, errCol);
    }
}

