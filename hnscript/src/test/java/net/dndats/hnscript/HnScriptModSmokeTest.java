package net.dndats.hnscript;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class HnScriptModSmokeTest {

    @Test
    public void testModIdConstant() {
        Assertions.assertEquals("hnscript", HnScriptMod.MODID);
    }
}
