package net.dndats.hackersandslashers;

import net.dndats.hackersandslashers.utils.FancyLogger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
        Assertions.assertTrue(formattedBox.contains("[!] HACKERS 'N SLASHERS - COMBAT EXCEPTION"), "Box must contain title");
        Assertions.assertTrue(formattedBox.contains("ComboManager -> handleFinisher"), "Box must contain method context");
        Assertions.assertTrue(formattedBox.contains("ComboManager.java:188"), "Box must contain source code location");
        Assertions.assertTrue(formattedBox.contains("NullPointerException"), "Box must contain error type");
        Assertions.assertTrue(formattedBox.contains("TEST_ID"), "Box must contain error ID");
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
}
