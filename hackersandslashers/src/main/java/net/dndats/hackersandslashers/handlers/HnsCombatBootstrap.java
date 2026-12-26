package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hnscript.api.events.HnsScriptingRegisterEvent;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hackersandslashers.impl.combat.events.CombatEventSourceRegistry;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.HnsStandardLibraries;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.components.AbilityActivationComponent;
import net.dndats.hackersandslashers.scripting.components.AbilityHudComponent;
import net.dndats.hackersandslashers.scripting.components.ApplyToConfig;
import net.dndats.hackersandslashers.scripting.components.AttributesComponent;
import net.dndats.hackersandslashers.scripting.components.AugmentVisualsComponent;
import net.dndats.hackersandslashers.scripting.components.HitboxComponent;
import net.dndats.hackersandslashers.scripting.components.MobCombatComponent;
import net.dndats.hackersandslashers.scripting.components.MobPerceptionComponent;
import net.dndats.hackersandslashers.scripting.components.MobStancesComponent;
import net.dndats.hackersandslashers.scripting.components.ProgressionScalingComponent;
import net.dndats.hackersandslashers.scripting.components.SingleAbilityComponent;
import net.dndats.hackersandslashers.scripting.components.SynergiesComponent;
import net.dndats.hackersandslashers.scripting.components.TooltipComponent;
import net.dndats.hackersandslashers.scripting.components.TrailExtrasComponent;
import net.dndats.hackersandslashers.scripting.components.VisualTransformComponent;
import net.dndats.hackersandslashers.scripting.components.WeaponHandlingComponent;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hackersandslashers.scripting.loaders.ArtifactLoader;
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
import net.dndats.hackersandslashers.scripting.script_classes.AnimatableChannelProfile;
import net.dndats.hackersandslashers.scripting.script_classes.ArtifactDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.PlayerVfxDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.SoundEffectDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.dndats.hackersandslashers.scripting.script_classes.WorldVfxDefinition;
import net.dndats.hackersandslashers.common.setup.ModTags;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.scripting.sync.HnsCombatDomainSync;
import net.dndats.hackersandslashers.utils.helper.CombatSoundHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.api.HnsEngineBootstrap;
import net.dndats.hnscript.scripting.ast.ScriptBuiltins;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry.ActionParamSpec;
import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.scripting.parser.ScriptStatementParser;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.scripting.registry.HnsObjectRegistry;
import net.dndats.hnscript.scripting.registry.ScriptDomainDescriptor;
import net.dndats.hnscript.scripting.registry.ScriptDomainRegistry;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.helper.HnsEntityHelper;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class HnsCombatBootstrap implements HnsEngineBootstrap {

    @Override
    public void bootstrap() {
        HnScriptMod.setDefaultNamespace(HackersAndSlashers.MODID);

        registerParserHints();
        registerEntityHooks();
        registerAnnotationHooks();
        registerBuiltins();
        registerComponentExtractors();
        CombatEventRegistry.ensureRegistered();
        registerDomains();
        ScriptSyncHelper.registerPostSyncHook(ItemHelper::clearScriptCache);
        HnsStandardLibraries.registerCombatLibrary(ScriptLibraryLoader.INSTANCE);
        ActionExecutor.ensureRegistered();
        CombatEventSourceRegistry.ensureDefaultsRegistered();
        registerActionParamSchemas();
    }

    private static void registerActionParamSchemas() {
        ScriptActionRegistry.registerActionParams("modifyComboStep", List.of(
                new ActionParamSpec("add", "number", null, null),
                new ActionParamSpec("damageMultiplier", "number", null, null),
                new ActionParamSpec("set", "number", null, null),
                new ActionParamSpec("minDamage", "number", null, null),
                new ActionParamSpec("maxDamage", "number", null, null),
                new ActionParamSpec("isCrit", "boolean", "false", null),
                new ActionParamSpec("critBonus", "number", "0.0", null),
                new ActionParamSpec("bypassArmor", "boolean", "false", null),
                new ActionParamSpec("attack", "string", null, null),
                new ActionParamSpec("hitType", "string", null, null),
                new ActionParamSpec("knockbackMultiplier", "number", null, null),
                new ActionParamSpec("haste", "number", null, null),
                new ActionParamSpec("usedHand", "string", null, null),
                new ActionParamSpec("mirror", "boolean", null, null),
                new ActionParamSpec("attackRange", "number", null, null),
                new ActionParamSpec("cost", "object", null, null),
                new ActionParamSpec("tag", "string", null, null),
                new ActionParamSpec("respectCooldown", "boolean", null, null),
                new ActionParamSpec("isPowerAttack", "boolean", null, null)
        ));
        ScriptActionRegistry.registerActionParams("modifyDefense", List.of(
                new ActionParamSpec("energyCostMultiplier", "number", "1.0", null),
                new ActionParamSpec("cost", "object", null, null),
                new ActionParamSpec("durabilityCostMultiplier", "number", "1.0", null),
                new ActionParamSpec("durabilityCost", "integer", null, null),
                new ActionParamSpec("suppressBlockSound", "boolean", "false", null),
                new ActionParamSpec("cancelDefense", "boolean", "false", null),
                new ActionParamSpec("resource", "string", null, null)
        ));
        ScriptActionRegistry.registerActionParams("dealDamage", List.of(
                new ActionParamSpec("amount", "number", "1.0", null),
                new ActionParamSpec("damageType", "string", "generic", null),
                new ActionParamSpec("bypassArmor", "boolean", "false", null),
                new ActionParamSpec("ignoreInvulnerability", "boolean", "false", null)
        ));
        ScriptActionRegistry.registerActionParams("performAttack", List.of(
                new ActionParamSpec("attack", "string", null, null),
                new ActionParamSpec("hitType", "string", null, null),
                new ActionParamSpec("damageMultiplier", "number", "1.0", null),
                new ActionParamSpec("knockbackMultiplier", "number", "1.0", null),
                new ActionParamSpec("haste", "number", "1.0", null),
                new ActionParamSpec("usedHand", "string", "RIGHT", null),
                new ActionParamSpec("mirror", "boolean", "false", null),
                new ActionParamSpec("cost", "object", null, null),
                new ActionParamSpec("weaponVfx", "object", null, null),
                new ActionParamSpec("weaponSounds", "object", null, null),
                new ActionParamSpec("attackMovespeedReduction", "json", null, null),
                new ActionParamSpec("isPowerAttack", "boolean", "false", null),
                new ActionParamSpec("respectCooldown", "boolean", "true", null),
                new ActionParamSpec("intervalTicks", "integer", "0", null),
                new ActionParamSpec("tag", "string", null, null)
        ));
        ScriptActionRegistry.registerActionParams("triggerAutoAttack", List.of(
                new ActionParamSpec("count", "integer", "1", null),
                new ActionParamSpec("power", "boolean", "false", null),
                new ActionParamSpec("index", "integer", "-1", null),
                new ActionParamSpec("attack", "string", null, null),
                new ActionParamSpec("hitType", "string", null, null),
                new ActionParamSpec("damageMultiplier", "number", "1.0", null),
                new ActionParamSpec("haste", "number", "1.0", null),
                new ActionParamSpec("weaponVfx", "object", null, null),
                new ActionParamSpec("weaponSounds", "object", null, null),
                new ActionParamSpec("tag", "string", null, null)
        ));
        ScriptActionRegistry.registerActionParams("applyImpulse", List.of(
                new ActionParamSpec("xyz", "vec3", "[0.0, 0.0, 0.0]", null),
                new ActionParamSpec("triggerOnMovement", "boolean", "false", null),
                new ActionParamSpec("followCursorDirection", "boolean", "false", null),
                new ActionParamSpec("canPassThroughTargets", "boolean", "false", null)
        ));
        ScriptActionRegistry.registerActionParams("knockback", List.of(
                new ActionParamSpec("strength", "vec3", "[0.0, 0.0, 0.0]", null),
                new ActionParamSpec("ignoreResistance", "boolean", "false", null)
        ));
        ScriptActionRegistry.registerActionParams("pullToAnchor", List.of(
                new ActionParamSpec("distanceInFront", "number", "1.8", null),
                new ActionParamSpec("speed", "number", "0.32", null),
                new ActionParamSpec("lift", "number", "0.34", null),
                new ActionParamSpec("ignoreResistance", "boolean", "false", null)
        ));
        ScriptActionRegistry.registerActionParams("spawnVfxEntity", List.of(
                new ActionParamSpec("vfx", "string", null, null),
                new ActionParamSpec("model", "string", null, null),
                new ActionParamSpec("texture", "string", null, null),
                new ActionParamSpec("orientation", "string", "ground", null),
                new ActionParamSpec("snapToGround", "boolean", "false", null),
                new ActionParamSpec("duration", "integer", "40", null),
                new ActionParamSpec("scale", "number", "1.0", null),
                new ActionParamSpec("offset", "vec3", "[0.0, 0.0, 0.0]", null),
                new ActionParamSpec("renderParameters", "object", null, null, VfxRenderParameters.class)
        ));
        ScriptActionRegistry.registerActionParams("attachPlayerVfx", List.of(
                new ActionParamSpec("vfx", "string", null, null),
                new ActionParamSpec("model", "string", null, null),
                new ActionParamSpec("texture", "string", null, null),
                new ActionParamSpec("rootBone", "string", "torso", null),
                new ActionParamSpec("firstPerson", "boolean", "false", null),
                new ActionParamSpec("duration", "integer", "40", null),
                new ActionParamSpec("scale", "number", "1.0", null),
                new ActionParamSpec("renderParameters", "object", null, null, VfxRenderParameters.class)
        ));
        ScriptActionRegistry.registerActionParams("applyEnvelopment", List.of(
                new ActionParamSpec("envelopment", "string", null, null),
                new ActionParamSpec("durationTicks", "integer", "10", null)
        ));
        ScriptActionRegistry.registerActionParams("applyAfterimage", List.of(
                new ActionParamSpec("duration", "integer", "10", null),
                new ActionParamSpec("color", "string", "#FFFFFF", null),
                new ActionParamSpec("type", "string", "DODGE", null),
                new ActionParamSpec("intervalMs", "integer", "75", null),
                new ActionParamSpec("lifetimeMs", "integer", "150", null),
                new ActionParamSpec("minDistance", "number", "0.55", null),
                new ActionParamSpec("opacity", "number", "1.0", null)
        ));
        ScriptActionRegistry.registerActionParams("resetCooldown", List.of(
                new ActionParamSpec("ability", "string", null, null),
                new ActionParamSpec("ticks", "integer", "0", null)
        ));
        ScriptActionRegistry.registerActionParams("distortTerrain", List.of(
                new ActionParamSpec("position", "vec3", null, null),
                new ActionParamSpec("endPosition", "vec3", null, null),
                new ActionParamSpec("radius", "number", "1.5", null),
                new ActionParamSpec("minRadius", "number", "0.0", null),
                new ActionParamSpec("minHeight", "number", "0.02", null),
                new ActionParamSpec("height", "number", "0.28", null),
                new ActionParamSpec("maxHeight", "number", "0.28", null),
                new ActionParamSpec("minTiltDegrees", "number", "4.0", null),
                new ActionParamSpec("tiltDegrees", "number", "20.0", null),
                new ActionParamSpec("mode", "string", "inward", null),
                new ActionParamSpec("rotationVariation", "number", "7.0", null),
                new ActionParamSpec("inwardPull", "number", "0.08", null),
                new ActionParamSpec("scaleByActorDistance", "boolean", "false", null),
                new ActionParamSpec("actorMinDistance", "number", "1.5", null),
                new ActionParamSpec("actorMaxDistance", "number", "4.0", null),
                new ActionParamSpec("distanceMinScale", "number", "0.4", null),
                new ActionParamSpec("distanceMaxScale", "number", "1.6", null),
                new ActionParamSpec("waveTicks", "integer", "3", null),
                new ActionParamSpec("duration", "integer", "26", null),
                new ActionParamSpec("inTicks", "integer", "4", null),
                new ActionParamSpec("holdTicks", "integer", "8", null),
                new ActionParamSpec("fadeOutTicks", "integer", "14", null)
        ));
    }

    private static void registerParserHints() {
        CombatSoundHelper.registerSoundParameterKeys();
        ResourceHelper.registerDatapackScanDirs(
                "ultimates", "abilities", "augments", "artifacts",
                "combat_items", "fightstyles", "moves",
                "weapon_vfx", "mob_modifiers"
        );
        ScriptStatementParser.registerScriptRefParamKeys(
                "weaponVfx", "weapon_vfx", "vfx", "envelopment",
                "attack", "attack_crit", "style", "fightstyle",
                "channels", "ability", "ultimate",
                "resource", "costResource"
        );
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
        HnsAnnotationManager.registerAnnotatedClass(
                ApplyToConfig.class,
                AttributesComponent.class,
                AbilitiesComponent.class,
                SingleAbilityComponent.class,
                TooltipComponent.class,
                WeaponHandlingComponent.class,
                HitboxComponent.class,
                ProgressionScalingComponent.class,
                SynergiesComponent.class,
                VisualTransformComponent.class,
                AugmentVisualsComponent.class,
                AbilityActivationComponent.class,
                AbilityHudComponent.class,
                TrailExtrasComponent.class,
                MobStancesComponent.class,
                MobPerceptionComponent.class,
                MobCombatComponent.class
        );
    }

    private static void registerDomains() {
        registerDomain(AnimatableChannelProfile.class, HnsCombatDomainSync.CATEGORY_VFX_CHANNELS,
                () -> AnimatableChannelLoader.INSTANCE, HnsCombatDomainSync::applyVfxChannels);
        registerDomain(CombatResourceDefinition.class, HnsCombatDomainSync.CATEGORY_RESOURCES,
                () -> CombatResourceDefinitionLoader.INSTANCE, HnsCombatDomainSync::applyResources);
        registerDomain(CombatItem.class, HnsCombatDomainSync.CATEGORY_COMBAT_ITEMS,
                () -> CombatItemLoader.INSTANCE, HnsCombatDomainSync::applyCombatItems);
        registerDomain(MobModifiersOverride.class, HnsCombatDomainSync.CATEGORY_MOB_MODIFIERS,
                () -> MobBehaviorOverrideLoader.INSTANCE, HnsCombatDomainSync::applyMobModifiers);
        registerDomain(MoveDefinition.class, HnsCombatDomainSync.CATEGORY_MOVES,
                () -> MoveDefinitionLoader.INSTANCE, HnsCombatDomainSync::applyMoves);
        registerDomain(FightStyle.class, HnsCombatDomainSync.CATEGORY_FIGHT_STYLES,
                () -> FightStyleLoader.INSTANCE, HnsCombatDomainSync::applyFightStyles);
        registerDomain(TrailDefinition.class, HnsCombatDomainSync.CATEGORY_WEAPON_VFX,
                () -> TrailDefinitionLoader.INSTANCE, HnsCombatDomainSync::applyWeaponVfx);
        HnsObjectRegistry.register(SoundEffectDefinition.class);
        registerDomain(PlayerVfxDefinition.class, HnsCombatDomainSync.CATEGORY_PLAYER_VFX,
                () -> PlayerVfxLoader.INSTANCE, HnsCombatDomainSync::applyPlayerVfx);
        registerDomain(WorldVfxDefinition.class, HnsCombatDomainSync.CATEGORY_WORLD_VFX,
                () -> WorldVfxLoader.INSTANCE, HnsCombatDomainSync::applyWorldVfx);
        registerDomain(RuneDefinition.class, HnsCombatDomainSync.CATEGORY_RUNES,
                () -> RuneDefinitionLoader.INSTANCE, HnsCombatDomainSync::applyRunes);
        registerDomain(ArtifactDefinition.class, HnsCombatDomainSync.CATEGORY_ARTIFACTS,
                () -> ArtifactLoader.INSTANCE, HnsCombatDomainSync::applyArtifacts);
        registerDomain(Ability.class, HnsCombatDomainSync.CATEGORY_ABILITIES,
                () -> AbilityLoader.INSTANCE, HnsCombatDomainSync::applyAbilities);
    }

    private static <T extends ScriptableObject> void registerDomain(
            Class<T> objectClass,
            String syncCategory,
            Supplier<HnsScriptReloadListener> loaderSupplier,
            Consumer<ScriptSyncHelper.CategorySyncData> syncApplier
    ) {
        HnsAnnotationManager.registerAnnotatedClass(objectClass);
        HnsObjectSchema<T> schema = HnsObjectSchema.of(objectClass);
        ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                schema.getCanonicalRootType(),
                syncCategory,
                schema.getCapability(),
                loaderSupplier,
                syncApplier,
                schema.getSyncOrder()
        ));
    }
}
