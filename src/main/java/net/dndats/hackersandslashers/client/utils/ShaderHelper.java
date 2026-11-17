package net.dndats.hackersandslashers.client.utils;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Utility helper for shader mod integrations (Iris, Oculus, etc.).
 * <p>
 * Detects active shader rendering passes, such as the shadow map pass,
 * allowing animation layers, camera modifiers, and weapon transforms
 * to seamlessly fall back to third-person poses when rendering player shadows.
 */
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

    /**
     * Checks if a shader pack is currently rendering its shadow map pass.
     *
     * @return true if currently within a shader shadow pass, false otherwise.
     */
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

    /**
     * Checks whether an external shader pack (Iris / Oculus) is currently active.
     *
     * @return true if a shader pack is active, false otherwise.
     */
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
