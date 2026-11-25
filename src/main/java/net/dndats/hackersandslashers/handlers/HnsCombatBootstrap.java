package net.dndats.hackersandslashers.handlers;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hnscript.api.events.HnsScriptingRegisterEvent;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.HnsStandardLibraries;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.components.AbilityActivationComponent;
import net.dndats.hackersandslashers.scripting.components.AbilityPropertiesComponent;
import net.dndats.hackersandslashers.scripting.components.AttributesComponent;
import net.dndats.hackersandslashers.scripting.components.AugmentVisualsComponent;
import net.dndats.hackersandslashers.scripting.components.CombatSoundComponent;
import net.dndats.hackersandslashers.scripting.components.HitboxComponent;
import net.dndats.hackersandslashers.scripting.components.MobCombatComponent;
import net.dndats.hackersandslashers.scripting.components.MobPerceptionComponent;
import net.dndats.hackersandslashers.scripting.components.MobStancesComponent;
import net.dndats.hackersandslashers.scripting.components.ProgressionScalingComponent;
import net.dndats.hackersandslashers.scripting.components.TooltipComponent;
import net.dndats.hackersandslashers.scripting.components.TrailExtrasComponent;
import net.dndats.hackersandslashers.scripting.components.VisualTransformComponent;
import net.dndats.hackersandslashers.scripting.components.WeaponAttributesComponent;
import net.dndats.hackersandslashers.scripting.components.WeaponDisplayIconComponent;
import net.dndats.hackersandslashers.scripting.components.WeaponHandlingComponent;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
import net.dndats.hackersandslashers.scripting.loaders.CombatResourceDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.PlayerVfxLoader;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.TrailDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.WorldVfxLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hackersandslashers.common.setup.ModTags;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.sync.HnsCombatDomainSync;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.api.HnsEngineBootstrap;
import net.dndats.hnscript.scripting.ast.ScriptBuiltins;
import net.dndats.hnscript.scripting.components.ScriptComponentRegistry;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.scripting.registry.ScriptDomainDescriptor;
import net.dndats.hnscript.scripting.registry.ScriptDomainRegistry;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.helper.HnsEntityHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Constructor;
import java.util.Set;

/**
 * Registers all Hackers 'n Slashers combat domains, event schemas, component extractors,
 * built-in resource functions, and resource annotation handlers into the standalone HnScript engine.
 */
public final class HnsCombatBootstrap implements HnsEngineBootstrap {

    @Override
    public void bootstrap() {
        HnScriptMod.setDefaultNamespace(HackersAndSlashers.MODID);

        registerEntityHooks();
        registerAnnotationHooks();
        registerBuiltins();
        registerComponentExtractors();
        CombatEventRegistry.ensureRegistered();
        registerDomains();
        ScriptSyncHelper.registerPostSyncHook(ItemHelper::clearScriptCache);
        HnsStandardLibraries.registerCombatLibrary(ScriptLibraryLoader.INSTANCE);
        ActionExecutor.ensureRegistered();
    }

    private static void registerEntityHooks() {
        HnsEntityHelper.registerBlockingPredicate(living ->
                (living instanceof Player player && PlayerHelper.isGuarding(player))
                        || (living.isUsingItem() && ItemHelper.isShield(living.getUseItem()))
        );
        HnsEntityHelper.registerUnawarePredicate((target, actor) -> {
            if (!(actor instanceof Player player)) {
                return false;
            }
            if (player.getActiveEffects().stream().anyMatch(e -> e.getEffect().is(ModTags.Effects.ABSOLUTE_STEALTH))) {
                return true;
            }
            if (target instanceof Player) {
                return !StealthHelper.isOnFov(target, player, 180) || player.isInvisible();
            }
            if (target instanceof Mob mob && ServerConfig.ENABLE_STEALTH_SYSTEM.get()) {
                return EntityHelper.getSightLevel(player, mob) < 60;
            }
            return false;
        });
    }

    private static void registerAnnotationHooks() {
        HnsScriptingRegisterEvent.registerResourceHandler(CombatResourceRegistry::registerNativeProvider);
        HnsAnnotationManager.registerContextAdapter(CombatContext.class, CombatContext::fromActionContext);
        HnsAnnotationManager.registerResourceClassHandler(clazz -> {
            if (!ICombatResourceProvider.class.isAssignableFrom(clazz)) {
                FancyLogger.recordDatapackError(
                        "ANNOTATION_REGISTRATION_ERROR",
                        clazz.getName(),
                        "@HnsResource classes must implement ICombatResourceProvider.",
                        "Implement ICombatResourceProvider on " + clazz.getSimpleName() + "."
                );
                return;
            }
            try {
                Constructor<?> ctor = clazz.getDeclaredConstructor();
                ctor.setAccessible(true);
                ICombatResourceProvider provider = (ICombatResourceProvider) ctor.newInstance();
                CombatResourceRegistry.registerNativeProvider(provider);
            } catch (Exception e) {
                FancyLogger.recordDatapackError(
                        "ANNOTATION_REGISTRATION_ERROR",
                        clazz.getName(),
                        "Failed to instantiate @HnsResource provider: " + e.getMessage(),
                        "Ensure a accessible no-arg constructor exists on " + clazz.getSimpleName() + "."
                );
            }
        });
    }

    private static void registerBuiltins() {
        ScriptBuiltins.registerBuiltin(new ScriptBuiltins.BuiltinSpec("hasAbility", 1, 1, null, false, (ctx, args) -> {
            String abilityId = ScriptBuiltins.str(args, 0);
            return abilityId != null && AbilityLoader.INSTANCE.getAbility(abilityId) != null;
        }));
        ScriptBuiltins.registerBuiltin(new ScriptBuiltins.BuiltinSpec("hasResource", 1, 1, null, false, (ctx, args) ->
                CombatResourceRegistry.hasAvailableResource(ScriptBuiltins.str(args, 0))));
        ScriptBuiltins.registerBuiltin(new ScriptBuiltins.BuiltinSpec("resource", 1, 1, null, false, (ctx, args) ->
                CombatResourceHelper.getCurrent(ScriptBuiltins.resolveLiving(ctx), ScriptBuiltins.str(args, 0))));
        ScriptBuiltins.registerBuiltin(new ScriptBuiltins.BuiltinSpec("resourceMax", 1, 1, null, false, (ctx, args) ->
                CombatResourceHelper.getMax(ScriptBuiltins.resolveLiving(ctx), ScriptBuiltins.str(args, 0))));
        ScriptBuiltins.registerBuiltin(new ScriptBuiltins.BuiltinSpec("resourcePct", 1, 1, null, false, (ctx, args) ->
                CombatResourceHelper.getPercent(ScriptBuiltins.resolveLiving(ctx), ScriptBuiltins.str(args, 0))));
    }

    private static void registerComponentExtractors() {
        ScriptComponentRegistry.registerExtractor(ScriptComponentRegistry.extractForAny("attributes", AttributesComponent::fromJson));
        ScriptComponentRegistry.registerExtractor(ScriptComponentRegistry.elementExtractor(
                owner -> true,
                AbilitiesComponent::fromJson,
                "abilities", "attachedAbilities", "attached_abilities"
        ));
        ScriptComponentRegistry.registerExtractor(ScriptComponentRegistry.objectExtractor(
                CombatItem.class, FightStyle.class, "weaponAttributes", WeaponAttributesComponent::fromJson
        ));
        ScriptComponentRegistry.registerExtractor((owner, root) -> TooltipComponent.fromRootJson(root));
        ScriptComponentRegistry.registerExtractor(ScriptComponentRegistry.objectExtractor(
                CombatItem.class, FightStyle.class, "handling", WeaponHandlingComponent::fromJson
        ));
        ScriptComponentRegistry.registerExtractor(ScriptComponentRegistry.objectExtractor(
                CombatItem.class, FightStyle.class, "hitboxData", HitboxComponent::fromJson
        ));
        ScriptComponentRegistry.registerExtractor(ScriptComponentRegistry.objectExtractor(
                CombatItem.class, FightStyle.class, "progressionScaling", ProgressionScalingComponent::fromJson
        ));
        ScriptComponentRegistry.registerExtractor(ScriptComponentRegistry.objectExtractor(
                CombatItem.class, FightStyle.class, "progression_scaling", ProgressionScalingComponent::fromJson
        ));
        ScriptComponentRegistry.registerExtractor(ScriptComponentRegistry.stringExtractor(
                owner -> owner instanceof CombatItem || owner instanceof FightStyle,
                WeaponDisplayIconComponent::new,
                "weaponDisplayIcon", "displayIcon"
        ));
        ScriptComponentRegistry.registerExtractor(ScriptComponentRegistry.stringExtractor(
                owner -> owner instanceof CombatItem || owner instanceof FightStyle,
                CombatSoundComponent::new,
                "attackSound", "attack_sound"
        ));
        ScriptComponentRegistry.registerExtractor((owner, root) ->
                (owner instanceof CombatItem || owner instanceof FightStyle) ? VisualTransformComponent.fromRootJson(root) : null);
        ScriptComponentRegistry.registerExtractor((owner, root) ->
                (owner instanceof RuneDefinition) ? AugmentVisualsComponent.fromRootJson(root) : null);
        ScriptComponentRegistry.registerExtractor((owner, root) ->
                (owner instanceof Ability) ? AbilityActivationComponent.fromRootJson(root) : null);
        ScriptComponentRegistry.registerExtractor((owner, root) ->
                (owner instanceof Ability) ? AbilityPropertiesComponent.fromRootJson(root) : null);
        ScriptComponentRegistry.registerExtractor((owner, root) ->
                (owner instanceof TrailDefinition && hasAnyKey(root,
                        "thicknessLayers", "impactParticle", "impactParticles",
                        "terrainSliceParticle", "terrainSliceParticles",
                        "uvMode", "referenceLength", "arcLength"))
                        ? TrailExtrasComponent.fromRootJson(root)
                        : null);
        ScriptComponentRegistry.registerExtractor((owner, root) ->
                (owner instanceof MobModifiersOverride && root.has("stances") && root.get("stances").isJsonObject())
                        ? MobStancesComponent.fromJson(root.getAsJsonObject("stances"))
                        : null);
        ScriptComponentRegistry.registerExtractor((owner, root) ->
                (owner instanceof MobModifiersOverride && root.has("perception") && root.get("perception").isJsonObject())
                        ? MobPerceptionComponent.fromJson(root.getAsJsonObject("perception"))
                        : null);
        ScriptComponentRegistry.registerExtractor((owner, root) ->
                (owner instanceof MobModifiersOverride && root.has("combat") && root.get("combat").isJsonObject())
                        ? MobCombatComponent.fromJson(root.getAsJsonObject("combat"))
                        : null);
    }

    private static void registerDomains() {
        ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                "animatable_channel",
                HnsCombatDomainSync.CATEGORY_VFX_CHANNELS,
                Set.of("animatablechannel", "animatable_channel", "vfx_channel", "vfx_channels", "channel_profile"),
                ScriptEventCapability.NONE,
                () -> AnimatableChannelLoader.INSTANCE,
                HnsCombatDomainSync::applyVfxChannels,
                10
        ));
        ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                "resource",
                HnsCombatDomainSync.CATEGORY_RESOURCES,
                Set.of("resource", "resources", "combat_resource", "combat_resources"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> CombatResourceDefinitionLoader.INSTANCE,
                HnsCombatDomainSync::applyResources,
                20
        ));
        ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                "combat_item",
                HnsCombatDomainSync.CATEGORY_COMBAT_ITEMS,
                Set.of("combat_item", "combat_items", "combat_script", "weapon_stat", "preset", "combat_scripts"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> CombatItemLoader.INSTANCE,
                HnsCombatDomainSync::applyCombatItems,
                30
        ));
        ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                "mob_modifiers",
                HnsCombatDomainSync.CATEGORY_MOB_MODIFIERS,
                Set.of("mob_modifiers", "mob_modifier", "mob_behavior"),
                ScriptEventCapability.NONE,
                () -> MobBehaviorOverrideLoader.INSTANCE,
                HnsCombatDomainSync::applyMobModifiers,
                40
        ));
        ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                "move",
                HnsCombatDomainSync.CATEGORY_MOVES,
                Set.of("move", "move_definition", "moves"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> MoveDefinitionLoader.INSTANCE,
                HnsCombatDomainSync::applyMoves,
                50
        ));
        ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                "fightstyle",
                HnsCombatDomainSync.CATEGORY_FIGHT_STYLES,
                Set.of("fightstyle", "fight_style", "fightstyles"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> FightStyleLoader.INSTANCE,
                HnsCombatDomainSync::applyFightStyles,
                60
        ));
        ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                "weapon_vfx",
                HnsCombatDomainSync.CATEGORY_WEAPON_VFX,
                Set.of("weapon_vfx"),
                ScriptEventCapability.VISUAL_ONLY,
                () -> TrailDefinitionLoader.INSTANCE,
                HnsCombatDomainSync::applyWeaponVfx,
                70
        ));
        ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                "player_vfx",
                HnsCombatDomainSync.CATEGORY_PLAYER_VFX,
                Set.of("player_vfx"),
                ScriptEventCapability.VISUAL_ONLY,
                () -> PlayerVfxLoader.INSTANCE,
                HnsCombatDomainSync::applyPlayerVfx,
                80
        ));
        ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                "world_vfx",
                HnsCombatDomainSync.CATEGORY_WORLD_VFX,
                Set.of("world_vfx"),
                ScriptEventCapability.VISUAL_ONLY,
                () -> WorldVfxLoader.INSTANCE,
                HnsCombatDomainSync::applyWorldVfx,
                90
        ));
        ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                "augment",
                HnsCombatDomainSync.CATEGORY_RUNES,
                Set.of("augment", "rune", "fragment", "soul_gem", "augments"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> RuneDefinitionLoader.INSTANCE,
                HnsCombatDomainSync::applyRunes,
                100
        ));
        ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                "ability",
                HnsCombatDomainSync.CATEGORY_ABILITIES,
                Set.of("ability", "abilities"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> AbilityLoader.INSTANCE,
                HnsCombatDomainSync::applyAbilities,
                110
        ));
    }

    private static boolean hasAnyKey(JsonObject json, String... keys) {
        for (String key : keys) {
            if (json.has(key)) {
                return true;
            }
        }
        return false;
    }
}
