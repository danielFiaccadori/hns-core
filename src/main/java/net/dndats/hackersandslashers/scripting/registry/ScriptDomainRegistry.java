package net.dndats.hackersandslashers.scripting.registry;

import net.dndats.hackersandslashers.scripting.events.ScriptEventCapability;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
import net.dndats.hackersandslashers.scripting.loaders.CombatResourceDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.EventEmitterLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.PlayerVfxLoader;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hackersandslashers.scripting.loaders.TrailDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.WorldVfxLoader;
import net.dndats.hackersandslashers.scripting.sync.ScriptSyncHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Central declarative registry for all HnScript domains, serving as the single source of truth for:
 * <ul>
 *     <li>Root keyword canonicalization in {@code HnsExtensionParser}</li>
 *     <li>Event capability badges in {@link ScriptEventCapability}</li>
 *     <li>Datapack reload listener registration in {@code HackersAndSlashers}</li>
 *     <li>Multiplayer bundle capture and reconstruction in {@link ScriptSyncHelper}</li>
 * </ul>
 */
public final class ScriptDomainRegistry {

    private static final List<ScriptDomainDescriptor> ORDERED_DESCRIPTORS = new ArrayList<>();
    private static final Map<String, ScriptDomainDescriptor> BY_ROOT_TYPE = new LinkedHashMap<>();
    private static final Map<String, String> ALIAS_TO_CANONICAL = new LinkedHashMap<>();

    static {
        // Order matters for multiplayer sync reconstruction: libraries and VFX channels first.
        register(new ScriptDomainDescriptor(
                "library",
                ScriptSyncHelper.CATEGORY_LIBRARIES,
                Set.of("library", "libraries", "script_library", "script_libraries", "utils"),
                ScriptEventCapability.NONE,
                () -> ScriptLibraryLoader.INSTANCE,
                ScriptSyncHelper::applyLibraries
        ));
        register(new ScriptDomainDescriptor(
                "animatable_channel",
                ScriptSyncHelper.CATEGORY_VFX_CHANNELS,
                Set.of("animatablechannel", "animatable_channel", "vfx_channel", "vfx_channels", "channel_profile"),
                ScriptEventCapability.NONE,
                () -> AnimatableChannelLoader.INSTANCE,
                ScriptSyncHelper::applyVfxChannels
        ));
        register(new ScriptDomainDescriptor(
                "resource",
                ScriptSyncHelper.CATEGORY_RESOURCES,
                Set.of("resource", "resources", "combat_resource", "combat_resources"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> CombatResourceDefinitionLoader.INSTANCE,
                ScriptSyncHelper::applyResources
        ));
        register(new ScriptDomainDescriptor(
                "combat_item",
                ScriptSyncHelper.CATEGORY_COMBAT_ITEMS,
                Set.of("combat_item", "combat_items", "combat_script", "weapon_stat", "preset", "combat_scripts"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> CombatItemLoader.INSTANCE,
                ScriptSyncHelper::applyCombatItems
        ));
        register(new ScriptDomainDescriptor(
                "mob_modifiers",
                ScriptSyncHelper.CATEGORY_MOB_MODIFIERS,
                Set.of("mob_modifiers", "mob_modifier", "mob_behavior"),
                ScriptEventCapability.NONE,
                () -> MobBehaviorOverrideLoader.INSTANCE,
                ScriptSyncHelper::applyMobModifiers
        ));
        register(new ScriptDomainDescriptor(
                "move",
                ScriptSyncHelper.CATEGORY_MOVES,
                Set.of("move", "move_definition", "moves"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> MoveDefinitionLoader.INSTANCE,
                ScriptSyncHelper::applyMoves
        ));
        register(new ScriptDomainDescriptor(
                "fightstyle",
                ScriptSyncHelper.CATEGORY_FIGHT_STYLES,
                Set.of("fightstyle", "fight_style", "fightstyles"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> FightStyleLoader.INSTANCE,
                ScriptSyncHelper::applyFightStyles
        ));
        register(new ScriptDomainDescriptor(
                "weapon_vfx",
                ScriptSyncHelper.CATEGORY_WEAPON_VFX,
                Set.of("weapon_vfx"),
                ScriptEventCapability.VISUAL_ONLY,
                () -> TrailDefinitionLoader.INSTANCE,
                ScriptSyncHelper::applyWeaponVfx
        ));
        register(new ScriptDomainDescriptor(
                "player_vfx",
                ScriptSyncHelper.CATEGORY_PLAYER_VFX,
                Set.of("player_vfx"),
                ScriptEventCapability.VISUAL_ONLY,
                () -> PlayerVfxLoader.INSTANCE,
                ScriptSyncHelper::applyPlayerVfx
        ));
        register(new ScriptDomainDescriptor(
                "world_vfx",
                ScriptSyncHelper.CATEGORY_WORLD_VFX,
                Set.of("world_vfx"),
                ScriptEventCapability.VISUAL_ONLY,
                () -> WorldVfxLoader.INSTANCE,
                ScriptSyncHelper::applyWorldVfx
        ));
        register(new ScriptDomainDescriptor(
                "augment",
                ScriptSyncHelper.CATEGORY_RUNES,
                Set.of("augment", "rune", "fragment", "soul_gem", "augments"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> RuneDefinitionLoader.INSTANCE,
                ScriptSyncHelper::applyRunes
        ));
        register(new ScriptDomainDescriptor(
                "ability",
                ScriptSyncHelper.CATEGORY_ABILITIES,
                Set.of("ability", "abilities"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> AbilityLoader.INSTANCE,
                ScriptSyncHelper::applyAbilities
        ));
        register(new ScriptDomainDescriptor(
                "event_emitter",
                ScriptSyncHelper.CATEGORY_EVENT_EMITTERS,
                Set.of("event_emitter", "event_emitters", "emitter", "emitters", "global_emitter"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> EventEmitterLoader.INSTANCE,
                ScriptSyncHelper::applyEventEmitters
        ));
    }

    private ScriptDomainRegistry() {
    }

    private static void register(ScriptDomainDescriptor descriptor) {
        ORDERED_DESCRIPTORS.add(descriptor);
        BY_ROOT_TYPE.put(descriptor.canonicalRootType(), descriptor);
        for (String alias : descriptor.rootAliases()) {
            ALIAS_TO_CANONICAL.put(alias.toLowerCase(Locale.ROOT), descriptor.canonicalRootType());
        }
    }

    /**
     * Resolves a raw root block keyword to its canonical root type identifier.
     *
     * @param rawType Raw root block identifier.
     * @return Canonical root type string, or {@code null} if unrecognized.
     */
    @Nullable
    public static String canonicalizeRootType(@Nullable String rawType) {
        if (rawType == null) {
            return null;
        }
        return ALIAS_TO_CANONICAL.get(rawType.toLowerCase(Locale.ROOT));
    }

    /**
     * Resolves the {@link ScriptEventCapability} badge registered for a canonical root type.
     *
     * @param canonicalRootType Canonical root type string.
     * @return Corresponding capability badge (defaults to {@link ScriptEventCapability#COMBAT_AND_VISUAL}).
     */
    public static ScriptEventCapability getCapability(@Nullable String canonicalRootType) {
        if (canonicalRootType == null) {
            return ScriptEventCapability.COMBAT_AND_VISUAL;
        }
        ScriptDomainDescriptor descriptor = BY_ROOT_TYPE.get(canonicalRootType);
        return descriptor != null ? descriptor.capability() : ScriptEventCapability.COMBAT_AND_VISUAL;
    }

    /**
     * Returns an immutable view of all registered domain descriptors in dependency-safe sync order.
     *
     * @return Ordered list of {@link ScriptDomainDescriptor}s.
     */
    public static List<ScriptDomainDescriptor> getAllDescriptors() {
        return Collections.unmodifiableList(ORDERED_DESCRIPTORS);
    }

    /**
     * Looks up a registered domain descriptor by its canonical root type identifier.
     *
     * @param canonicalRootType Canonical root type string.
     * @return Matching descriptor, or {@code null}.
     */
    @Nullable
    public static ScriptDomainDescriptor getByRootType(@Nullable String canonicalRootType) {
        if (canonicalRootType == null) {
            return null;
        }
        return BY_ROOT_TYPE.get(canonicalRootType);
    }

    /**
     * Formats all supported canonical root type names for parser diagnostics.
     *
     * @return Comma-separated root type list.
     */
    public static String formatSupportedRootTypes() {
        return ORDERED_DESCRIPTORS.stream()
                .map(ScriptDomainDescriptor::canonicalRootType)
                .collect(Collectors.joining(", "));
    }
}

