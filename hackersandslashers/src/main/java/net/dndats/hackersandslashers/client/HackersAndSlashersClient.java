package net.dndats.hackersandslashers.client;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.client.utils.ClientVfxRenderHelper;
import net.dndats.hackersandslashers.client.effects.vfx.PlayerVfxManager;
import net.dndats.hackersandslashers.client.entity.renderer.DummyVfxRenderer;
import net.dndats.hackersandslashers.client.entity.renderer.RewardOrbRenderer;
import net.dndats.hackersandslashers.client.entity.renderer.SweepingWaveRenderer;
import net.dndats.hackersandslashers.client.scripting.ClientScriptActionBridgeImpl;
import net.dndats.hackersandslashers.compat.CompatLoader;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientScriptActionBridge;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.common.setup.ModEntities;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.impl.combat.mechanics.defense.DefenseManager;
import net.dndats.hnscript.network.S2C_PacketSyncAssets;
import net.dndats.hnscript.network.S2C_PacketSyncHnsScripts;
import net.minecraft.client.Minecraft;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.scripting.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
import net.dndats.hackersandslashers.scripting.loaders.HealthbarConfigLoader;

import net.dndats.hackersandslashers.impl.tooltips.AbilityTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.ClientAbilityTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.ClientCustomTextTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.ClientHandednessTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.ClientRuneHeaderTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.ClientStatTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.ClientWeaponHeaderTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.CustomTextTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.HandednessTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.RuneHeaderTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.StatTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.WeaponHeaderTooltipComponent;
import net.dndats.hackersandslashers.utils.helper.CombatHudHelper;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.dndats.hackersandslashers.client.gui.HnSConfigScreen;
import net.dndats.hackersandslashers.client.gui.inspection.ArtifactInspectionSection;
import net.dndats.hackersandslashers.client.gui.inspection.AugmentInspectionSection;
import net.dndats.hackersandslashers.client.gui.inspection.InspectionManager;
import net.dndats.hackersandslashers.client.gui.inspection.RegisterInspectionSectionsEvent;
import net.neoforged.neoforge.common.NeoForge;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.dndats.hackersandslashers.client.effects.ModShaders;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import java.io.IOException;

import net.dndats.hackersandslashers.client.animations.ClientMobAnimationRegistry;
import net.dndats.hackersandslashers.common.data.RuneData;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.common.setup.ModItems;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@SuppressWarnings("removal")
@EventBusSubscriber(modid = HackersAndSlashers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class HackersAndSlashersClient {

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        PlayerAnimator.onClientSetup(event);
        event.enqueueWork(CompatLoader::registerClientCompat);
        ClientScriptActionBridge.Holder.register(new ClientScriptActionBridgeImpl());
        DefenseManager.registerDedicatedDefenseKeyCheck(() -> {
            Minecraft mc = Minecraft.getInstance();
            return !ModKeybinds.DEFENSE.isUnbound()
                    && !ModKeybinds.DEFENSE.getKey().equals(mc.options.keyUse.getKey());
        });
        InspectionManager.register(new AugmentInspectionSection());
        InspectionManager.register(new ArtifactInspectionSection());
        NeoForge.EVENT_BUS.post(new RegisterInspectionSectionsEvent());
        S2C_PacketSyncAssets.registerClientPostSyncHook(() -> {
            CombatHudHelper.clearCache();
            PlayerVfxManager.clearCaches();
            ClientVfxRenderHelper.bumpAssetSyncGeneration();
        });
        S2C_PacketSyncHnsScripts.registerClientPostSyncHook(() -> {
            if (Minecraft.getInstance().player != null) {
                RuneManager.refreshPlayerRuneAttributes(Minecraft.getInstance().player);
            }
        });
        ModLoadingContext.get().registerExtensionPoint(IConfigScreenFactory.class, () ->
                (modContainer, parent) -> new HnSConfigScreen(parent));
    }

    @SubscribeEvent
    public static void onClientReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(HealthbarConfigLoader.INSTANCE);
        event.registerReloadListener(ClientMobAnimationRegistry.INSTANCE);
        event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> {
            AnimationTimelineCache.onClientResourceReload(resourceManager);
            WeaponAnalyzerCache.clearCache();
            CombatHudHelper.clearCache();
            ClientVfxRenderHelper.bumpAssetSyncGeneration();
        });
    }

    @SubscribeEvent
    public static void onRegisterTooltipFactories(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(StatTooltipComponent.class, ClientStatTooltipComponent::new);
        event.register(HandednessTooltipComponent.class, ClientHandednessTooltipComponent::new);
        event.register(WeaponHeaderTooltipComponent.class, ClientWeaponHeaderTooltipComponent::new);
        event.register(CustomTextTooltipComponent.class, ClientCustomTextTooltipComponent::new);
        event.register(RuneHeaderTooltipComponent.class, ClientRuneHeaderTooltipComponent::new);
        event.register(AbilityTooltipComponent.class, ClientAbilityTooltipComponent::new);
    }

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> {
            if (tintIndex == 0) {
                RuneData data = stack.get(ModDataComponents.RUNE_DATA.get());
                if (data != null) {
                    RuneDefinition def = RuneDefinitionLoader.INSTANCE.getRune(data.runeId());
                    if (def != null) {
                        return def.colorModifier();
                    }
                }
            }
            return -1;
        }, ModItems.RUNE.get(), ModItems.FRAGMENT.get());
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SWEEPING_WAVE.get(), SweepingWaveRenderer::new);
        event.registerEntityRenderer(ModEntities.REWARD_ORB.get(), RewardOrbRenderer::new);
        event.registerEntityRenderer(ModEntities.DUMMY_VFX.get(), DummyVfxRenderer::new);
    }

    // the method below registers the custom shaders created for the custom HnS effects
    // disable this later if causes problems with shaders (probably will not cause due to the compat made at out compat class)

    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "trail_distortion"),
                            DefaultVertexFormat.NEW_ENTITY
                    ),
                    (shader) -> {
                        ModShaders.setTrailDistortionShader(shader);
                        HackersAndSlashers.LOGGER.info("[HnS Core] Successfully registered trail_distortion shader: {}", shader.getName());
                    }
            );
        } catch (IOException e) {
            HackersAndSlashers.LOGGER.error("[HnS Core] Failed to register trail_distortion shader", e);
        }

        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "vfx_dynamic"),
                            DefaultVertexFormat.NEW_ENTITY
                    ),
                    (shader) -> {
                        ModShaders.setVfxDynamicShader(shader);
                        HackersAndSlashers.LOGGER.info("[HnS Core] Successfully registered vfx_dynamic shader: {}", shader.getName());
                    }
            );
        } catch (IOException e) {
            HackersAndSlashers.LOGGER.error("[HnS Core] Failed to register vfx_dynamic shader", e);
        }

        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "shockwave_distortion"),
                            DefaultVertexFormat.NEW_ENTITY
                    ),
                    (shader) -> {
                        ModShaders.setShockwaveDistortionShader(shader);
                        HackersAndSlashers.LOGGER.info("[HnS Core] Successfully registered shockwave_distortion shader: {}", shader.getName());
                    }
            );
        } catch (IOException e) {
            HackersAndSlashers.LOGGER.error("[HnS Core] Failed to register shockwave_distortion shader", e);
        }

        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "crit_glow"),
                            DefaultVertexFormat.NEW_ENTITY
                    ),
                    (shader) -> {
                        ModShaders.setCritGlowShader(shader);
                        HackersAndSlashers.LOGGER.info("[HnS Core] Successfully registered crit_glow shader: {}", shader.getName());
                    }
            );
        } catch (IOException e) {
            HackersAndSlashers.LOGGER.error("[HnS Core] Failed to register crit_glow shader", e);
        }

        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "afterimage_glow"),
                            DefaultVertexFormat.NEW_ENTITY
                    ),
                    (shader) -> {
                        ModShaders.setAfterimageGlowShader(shader);
                        HackersAndSlashers.LOGGER.info("[HnS Core] Successfully registered afterimage_glow shader: {}", shader.getName());
                    }
            );
        } catch (IOException e) {
            HackersAndSlashers.LOGGER.error("[HnS Core] Failed to register afterimage_glow shader", e);
        }

        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "hitstop_motion_blur"),
                            DefaultVertexFormat.POSITION_TEX_COLOR
                    ),
                    (shader) -> {
                        ModShaders.setHitstopMotionBlurShader(shader);
                        HackersAndSlashers.LOGGER.info("[HnS Core] Successfully registered hitstop_motion_blur shader: {}", shader.getName());
                    }
            );
        } catch (IOException e) {
            HackersAndSlashers.LOGGER.error("[HnS Core] Failed to register hitstop_motion_blur shader", e);
        }

        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "inspection_smoke"),
                            DefaultVertexFormat.POSITION_TEX_COLOR
                    ),
                    (shader) -> {
                        ModShaders.setInspectionSmokeShader(shader);
                        HackersAndSlashers.LOGGER.info("[HnS Core] Successfully registered inspection_smoke shader: {}", shader.getName());
                    }
            );
        } catch (IOException e) {
            HackersAndSlashers.LOGGER.error("[HnS Core] Failed to register inspection_smoke shader", e);
        }

        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "inspection_floor"),
                            DefaultVertexFormat.POSITION_TEX_COLOR
                    ),
                    (shader) -> {
                        ModShaders.setInspectionFloorShader(shader);
                        HackersAndSlashers.LOGGER.info("[HnS Core] Successfully registered inspection_floor shader: {}", shader.getName());
                    }
            );
        } catch (IOException e) {
            HackersAndSlashers.LOGGER.error("[HnS Core] Failed to register inspection_floor shader", e);
        }

        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "inspection_slot"),
                            DefaultVertexFormat.POSITION_TEX_COLOR
                    ),
                    (shader) -> {
                        ModShaders.setInspectionSlotShader(shader);
                        HackersAndSlashers.LOGGER.info("[HnS Core] Successfully registered inspection_slot shader: {}", shader.getName());
                    }
            );
        } catch (IOException e) {
            HackersAndSlashers.LOGGER.error("[HnS Core] Failed to register inspection_slot shader", e);
        }
    }

}
