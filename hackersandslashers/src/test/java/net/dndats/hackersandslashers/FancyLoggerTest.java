package net.dndats.hackersandslashers;

import net.dndats.hnscript.utils.FancyLogger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

public class FancyLoggerTest {

    @Test
    @DisplayName("Test FancyLogger console box formatting with swords icon and witty comments")
    public void testConsoleBoxFormatting() {
        NullPointerException exception = new NullPointerException("Preset definition is missing for weapon: netherite_sword");

        // Generate a fake stack trace originating from net.dndats.hackersandslashers
        StackTraceElement[] fakeStackTrace = new StackTraceElement[]{
                new StackTraceElement(
                        "net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager",
                        "handleFinisher",
                        "ComboManager.java",
                        188
                )
        };
        exception.setStackTrace(fakeStackTrace);

        StackTraceElement relevantTrace = FancyLogger.findRelevantStackTrace(exception);
        String formattedBox = FancyLogger.formatConsoleBox(exception, (String) null, relevantTrace, "TEST_ID");

        // Print directly to console so we can see the exact output during gradle test execution
        System.out.println(formattedBox);

        // Verify required visual and diagnostic components
        Assertions.assertTrue(formattedBox.contains("(!) HNSCRIPT - EXCEPTION"), "Box must contain HnScript title");
        Assertions.assertTrue(formattedBox.contains("ComboManager -> handleFinisher"), "Box must contain method context");
        Assertions.assertTrue(formattedBox.contains("ComboManager.java:188"), "Box must contain source code location");
        Assertions.assertTrue(formattedBox.contains("NullPointerException"), "Box must contain error type");
        Assertions.assertTrue(formattedBox.contains("TEST_ID"), "Box must contain error ID");

        String customBrandBox = FancyLogger.formatConsoleBox(exception, (String) null, relevantTrace, "TEST_ID", "HACKERS 'N SLASHERS");
        Assertions.assertTrue(customBrandBox.contains("(!) HACKERS 'N SLASHERS - EXCEPTION"), "Overload must support custom mod branding");
    }

    @Test
    @DisplayName("Verify that random witty comments are non-null and not empty")
    public void testRandomWittyComments() {
        for (int i = 0; i < 20; i++) {
            String comment = FancyLogger.getRandomWittyComment();
            Assertions.assertNotNull(comment);
            Assertions.assertFalse(comment.isBlank());
        }
    }

    @Test
    @DisplayName("Verify datapack diagnostics report box formatting")
    public void testDatapackReportBox() {
        FancyLogger.DatapackIssue errorIssue = new FancyLogger.DatapackIssue(
                FancyLogger.IssueSeverity.ERROR,
                "PRESET",
                "irons_spellbooks:presets/pyrium_staff",
                "Referenced move does not exist: staff_attack_1",
                "Ensure move definition exists in data/irons_spellbooks/moves/"
        );
        FancyLogger.DatapackIssue warnIssue = new FancyLogger.DatapackIssue(
                FancyLogger.IssueSeverity.WARN,
                "MOVE",
                "hackersandslashers:moves/broken_swing",
                "Missing animation property",
                "Specify a valid animation ID"
        );

        String reportBox = FancyLogger.formatDatapackReportBox(List.of(errorIssue, warnIssue));
        System.out.println(reportBox);

        Assertions.assertTrue(reportBox.contains("(!) HNSCRIPT - DATAPACK DIAGNOSTICS"));
        Assertions.assertTrue(reportBox.contains("[ERROR] [PRESET] irons_spellbooks:presets/pyrium_staff"));
        Assertions.assertTrue(reportBox.contains("Referenced move does not exist: staff_attack_1"));
        Assertions.assertTrue(reportBox.contains("[WARN] [MOVE] hackersandslashers:moves/broken_swing"));
        Assertions.assertTrue(reportBox.contains("Suggestion: Specify a valid animation ID"));
    }
}
