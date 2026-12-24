package net.dndats.hackersandslashers.client.utils;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

public final class ShaderHelper {

    private static final MethodHandle IS_RENDERING_SHADOW_PASS;
    private static final MethodHandle IS_SHADER_PACK_IN_USE;
    private static final Object IRIS_INSTANCE;

    static {
        MethodHandle shadowHandle = null;
        MethodHandle packHandle = null;
        Object instance = null;
        try {
            Class<?> irisApiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object api = irisApiClass.getMethod("getInstance").invoke(null);
            if (api != null) {
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                shadowHandle = lookup.findVirtual(irisApiClass, "isRenderingShadowPass", MethodType.methodType(boolean.class));
                packHandle = lookup.findVirtual(irisApiClass, "isShaderPackInUse", MethodType.methodType(boolean.class));
                instance = api;
            }
        } catch (Throwable ignored) {
            // Iris / Oculus is not present on the classpath
        }
        IS_RENDERING_SHADOW_PASS = shadowHandle;
        IS_SHADER_PACK_IN_USE = packHandle;
        IRIS_INSTANCE = instance;
    }

    private ShaderHelper() {}

    public static boolean isShadowPass() {
        if (IS_RENDERING_SHADOW_PASS != null && IRIS_INSTANCE != null) {
            try {
                return (boolean) IS_RENDERING_SHADOW_PASS.invoke(IRIS_INSTANCE);
            } catch (Throwable ignored) {
                return false;
            }
        }
        return false;
    }

    public static boolean isShaderPackInUse() {
        if (IS_SHADER_PACK_IN_USE != null && IRIS_INSTANCE != null) {
            try {
                return (boolean) IS_SHADER_PACK_IN_USE.invoke(IRIS_INSTANCE);
            } catch (Throwable ignored) {
                return false;
            }
        }
        return false;
    }
}
