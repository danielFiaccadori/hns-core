package net.dndats.hnscript;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Smoke test ensuring the standalone {@code :hnscript} subproject compiles and executes JUnit tests cleanly.
 */
public class HnScriptModSmokeTest {

    @Test
    public void testModIdConstant() {
        Assertions.assertEquals("hnscript", HnScriptMod.MODID);
    }
}
