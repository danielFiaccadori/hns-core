package net.dndats.hackersandslashers.client.effects;

import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * Holder class for custom Core Shaders used in client-side visual effects.
 */
@OnlyIn(Dist.CLIENT)
public class ModShaders {

    private static ShaderInstance trailDistortionShader;
    private static ShaderInstance trailCoreGlowShader;

    public static void setTrailDistortionShader(ShaderInstance shader) {
        trailDistortionShader = shader;
    }

    @Nullable
    public static ShaderInstance getTrailDistortionShader() {
        return trailDistortionShader;
    }

    public static void setTrailCoreGlowShader(ShaderInstance shader) {
        trailCoreGlowShader = shader;
    }

    @Nullable
    public static ShaderInstance getTrailCoreGlowShader() {
        return trailCoreGlowShader;
    }
}
