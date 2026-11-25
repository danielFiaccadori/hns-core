package net.dndats.hnscript;

import net.dndats.hnscript.api.annotations.HnsParam;
import net.dndats.hnscript.utils.helper.HnsTypeCoercionHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Unit tests for {@link HnsTypeCoercionHelper} parameter coercion and {@link HnsParam} default resolution.
 */
public class HnsTypeCoercionHelperTest {

    @SuppressWarnings("unused")
    private static void sampleMethod(
            @HnsParam(value = "angle", defaultDouble = 130.0) double angle,
            @HnsParam(value = "ticks", defaultInt = 40) int ticks,
            @HnsParam(value = "flag", defaultBoolean = true) boolean flag,
            @HnsParam(value = "hand", defaultString = "MAIN") String hand,
            @HnsParam(value = "effect", defaultString = "minecraft:slowness") ResourceLocation effect
    ) {
    }

    @Test
    public void testDefaultsAndCoercions() throws Exception {
        Method m = HnsTypeCoercionHelperTest.class.getDeclaredMethod(
                "sampleMethod", double.class, int.class, boolean.class, String.class, ResourceLocation.class
        );
        var params = m.getParameters();

        Assertions.assertEquals(130.0, (Double) HnsTypeCoercionHelper.coerce(null, double.class, params[0].getAnnotation(HnsParam.class)), 0.001);
        Assertions.assertEquals(40, HnsTypeCoercionHelper.coerce(null, int.class, params[1].getAnnotation(HnsParam.class)));
        Assertions.assertEquals(true, HnsTypeCoercionHelper.coerce(null, boolean.class, params[2].getAnnotation(HnsParam.class)));
        Assertions.assertEquals("MAIN", HnsTypeCoercionHelper.coerce(null, String.class, params[3].getAnnotation(HnsParam.class)));
        Assertions.assertEquals(ResourceLocation.parse("minecraft:slowness"),
                HnsTypeCoercionHelper.coerce(null, ResourceLocation.class, params[4].getAnnotation(HnsParam.class)));

        // Runtime type coercions
        Assertions.assertEquals(90.5, (Double) HnsTypeCoercionHelper.coerce("90.5", double.class, null), 0.001);
        Assertions.assertEquals(5, HnsTypeCoercionHelper.coerce(4.6, int.class, null));
        Assertions.assertEquals(true, HnsTypeCoercionHelper.coerce(1.0, boolean.class, null));
        Assertions.assertEquals(false, HnsTypeCoercionHelper.coerce(0.0, boolean.class, null));
        Assertions.assertEquals(new Vec3(1.0, 2.0, 3.0), HnsTypeCoercionHelper.coerce(List.of(1.0, 2, 3.0), Vec3.class, null));
    }
}
