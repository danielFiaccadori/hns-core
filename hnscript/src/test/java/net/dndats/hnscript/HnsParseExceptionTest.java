package net.dndats.hnscript;

import net.dndats.hnscript.exception.ErrorCodeEnum;
import net.dndats.hnscript.exception.HnsParseException;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ScriptStatementParser;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.helper.HnsStringHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Verifies structured {@link ErrorCodeEnum}, source identifier, and line/column metadata
 * surfaced through {@link HnsParseException} across parser, statement parser, string helper, and interpreter.
 */
public class HnsParseExceptionTest {

    @Test
    @DisplayName("HnsExtensionParser attaches sourceName and structural ErrorCodeEnum codes")
    public void testStructuralParseErrorCodes() {
        HnsParseException emptyEx = Assertions.assertThrows(HnsParseException.class,
                () -> HnsExtensionParser.parseScript("   ", "test:empty.hns"));
        Assertions.assertEquals(ErrorCodeEnum.EMPTY_SCRIPT, emptyEx.getErrorCode());
        Assertions.assertEquals("test:empty.hns", emptyEx.getSourceName());
        Assertions.assertEquals(1, emptyEx.getLine());
        Assertions.assertEquals(1, emptyEx.getColumn());

        HnsParseException unknownRootEx = Assertions.assertThrows(HnsParseException.class,
                () -> HnsExtensionParser.parseScript("unknown_block { id = \"a:b\" }", "test:bad_root.hns"));
        Assertions.assertEquals(ErrorCodeEnum.UNKNOWN_ROOT_TYPE, unknownRootEx.getErrorCode());
        Assertions.assertEquals("test:bad_root.hns", unknownRootEx.getSourceName());

        HnsParseException unclosedBraceEx = Assertions.assertThrows(HnsParseException.class,
                () -> HnsExtensionParser.parseScript("event_emitter {\n  id = \"a:b\"\n", "test:unclosed.hns"));
        Assertions.assertEquals(ErrorCodeEnum.UNCLOSED_BRACE, unclosedBraceEx.getErrorCode());
        Assertions.assertEquals("test:unclosed.hns", unclosedBraceEx.getSourceName());
        Assertions.assertTrue(unclosedBraceEx.getMessage().contains("[HNS-107]"));
    }

    @Test
    @DisplayName("ScriptStatementParser propagates specific ErrorCodeEnum codes through HnsExtensionParser")
    public void testStatementAndScopingErrorCodes() {
        HnsParseException undeclaredEx = Assertions.assertThrows(HnsParseException.class,
                () -> ScriptStatementParser.parseEventBlock("missingVar += 1"));
        Assertions.assertEquals(ErrorCodeEnum.UNDECLARED_VARIABLE, undeclaredEx.getErrorCode());

        HnsParseException srsEx = Assertions.assertThrows(HnsParseException.class,
                () -> ScriptStatementParser.parseEventBlock("repeatWhile true { local var x = 1 }"));
        Assertions.assertEquals(ErrorCodeEnum.MISSING_SRS_STOP_WHEN, srsEx.getErrorCode());

        HnsParseException wrappedEx = Assertions.assertThrows(HnsParseException.class,
                () -> HnsExtensionParser.parseScript("""
                        event_emitter {
                            events {
                                onCustomPing {
                                    undeclaredVar = 42
                                }
                            }
                        }
                        """, "test:nested_error.hns"));
        Assertions.assertEquals(ErrorCodeEnum.UNDECLARED_VARIABLE, wrappedEx.getErrorCode());
        Assertions.assertEquals("test:nested_error.hns", wrappedEx.getSourceName());
    }

    @Test
    @DisplayName("HnsStringHelper emits lexer ErrorCodeEnum codes for strings and interpolations")
    public void testStringAndInterpolationErrorCodes() {
        HnsParseException unclosedStr = Assertions.assertThrows(HnsParseException.class,
                () -> HnsStringHelper.readQuotedString("\"unclosed", 0, 3, 5));
        Assertions.assertEquals(ErrorCodeEnum.UNCLOSED_STRING, unclosedStr.getErrorCode());
        Assertions.assertEquals(3, unclosedStr.getLine());
        Assertions.assertEquals(5, unclosedStr.getColumn());

        HnsParseException emptyInterp = Assertions.assertThrows(HnsParseException.class,
                () -> HnsStringHelper.splitInterpolation("hello ${  } world"));
        Assertions.assertEquals(ErrorCodeEnum.EMPTY_INTERPOLATION, emptyInterp.getErrorCode());
    }

    @Test
    @DisplayName("HnsExtensionInterpreter forwards HNS error codes and suggestions to FancyLogger")
    public void testInterpreterReportsStructuredErrorCode() {
        FancyLogger.flushDatapackDiagnostics(null);
        try {
            Assertions.assertNull(HnsExtensionInterpreter.interpretScript(
                    "bogus_root { id = \"a:b\" }", "test:interpreter_err.hns"));
            FancyLogger.flushDatapackDiagnostics(null);
            Assertions.assertTrue(
                    FancyLogger.getLastReportedIssues().stream()
                            .anyMatch(err -> "HNS-103".equals(err.category())
                                    && "test:interpreter_err.hns".equals(err.fileId())
                                    && err.suggestion() != null),
                    "Expected HNS-103 error code recorded in FancyLogger"
            );
        } finally {
            FancyLogger.flushDatapackDiagnostics(null);
        }
    }
}
