package net.dndats.hnscript.scripting.ast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ScriptEventBlock {

    private final List<ScriptStatement> statements;

    public ScriptEventBlock() {
        this(new ArrayList<>());
    }

    public ScriptEventBlock(List<ScriptStatement> statements) {
        this.statements = statements != null ? statements : new ArrayList<>();
    }

    public void addStatement(ScriptStatement statement) {
        if (statement != null) {
            this.statements.add(statement);
        }
    }

    public List<ScriptStatement> getStatements() {
        return Collections.unmodifiableList(this.statements);
    }

    public boolean isEmpty() {
        return this.statements.isEmpty();
    }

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

