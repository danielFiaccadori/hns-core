package net.dndats.hackersandslashers.scripting.ast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Encapsulates an executable block of statements bound to a combat event trigger.
 */
public class ScriptEventBlock {

    private final List<ScriptStatement> statements;

    public ScriptEventBlock() {
        this(new ArrayList<>());
    }

    public ScriptEventBlock(List<ScriptStatement> statements) {
        this.statements = statements != null ? statements : new ArrayList<>();
    }

    /**
     * Adds an executable statement to this event block.
     *
     * @param statement The statement to append.
     */
    public void addStatement(ScriptStatement statement) {
        if (statement != null) {
            this.statements.add(statement);
        }
    }

    /**
     * Retrieves an unmodifiable view of all statements.
     *
     * @return List of statements.
     */
    public List<ScriptStatement> getStatements() {
        return Collections.unmodifiableList(this.statements);
    }

    /**
     * Checks if this block contains any statements.
     *
     * @return True if no statements are registered.
     */
    public boolean isEmpty() {
        return this.statements.isEmpty();
    }

    /**
     * Executes all statements in order against the provided context, honoring early {@code return}
     * statements and flushing cached persistent {@code ItemStack} variable updates cleanly.
     *
     * @param context Active script execution context.
     */
    public void execute(ScriptExecutionContext context) {
        if (context == null) {
            return;
        }
        try {
            for (ScriptStatement statement : this.statements) {
                if (context.isReturned()) {
                    break;
                }
                statement.execute(context);
            }
        } finally {
            context.flushPersistentVariables();
        }
    }
}

