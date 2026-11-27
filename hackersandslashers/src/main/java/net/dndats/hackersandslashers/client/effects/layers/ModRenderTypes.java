package net.dndats.hackersandslashers.client.effects.layers;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.ModShaders;
import net.dndats.hackersandslashers.client.utils.DistortionFrameBufferHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.dndats.hackersandslashers.scripting.enums.VfxTransparencyModifier;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import net.minecraft.Util;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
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

    private static final Set<RenderType> DYNAMIC_UV1_RENDER_TYPES = ConcurrentHashMap.newKeySet();

    /**
     * Returns true when the given {@link RenderType} reads per-vertex {@code additive}/{@code glow}
     * channel values packed into vertex {@code UV1} instead of standard Minecraft overlay coordinates.
     */
    public static boolean usesVfxChannelUv1(RenderType renderType) {
        return renderType != null && DYNAMIC_UV1_RENDER_TYPES.contains(renderType);
    }

    private record TrailSurfaceKey(ResourceLocation texture, boolean cull, boolean textureSmoothing) {}

    private static RenderType buildVfxSurfaceRenderType(
            String prefix,
            TrailSurfaceKey key,
            RenderStateShard.ShaderStateShard shader,
            RenderStateShard.TransparencyStateShard transparency
    ) {
        return buildVfxSurfaceRenderType(prefix, key, shader, null, transparency);
    }

    private static RenderType buildVfxSurfaceRenderType(
            String prefix,
            TrailSurfaceKey key,
            RenderStateShard.ShaderStateShard shader,
            RenderStateShard.TexturingStateShard texturing,
            RenderStateShard.TransparencyStateShard transparency
    ) {
        RenderType.CompositeState.CompositeStateBuilder builder = RenderType.CompositeState.builder()
                .setShaderState(shader)
                .setTextureState(new RenderStateShard.TextureStateShard(key.texture(), key.textureSmoothing(), false));
        if (texturing != null) {
            builder.setTexturingState(texturing);
        }
        return RenderType.create(
                prefix + "_" + key.texture().getPath().replace('/', '_').replace('.', '_')
                        + (key.cull() ? "_cull" : "")
                        + (key.textureSmoothing() ? "_smooth" : ""),
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                256,
                false,
                true,
                builder
                        .setTransparencyState(transparency)
                        .setDepthTestState(RenderType.LEQUAL_DEPTH_TEST)
                        .setWriteMaskState(RenderType.COLOR_WRITE)
                        .setCullState(key.cull() ? RenderType.CULL : RenderType.NO_CULL)
                        .setLightmapState(RenderType.LIGHTMAP)
                        .setOverlayState(RenderType.OVERLAY)
                        .createCompositeState(false)
        );
    }

    private static RenderStateShard.TexturingStateShard vfxDynamicUniformState(String name) {
        return new RenderStateShard.TexturingStateShard(
                name,
                () -> {
                    var shader = ModShaders.getVfxDynamicShader();
                    if (shader != null) {
                        var paramsUniform = shader.safeGetUniform("VfxParams");
                        if (paramsUniform != null) {
                            paramsUniform.set(0.0f, 0.0f, 1.0f, 0.0f);
                        }
                    }
                },
                () -> {
                    var shader = ModShaders.getVfxDynamicShader();
                    if (shader != null) {
                        var paramsUniform = shader.safeGetUniform("VfxParams");
                        if (paramsUniform != null) {
                            paramsUniform.set(0.0f, 0.0f, 0.0f, 0.0f);
                        }
                    }
                }
        );
    }

    private static final Function<TrailSurfaceKey, RenderType> TRAIL_RENDER_TYPE_TRANSLUCENT = Util.memoize((key) ->
            buildVfxSurfaceRenderType(
                    "weapon_trail_translucent",
                    key,
                    RENDERTYPE_ENTITY_TRANSLUCENT_CULL_SHADER,
                    RenderType.TRANSLUCENT_TRANSPARENCY
            )
    );

    private static final Function<TrailSurfaceKey, RenderType> TRAIL_RENDER_TYPE_ADDITIVE = Util.memoize((key) ->
            buildVfxSurfaceRenderType(
                    "weapon_trail_additive",
                    key,
                    RENDERTYPE_ENTITY_TRANSLUCENT_CULL_SHADER,
                    RenderType.LIGHTNING_TRANSPARENCY
            )
    );

    private static final Function<TrailSurfaceKey, RenderType> TRAIL_RENDER_TYPE_DYNAMIC = Util.memoize((key) -> {
        RenderType rt = buildVfxSurfaceRenderType(
                "weapon_trail_dynamic",
                key,
                new RenderStateShard.ShaderStateShard(ModShaders::getVfxDynamicShader),
                vfxDynamicUniformState("vfx_dynamic_per_vertex"),
                PREMULTIPLIED_TRANSPARENCY
        );
        DYNAMIC_UV1_RENDER_TYPES.add(rt);
        return rt;
    });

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

    public record DistortionKey(ResourceLocation texture, VfxTransparencyModifier transparencyModifier, float opacity, boolean cull, boolean textureSmoothing) {
        public DistortionKey(ResourceLocation texture, VfxTransparencyModifier transparencyModifier, float opacity, boolean cull) {
            this(texture, transparencyModifier, opacity, cull, false);
        }

        public DistortionKey(ResourceLocation texture, VfxTransparencyModifier transparencyModifier, float opacity) {
            this(texture, transparencyModifier != null ? transparencyModifier : VfxTransparencyModifier.HAZE, opacity, false, false);
        }

        public DistortionKey(ResourceLocation texture, float opacity) {
            this(texture, VfxTransparencyModifier.HAZE, opacity, false, false);
        }
    }

    private static final Function<DistortionKey, RenderType> TRAIL_RENDER_TYPE_DISTORTION = Util.memoize((key) -> {
        VfxTransparencyModifier mod = key.transparencyModifier() != null && key.transparencyModifier().isActive()
                ? key.transparencyModifier()
                : VfxTransparencyModifier.HAZE;
        RenderType rt = RenderType.create(
                "weapon_trail_distortion_" + key.texture().getPath().replace('/', '_').replace('.', '_')
                        + "_" + mod.getShaderTypeName()
                        + "_" + (int) (key.opacity() * 100)
                        + (key.cull() ? "_cull" : "")
                        + (key.textureSmoothing() ? "_smooth" : ""),
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                256,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(ModShaders::getTrailDistortionShader))
                        .setTextureState(new RenderStateShard.TextureStateShard(key.texture(), key.textureSmoothing(), false))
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
                                            shader.SCREEN_SIZE.set((float) window.getWidth(), (float) window.getHeight());
                                        }
                                        var cfgUniform = shader.safeGetUniform("DistortionConfig");
                                        if (cfgUniform != null) {
                                            cfgUniform.set(mod.getShaderTypeVal(), mod.getFixedIntensity(), 0.0f, 0.0f);
                                        }
                                        var paramsUniform = shader.safeGetUniform("VfxParams");
                                        if (paramsUniform != null) {
                                            paramsUniform.set(0.0f, 0.0f, 1.0f, 0.0f);
                                        }
                                    }
                                },
                                () -> {
                                    RenderSystem.setShaderTexture(1, 0);
                                    RenderSystem.setShaderTexture(2, 0);
                                    RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
                                    var shader = ModShaders.getTrailDistortionShader();
                                    if (shader != null) {
                                        var paramsUniform = shader.safeGetUniform("VfxParams");
                                        if (paramsUniform != null) {
                                            paramsUniform.set(0.0f, 0.0f, 0.0f, 0.0f);
                                        }
                                    }
                                }
                        ))
                        .setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY)
                        .setDepthTestState(RenderType.LEQUAL_DEPTH_TEST)
                        .setWriteMaskState(RenderType.COLOR_WRITE)
                        .setCullState(key.cull() ? RenderType.CULL : RenderType.NO_CULL)
                        .setLightmapState(RenderType.LIGHTMAP)
                        .setOverlayState(RenderType.OVERLAY)
                        .createCompositeState(false)
        );
        DYNAMIC_UV1_RENDER_TYPES.add(rt);
        return rt;
    });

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
        return TRAIL_RENDER_TYPE_TRANSLUCENT.apply(new TrailSurfaceKey(texture, false, false));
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
        return renderType != null
                && (renderType.name.startsWith("weapon_trail_distortion_")
                || renderType.name.startsWith("shockwave_distortion_"));
    }

    /**
     * Checks if a blend mode string represents screen-space distortion/refraction.
     *
     * @param blendMode The configured blend mode.
     * @return True if the blend mode requires refraction.
     */
    /**
     * Returns the dedicated distortion {@link RenderType} for the given texture, transparency modifier, opacity, and culling.
     */
    public static RenderType getDistortionRenderType(ResourceLocation texture, VfxTransparencyModifier modifier, float opacity, boolean cull) {
        return getDistortionRenderType(texture, modifier, opacity, cull, false);
    }

    /**
     * Returns the dedicated distortion {@link RenderType} for the given texture, transparency modifier, opacity, culling, and texture smoothing.
     */
    public static RenderType getDistortionRenderType(ResourceLocation texture, VfxTransparencyModifier modifier, float opacity, boolean cull, boolean textureSmoothing) {
        return TRAIL_RENDER_TYPE_DISTORTION.apply(new DistortionKey(texture, modifier, opacity, cull, textureSmoothing));
    }

    /**
     * Resolves a single {@link RenderType} for the given texture and transparency modifier.
     */
    public static RenderType getTrailRenderType(ResourceLocation texture, VfxTransparencyModifier modifier,
                                                float opacity, float sampledAdditive, float sampledGlow, boolean cull) {
        return getTrailRenderType(texture, modifier, opacity, sampledAdditive, sampledGlow, cull, false);
    }

    /**
     * Resolves a single {@link RenderType} for the given texture, transparency modifier, and texture smoothing flag.
     */
    public static RenderType getTrailRenderType(ResourceLocation texture, VfxTransparencyModifier modifier,
                                                float opacity, float sampledAdditive, float sampledGlow,
                                                boolean cull, boolean textureSmoothing) {
        if (modifier != null && modifier.isActive()
                && !DistortionFrameBufferHelper.isExternalShaderPackActive()
                && ModShaders.getTrailDistortionShader() != null) {
            return getDistortionRenderType(texture, modifier, opacity, cull, textureSmoothing);
        }
        TrailSurfaceKey surfaceKey = new TrailSurfaceKey(texture, cull, textureSmoothing);
        if (!DistortionFrameBufferHelper.isExternalShaderPackActive() && ModShaders.getVfxDynamicShader() != null) {
            return TRAIL_RENDER_TYPE_DYNAMIC.apply(surfaceKey);
        }
        if (sampledAdditive >= 0.5f || sampledGlow > 0.1f) {
            return TRAIL_RENDER_TYPE_ADDITIVE.apply(surfaceKey);
        }
        return TRAIL_RENDER_TYPE_TRANSLUCENT.apply(surfaceKey);
    }

    /**
     * Resolves the ordered list of render types for any shared {@link VfxRenderParameters} block,
     * sampling channels at the start of lifetime.
     */
    public static List<RenderType> getTrailRenderTypes(ResourceLocation texture, VfxRenderParameters renderParams) {
        VfxRenderParameters safe = renderParams != null ? renderParams : VfxRenderParameters.defaults();
        return getTrailRenderTypes(texture, safe, safe.sampleAdditive(0.0f), safe.sampleGlow(0.0f));
    }

    /**
     * Resolves the ordered list of render types for a texture, {@link VfxRenderParameters}, and sampled channel values.
     * Falls back cleanly to standard additive/translucent passes when Iris/Oculus external shader packs are active.
     */
    public static List<RenderType> getTrailRenderTypes(ResourceLocation texture, VfxRenderParameters renderParams,
                                                       float sampledAdditive, float sampledGlow) {
        VfxRenderParameters safe = renderParams != null ? renderParams : VfxRenderParameters.defaults();
        VfxTransparencyModifier modifier = safe.getTransparencyModifier();
        boolean cull = safe.isCull();
        boolean textureSmoothing = safe.isTextureSmoothing();
        if (modifier.isActive()
                && !DistortionFrameBufferHelper.isExternalShaderPackActive()
                && ModShaders.getTrailDistortionShader() != null) {
            return List.of(getDistortionRenderType(texture, modifier, safe.getOpacity(), cull, textureSmoothing));
        }
        TrailSurfaceKey surfaceKey = new TrailSurfaceKey(texture, cull, textureSmoothing);
        if (!DistortionFrameBufferHelper.isExternalShaderPackActive() && ModShaders.getVfxDynamicShader() != null) {
            return List.of(TRAIL_RENDER_TYPE_DYNAMIC.apply(surfaceKey));
        }
        if (sampledAdditive >= 0.5f || sampledGlow > 0.1f) {
            return List.of(TRAIL_RENDER_TYPE_ADDITIVE.apply(surfaceKey));
        }
        return List.of(TRAIL_RENDER_TYPE_TRANSLUCENT.apply(surfaceKey));
    }

    /**
     * Resolves the weapon envelopment {@link RenderType} matching the configured {@link VfxRenderParameters} and sampled progress.
     */
    public static RenderType getEnvelopmentRenderType(ResourceLocation texture, VfxRenderParameters renderParams, float progress) {
        VfxRenderParameters safe = renderParams != null ? renderParams : VfxRenderParameters.defaults();
        if (!DistortionFrameBufferHelper.isExternalShaderPackActive() && ModShaders.getVfxDynamicShader() != null) {
            return ENVELOPMENT_DYNAMIC.apply(texture);
        }
        boolean emissive = safe.sampleAdditive(progress) >= 0.5f || safe.sampleGlow(progress) > 0.1f;
        return emissive ? envelopmentAdditive(texture) : envelopmentTranslucent(texture);
    }

    public static final RenderType TRAIL_TRANSLUCENT = getTrailRenderType(
            TrailSystem.TRAIL_TEXTURE, VfxTransparencyModifier.NONE, 1.0f, 0.0f, 0.0f, false);
    public static final ResourceLocation ROLL_SPIKES_TEXTURE = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/roll_spikes.png");
    public static final RenderType ROLL_SPIKES = getTrailRenderType(
            ROLL_SPIKES_TEXTURE, VfxTransparencyModifier.NONE, 1.0f, 0.0f, 0.0f, false);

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

    private static final Function<ResourceLocation, RenderType> ENVELOPMENT_DYNAMIC = Util.memoize((texture) -> {
        RenderType rt = create(
                "weapon_envelopment_dynamic_" + texture.getPath().replace('/', '_').replace('.', '_'),
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                256,
                false,
                false,
                CompositeState.builder()
                        .setShaderState(new ShaderStateShard(ModShaders::getVfxDynamicShader))
                        .setTextureState(new TextureStateShard(texture, false, false))
                        .setTexturingState(vfxDynamicUniformState("envelopment_dynamic_per_vertex"))
                        .setCullState(NO_CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .setWriteMaskState(COLOR_WRITE)
                        .setDepthTestState(EQUAL_DEPTH_TEST)
                        .setTransparencyState(PREMULTIPLIED_TRANSPARENCY)
                        .createCompositeState(false)
        );
        DYNAMIC_UV1_RENDER_TYPES.add(rt);
        return rt;
    });

    public static RenderType envelopmentAdditive(ResourceLocation texture) {
        return ENVELOPMENT_ADDITIVE.apply(texture);
    }

    public static RenderType envelopmentTranslucent(ResourceLocation texture) {
        return ENVELOPMENT_TRANSLUCENT.apply(texture);
    }

}
