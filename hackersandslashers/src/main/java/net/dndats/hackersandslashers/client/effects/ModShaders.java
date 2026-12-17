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
    private static ShaderInstance vfxDynamicShader;

    public static void setTrailDistortionShader(ShaderInstance shader) {
        trailDistortionShader = shader;
    }

    @Nullable
    public static ShaderInstance getTrailDistortionShader() {
        return trailDistortionShader;
    }

    public static void setVfxDynamicShader(ShaderInstance shader) {
        vfxDynamicShader = shader;
    }

    @Nullable
    public static ShaderInstance getVfxDynamicShader() {
        return vfxDynamicShader;
    }

    private static ShaderInstance shockwaveDistortionShader;

    public static void setShockwaveDistortionShader(ShaderInstance shader) {
        shockwaveDistortionShader = shader;
    }

    @Nullable
    public static ShaderInstance getShockwaveDistortionShader() {
        return shockwaveDistortionShader;
    }



    private static ShaderInstance critGlowShader;

    public static void setCritGlowShader(ShaderInstance shader) {
        critGlowShader = shader;
    }

    @Nullable
    public static ShaderInstance getCritGlowShader() {
        return critGlowShader;
    }

    private static ShaderInstance afterimageGlowShader;

    public static void setAfterimageGlowShader(ShaderInstance shader) {
        afterimageGlowShader = shader;
    }

    @Nullable
    public static ShaderInstance getAfterimageGlowShader() {
        return afterimageGlowShader;
    }

    private static ShaderInstance hitstopMotionBlurShader;
    private static ShaderInstance inspectionSmokeShader;
    private static ShaderInstance inspectionFloorShader;
    private static ShaderInstance inspectionSlotShader;

    public static void setHitstopMotionBlurShader(ShaderInstance shader) {
        hitstopMotionBlurShader = shader;
    }

    @Nullable
    public static ShaderInstance getHitstopMotionBlurShader() {
        return hitstopMotionBlurShader;
    }

    public static void setInspectionSmokeShader(ShaderInstance shader) {
        inspectionSmokeShader = shader;
    }

    @Nullable
    public static ShaderInstance getInspectionSmokeShader() {
        return inspectionSmokeShader;
    }

    public static void setInspectionFloorShader(ShaderInstance shader) {
        inspectionFloorShader = shader;
    }

    @Nullable
    public static ShaderInstance getInspectionFloorShader() {
        return inspectionFloorShader;
    }

    public static void setInspectionSlotShader(ShaderInstance shader) {
        inspectionSlotShader = shader;
    }

    @Nullable
    public static ShaderInstance getInspectionSlotShader() {
        return inspectionSlotShader;
    }
}
