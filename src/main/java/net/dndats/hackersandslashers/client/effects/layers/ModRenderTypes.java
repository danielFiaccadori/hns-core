package net.dndats.hackersandslashers.client.effects.layers;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.ModShaders;
import net.dndats.hackersandslashers.client.utils.DistortionFrameBufferHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import net.minecraft.Util;
import java.util.List;
import java.util.function.Function;

public class ModRenderTypes extends RenderType {

    public ModRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean affectsCrumbling, boolean sortOnUpload, Runnable setupState, Runnable clearState) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
    }

    public static final RenderStateShard.TransparencyStateShard PREMULTIPLIED_TRANSPARENCY = new RenderStateShard.TransparencyStateShard(
            "premultiplied_transparency",
            () -> {
                RenderSystem.enableBlend();
                RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            },
            () -> {
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            }
    );

    private static final Function<ResourceLocation, RenderType> TRAIL_RENDER_TYPE_TRANSLUCENT = Util.memoize((texture) -> 
            RenderType.create(
                    "weapon_trail_translucent_" + texture.getPath().replace('/', '_').replace('.', '_'),
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    256,
                    false,
                    true,
                    RenderType.CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_CULL_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(texture, true, false))
                            .setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY)
                            .setDepthTestState(RenderType.LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(RenderType.COLOR_WRITE)
                            .setCullState(RenderType.NO_CULL)
                            .setLightmapState(RenderType.LIGHTMAP)
                            .setOverlayState(RenderType.OVERLAY)
                            .createCompositeState(false)
            )
    );

    private static final Function<ResourceLocation, RenderType> TRAIL_RENDER_TYPE_ADDITIVE = Util.memoize((texture) -> 
            RenderType.create(
                    "weapon_trail_additive_" + texture.getPath().replace('/', '_').replace('.', '_'),
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    256,
                    false,
                    true,
                    RenderType.CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_CULL_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(texture, true, false))
                            .setTransparencyState(RenderType.LIGHTNING_TRANSPARENCY)
                            .setDepthTestState(RenderType.LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(RenderType.COLOR_WRITE)
                            .setCullState(RenderType.NO_CULL)
                            .setLightmapState(RenderType.LIGHTMAP)
                            .setOverlayState(RenderType.OVERLAY)
                            .createCompositeState(false)
            )
    );

    private static final Function<ResourceLocation, RenderType> TRAIL_RENDER_TYPE_CORE_GLOW = Util.memoize((texture) ->
            RenderType.create(
                    "weapon_trail_core_glow_" + texture.getPath().replace('/', '_').replace('.', '_'),
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    256,
                    false,
                    true,
                    RenderType.CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(ModShaders::getTrailCoreGlowShader))
                            .setTextureState(new RenderStateShard.TextureStateShard(texture, true, false))
                            .setTransparencyState(PREMULTIPLIED_TRANSPARENCY)
                            .setDepthTestState(RenderType.LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(RenderType.COLOR_WRITE)
                            .setCullState(RenderType.NO_CULL)
                            .setLightmapState(RenderType.LIGHTMAP)
                            .setOverlayState(RenderType.OVERLAY)
                            .createCompositeState(false)
            )
    );

    private static final Function<ResourceLocation, RenderType> AFTERIMAGE_RENDER_TYPE_GLOW = Util.memoize((texture) ->
            RenderType.create(
                    "afterimage_glow_" + texture.getPath().replace('/', '_').replace('.', '_'),
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    256,
                    false,
                    true,
                    RenderType.CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(ModShaders::getAfterimageGlowShader))
                            .setTextureState(new RenderStateShard.TextureStateShard(texture, true, false))
                            .setTransparencyState(PREMULTIPLIED_TRANSPARENCY)
                            .setDepthTestState(RenderType.LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(RenderType.COLOR_WRITE)
                            .setCullState(RenderType.NO_CULL)
                            .setLightmapState(RenderType.LIGHTMAP)
                            .setOverlayState(RenderType.OVERLAY)
                            .createCompositeState(false)
            )
    );

    public static RenderType getAfterimageGlow(ResourceLocation texture) {
        if (ModShaders.getAfterimageGlowShader() != null) {
            return AFTERIMAGE_RENDER_TYPE_GLOW.apply(texture);
        }
        return RenderType.entityTranslucent(texture);
    }

    private static final Function<ResourceLocation, RenderType> GHOST_RENDER_TYPE_TRANSLUCENT = Util.memoize((texture) ->
            RenderType.create(
                    "ghost_translucent_" + texture.getPath().replace('/', '_').replace('.', '_'),
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    256,
                    false,
                    true,
                    RenderType.CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_CULL_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(texture, true, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setDepthTestState(RenderType.LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(RenderType.COLOR_WRITE)
                            .setCullState(RenderType.NO_CULL)
                            .setLightmapState(RenderType.LIGHTMAP)
                            .setOverlayState(RenderType.OVERLAY)
                            .createCompositeState(false)
            )
    );

    /**
     * Retrieves the translucent render type for high-speed combat flurry ghosts.
     * Preserves genuine player skin and armor colors while allowing dynamic alpha fading.
     *
     * @param texture The skin or armor texture location.
     * @return The translucent render type.
     */
    public static RenderType getGhostTranslucent(ResourceLocation texture) {
        return GHOST_RENDER_TYPE_TRANSLUCENT.apply(texture);
    }

    public record DistortionKey(ResourceLocation texture, String blendMode, String distortionType, float intensity, float opacity) {
        public DistortionKey(ResourceLocation texture, float opacity) {
            this(texture, "translucent", "haze", 1.0f, opacity);
        }
    }

    private static final Function<DistortionKey, RenderType> TRAIL_RENDER_TYPE_DISTORTION = Util.memoize((key) ->
            RenderType.create(
                    "weapon_trail_distortion_" + key.texture().getPath().replace('/', '_').replace('.', '_')
                            + "_" + key.distortionType()
                            + "_" + (int)(key.intensity() * 100)
                            + "_" + key.blendMode()
                            + "_" + (int)(key.opacity() * 100),
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    256,
                    false,
                    true,
                    RenderType.CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(ModShaders::getTrailDistortionShader))
                            .setTextureState(new RenderStateShard.TextureStateShard(key.texture(), true, false))
                            .setTexturingState(new RenderStateShard.TexturingStateShard(
                                    "distortion_screen_texture",
                                    () -> {
                                        RenderSystem.setShaderTexture(1, DistortionFrameBufferHelper.getCapturedTextureId());
                                        RenderSystem.setShaderTexture(2, DistortionFrameBufferHelper.getCapturedDepthTextureId());
                                        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, key.opacity());
                                        var shader = ModShaders.getTrailDistortionShader();
                                        if (shader != null) {
                                            if (shader.SCREEN_SIZE != null) {
                                                var window = Minecraft.getInstance().getWindow();
                                                shader.SCREEN_SIZE.set((float)window.getWidth(), (float)window.getHeight());
                                            }
                                            var cfgUniform = shader.safeGetUniform("DistortionConfig");
                                            if (cfgUniform != null) {
                                                cfgUniform.set(
                                                        toDistortionTypeVal(key.distortionType()),
                                                        key.intensity(),
                                                        toBlendModeVal(key.blendMode()),
                                                        0.0f
                                                );
                                            }
                                        }
                                    },
                                    () -> {
                                        RenderSystem.setShaderTexture(1, 0);
                                        RenderSystem.setShaderTexture(2, 0);
                                        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
                                    }
                            ))
                            .setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY)
                            .setDepthTestState(RenderType.LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(RenderType.COLOR_WRITE)
                            .setCullState(RenderType.NO_CULL)
                            .setLightmapState(RenderType.LIGHTMAP)
                            .setOverlayState(RenderType.OVERLAY)
                            .createCompositeState(false)
            )
    );

    public static final Function<DistortionKey, RenderType> SHOCKWAVE_RENDER_TYPE_DISTORTION = Util.memoize((key) ->
            RenderType.create(
                    "shockwave_distortion_" + (int)(key.opacity() * 100),
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    256,
                    false,
                    true,
                    RenderType.CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(ModShaders::getShockwaveDistortionShader))
                            .setTextureState(new RenderStateShard.TextureStateShard(key.texture(), true, false))
                            .setTexturingState(new RenderStateShard.TexturingStateShard(
                                    "shockwave_screen_texture",
                                    () -> {
                                        RenderSystem.setShaderTexture(1, DistortionFrameBufferHelper.getCapturedTextureId());
                                        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, key.opacity());
                                        var shader = ModShaders.getShockwaveDistortionShader();
                                        if (shader != null && shader.SCREEN_SIZE != null) {
                                            var window = Minecraft.getInstance().getWindow();
                                            shader.SCREEN_SIZE.set((float)window.getWidth(), (float)window.getHeight());
                                        }
                                    },
                                    () -> {
                                        RenderSystem.setShaderTexture(1, 0);
                                        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
                                    }
                            ))
                            .setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY)
                            .setDepthTestState(RenderType.LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(RenderType.COLOR_WRITE)
                            .setCullState(RenderType.NO_CULL)
                            .setLightmapState(RenderType.LIGHTMAP)
                            .setOverlayState(RenderType.OVERLAY)
                            .createCompositeState(false)
            )
    );

    /**
     * Resolves the render type for ground shockwave optical distortion.
     */
    public static RenderType getShockwaveDistortionRenderType(ResourceLocation texture, float opacity) {
        if (ModShaders.getShockwaveDistortionShader() != null) {
            return SHOCKWAVE_RENDER_TYPE_DISTORTION.apply(new DistortionKey(texture, opacity));
        }
        return TRAIL_RENDER_TYPE_TRANSLUCENT.apply(texture);
    }


    public static final Function<DistortionKey, RenderType> CRIT_RENDER_TYPE_GLOW = Util.memoize((key) ->
            RenderType.create(
                    "crit_glow_" + (int)(key.opacity() * 100),
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    256,
                    false,
                    true,
                    RenderType.CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(ModShaders::getCritGlowShader))
                            .setTextureState(new RenderStateShard.TextureStateShard(key.texture(), true, false))
                            .setTexturingState(new RenderStateShard.TexturingStateShard(
                                    "crit_aberration_setup",
                                    () -> RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, key.opacity()),
                                    () -> RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f)
                            ))
                            .setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY)
                            .setDepthTestState(RenderType.NO_DEPTH_TEST)
                            .setWriteMaskState(RenderType.COLOR_WRITE)
                            .setCullState(RenderType.NO_CULL)
                            .setLightmapState(RenderType.LIGHTMAP)
                            .setOverlayState(RenderType.OVERLAY)
                            .createCompositeState(false)
            )
    );


    /**
     * Resolves the render type for critical hit icon kinetic chromatic aberration.
     */
    public static RenderType getCritAberrationRenderType(ResourceLocation texture, float splitIntensity) {
        return getCritGlowRenderType(texture, splitIntensity);
    }

    /**
     * Resolves the render type for critical hit icon glow / chromatic aberration.
     */
    public static RenderType getCritGlowRenderType(ResourceLocation texture, float opacity) {
        if (ModShaders.getCritGlowShader() != null) {
            return CRIT_RENDER_TYPE_GLOW.apply(new DistortionKey(texture, opacity));
        }
        return RenderType.textSeeThrough(texture);
    }

    /**
     * Checks if a given render type corresponds to a weapon trail distortion effect.
     *
     * @param renderType The render type to check.
     * @return True if the render type is a distortion pass.
     */
    public static boolean isDistortionRenderType(RenderType renderType) {
        return renderType != null && renderType.name.startsWith("weapon_trail_distortion_");
    }

    /**
     * Checks if a blend mode string represents screen-space distortion/refraction.
     *
     * @param blendMode The configured blend mode.
     * @return True if the blend mode requires refraction.
     */
    public static boolean isDistortionBlendMode(String blendMode) {
        return "distortion".equalsIgnoreCase(blendMode) || "refraction".equalsIgnoreCase(blendMode);
    }

    /**
     * Checks if a blend mode string represents a stylized hot-core emissive glow.
     *
     * @param blendMode The configured blend mode.
     * @return True if the blend mode is core_glow or its aliases.
     */
    public static boolean isCoreGlowBlendMode(String blendMode) {
        if (blendMode == null) return false;
        return "core_glow".equalsIgnoreCase(blendMode)
                || "coreglow".equalsIgnoreCase(blendMode)
                || "energy".equalsIgnoreCase(blendMode);
    }

    /**
     * Converts a distortion type name to its corresponding shader uniform float index.
     *
     * @param type The distortion type name ("haze", "blur", "motion_blur").
     * @return 0.0f for haze, 1.0f for blur, 2.0f for motion_blur.
     */
    public static float toDistortionTypeVal(String type) {
        if (type == null) return 0.0f;
        if ("blur".equalsIgnoreCase(type)) return 1.0f;
        if ("motion_blur".equalsIgnoreCase(type) || "motionblur".equalsIgnoreCase(type)) return 2.0f;
        return 0.0f;
    }

    /**
     * Converts a layer blend mode string to its corresponding shader uniform float index.
     *
     * @param blendMode The configured blend mode.
     * @return 0.0f for translucent, 1.0f for additive, 2.0f for core_glow.
     */
    public static float toBlendModeVal(String blendMode) {
        if (blendMode == null) return 0.0f;
        if ("additive".equalsIgnoreCase(blendMode)) return 1.0f;
        if (isCoreGlowBlendMode(blendMode)) return 2.0f;
        return 0.0f;
    }

    /**
     * Returns the dedicated distortion RenderType for the given texture, blend mode, type, intensity, and opacity.
     */
    public static RenderType getDistortionRenderType(ResourceLocation texture, String blendMode, String distortionType, float intensity, float opacity) {
        return TRAIL_RENDER_TYPE_DISTORTION.apply(new DistortionKey(texture, blendMode, distortionType, intensity, opacity));
    }

    /**
     * Returns the dedicated distortion RenderType with default haze refraction settings.
     */
    public static RenderType getDistortionRenderType(ResourceLocation texture, float opacity) {
        return getDistortionRenderType(texture, "translucent", "haze", 1.0f, opacity);
    }

    public static RenderType getTrailRenderType(ResourceLocation texture, String blendMode) {
        return getTrailRenderType(texture, blendMode, 1.0f, null);
    }

    public static RenderType getTrailRenderType(ResourceLocation texture, String blendMode, float opacity) {
        return getTrailRenderType(texture, blendMode, opacity, null);
    }

    public static RenderType getTrailRenderType(ResourceLocation texture, String blendMode, float opacity, TrailLayer.TrailDistortionConfig distortion) {
        if (distortion != null && ModShaders.getTrailDistortionShader() != null) {
            return getDistortionRenderType(texture, blendMode, distortion.getType(), distortion.getIntensity(), opacity);
        }
        if ("additive".equalsIgnoreCase(blendMode)) {
            return TRAIL_RENDER_TYPE_ADDITIVE.apply(texture);
        }
        if (isCoreGlowBlendMode(blendMode)) {
            if (ModShaders.getTrailCoreGlowShader() != null) {
                return TRAIL_RENDER_TYPE_CORE_GLOW.apply(texture);
            }
            return TRAIL_RENDER_TYPE_ADDITIVE.apply(texture);
        }
        if (isDistortionBlendMode(blendMode)) {
            if (ModShaders.getTrailDistortionShader() != null) {
                return getDistortionRenderType(texture, "translucent", "haze", 1.0f, opacity);
            }
        }
        return TRAIL_RENDER_TYPE_TRANSLUCENT.apply(texture);
    }

    /**
     * Resolves the list of render types to use for rendering a trail layer with optional distortion.
     * When blendMode is additive and opacity is at least 1.0, returns both translucent and additive
     * passes to provide an opaque backing with an additive emissive glow.
     *
     * @param texture The texture resource location.
     * @param blendMode The configured blend mode.
     * @param opacity The configured opacity value.
     * @param distortion Optional distortion parameter block.
     * @return List of render types to execute in order.
     */
    public static List<RenderType> getTrailRenderTypes(ResourceLocation texture, String blendMode, float opacity, TrailLayer.TrailDistortionConfig distortion) {
        if (distortion != null && ModShaders.getTrailDistortionShader() != null) {
            return List.of(getDistortionRenderType(texture, blendMode, distortion.getType(), distortion.getIntensity(), opacity));
        }
        if ("additive".equalsIgnoreCase(blendMode)) {
            if (opacity >= 1.0f && !DistortionFrameBufferHelper.isExternalShaderPackActive()) {
                return List.of(
                        TRAIL_RENDER_TYPE_TRANSLUCENT.apply(texture),
                        TRAIL_RENDER_TYPE_ADDITIVE.apply(texture)
                );
            }
            return List.of(TRAIL_RENDER_TYPE_ADDITIVE.apply(texture));
        }
        if (isCoreGlowBlendMode(blendMode)) {
            if (ModShaders.getTrailCoreGlowShader() != null) {
                return List.of(TRAIL_RENDER_TYPE_CORE_GLOW.apply(texture));
            }
            return List.of(TRAIL_RENDER_TYPE_ADDITIVE.apply(texture));
        }
        if (isDistortionBlendMode(blendMode)) {
            if (ModShaders.getTrailDistortionShader() != null) {
                return List.of(getDistortionRenderType(texture, "translucent", "haze", 1.0f, opacity));
            }
        }
        return List.of(TRAIL_RENDER_TYPE_TRANSLUCENT.apply(texture));
    }

    public static List<RenderType> getTrailRenderTypes(ResourceLocation texture, String blendMode, float opacity) {
        return getTrailRenderTypes(texture, blendMode, opacity, null);
    }

    public static final RenderType TRAIL_TRANSLUCENT = getTrailRenderType(TrailSystem.TRAIL_TEXTURE, "translucent");
    public static final ResourceLocation ROLL_SPIKES_TEXTURE = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/roll_spikes.png");
    public static final RenderType ROLL_SPIKES = getTrailRenderType(ROLL_SPIKES_TEXTURE, "translucent");

    public static final RenderType PROJECTILE_TRAIL = RenderType.create(
            "projectile_trail",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            256,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .setLightmapState(NO_LIGHTMAP)
                    .createCompositeState(false)
    );

    public static final RenderType TRAIL_EMISSIVE = RenderType.create(
            "weapon_trail_enchant",
            DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS,
            256,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_CULL_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(TrailSystem.TRAIL_TEXTURE, true, false))
                    .setTransparencyState(RenderType.LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(RenderType.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderType.COLOR_WRITE)
                    .setCullState(RenderType.NO_CULL)
                    .setLightmapState(RenderType.LIGHTMAP)
                    .setOverlayState(RenderType.OVERLAY)
                    .createCompositeState(false)
    );

    private static final Function<ResourceLocation, RenderType> ENTITY_DAMAGE_FLASH = Util.memoize((resourceLocation) ->
            create(
                    "entity_damage_flash_overlay_" + resourceLocation.getPath().replace('/', '_').replace('.', '_'),
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    256,
                    false,
                    true,
                    CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(ModShaders::getAfterimageGlowShader))
                            .setTextureState(new RenderStateShard.TextureStateShard(resourceLocation, false, false))
                            .setCullState(RenderType.NO_CULL)
                            .setLightmapState(RenderType.LIGHTMAP)
                            .setOverlayState(RenderType.OVERLAY)
                            .setLayeringState(RenderType.VIEW_OFFSET_Z_LAYERING)
                            .setWriteMaskState(RenderType.COLOR_WRITE)
                            .setDepthTestState(RenderType.LEQUAL_DEPTH_TEST)
                            .setTransparencyState(PREMULTIPLIED_TRANSPARENCY)
                            .createCompositeState(false)
            )
    );

    public static RenderType entityDamageFlash(ResourceLocation resourceLocation) {
        if (ModShaders.getAfterimageGlowShader() != null) {
            return ENTITY_DAMAGE_FLASH.apply(resourceLocation);
        }
        return RenderType.entityTranslucent(resourceLocation);
    }

    public static final RenderType inWorldUiPanel = create("in_world_ui_panel",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            256,
            false,
            true,
            CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(NO_DEPTH_TEST)
                    .setCullState(NO_CULL)
                    .setLightmapState(NO_LIGHTMAP)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(true)
    );

    public static RenderType visionCone() {
        CompositeState.CompositeStateBuilder state = CompositeState.builder()
                .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                .setTextureState(new TextureStateShard(ResourceLocation.withDefaultNamespace("textures/misc/white"), false, false))
                .setCullState(NO_CULL)
                .setLightmapState(NO_LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setWriteMaskState(COLOR_WRITE)
                .setDepthTestState(LEQUAL_DEPTH_TEST)
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY);

        CompositeState compositeState = state.createCompositeState(true);

        return create("vision_cone", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.TRIANGLES, 256, false, true, compositeState);
    }

    public static RenderType entityMarked(ResourceLocation resourceLocation) {
        CompositeState.CompositeStateBuilder state = CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                .setTextureState(new TextureStateShard(resourceLocation, false, false))
                .setCullState(NO_CULL)
                .setLightmapState(NO_LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setWriteMaskState(COLOR_WRITE)
                .setDepthTestState(NO_DEPTH_TEST)
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY);

        CompositeState compositeState = state.createCompositeState(true);

        return create("marked_target_overlay", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, true, true, compositeState);
    }

    public static RenderType entityAdditiveEmissive(ResourceLocation resourceLocation) {
        CompositeState.CompositeStateBuilder state = CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                .setTextureState(new TextureStateShard(resourceLocation, false, false))
                .setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setWriteMaskState(COLOR_WRITE)
                .setDepthTestState(LEQUAL_DEPTH_TEST)
                .setTransparencyState(ADDITIVE_TRANSPARENCY);

        CompositeState compositeState = state.createCompositeState(true);

        return create("entity_additive_emissive", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, true, true, compositeState);
    }

    private static final Function<ResourceLocation, RenderType> ENVELOPMENT_ADDITIVE = Util.memoize((texture) ->
            create(
                    "weapon_envelopment_additive_" + texture.getPath().replace('/', '_').replace('.', '_'),
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    256,
                    false,
                    false,
                    CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                            .setTextureState(new TextureStateShard(texture, false, false))
                            .setCullState(NO_CULL)
                            .setLightmapState(LIGHTMAP)
                            .setOverlayState(OVERLAY)
                            .setWriteMaskState(COLOR_WRITE)
                            .setDepthTestState(EQUAL_DEPTH_TEST)
                            .setTransparencyState(ADDITIVE_TRANSPARENCY)
                            .createCompositeState(false)
            )
    );

    private static final Function<ResourceLocation, RenderType> ENVELOPMENT_TRANSLUCENT = Util.memoize((texture) ->
            create(
                    "weapon_envelopment_translucent_" + texture.getPath().replace('/', '_').replace('.', '_'),
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    256,
                    false,
                    false,
                    CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_CULL_SHADER)
                            .setTextureState(new TextureStateShard(texture, false, false))
                            .setCullState(NO_CULL)
                            .setLightmapState(LIGHTMAP)
                            .setOverlayState(OVERLAY)
                            .setWriteMaskState(COLOR_WRITE)
                            .setDepthTestState(EQUAL_DEPTH_TEST)
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .createCompositeState(false)
            )
    );

    public static RenderType envelopmentAdditive(ResourceLocation texture) {
        return ENVELOPMENT_ADDITIVE.apply(texture);
    }

    public static RenderType envelopmentTranslucent(ResourceLocation texture) {
        return ENVELOPMENT_TRANSLUCENT.apply(texture);
    }

}
