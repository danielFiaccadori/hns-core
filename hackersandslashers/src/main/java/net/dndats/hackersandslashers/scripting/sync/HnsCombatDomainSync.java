package net.dndats.hackersandslashers.scripting.sync;

import com.google.gson.JsonObject;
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
import net.dndats.hackersandslashers.scripting.script_classes.AnimatableChannelProfile;
import net.dndats.hackersandslashers.scripting.script_classes.ArtifactDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.PlayerVfxDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WorldVfxDefinition;
import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper.CategorySyncData;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class HnsCombatDomainSync {

    public static final String CATEGORY_RESOURCES = "resources";
    public static final String CATEGORY_COMBAT_ITEMS = "combat_items";
    public static final String CATEGORY_FIGHT_STYLES = "fightstyles";
    public static final String CATEGORY_ABILITIES = "abilities";
    public static final String CATEGORY_RUNES = "runes";
    public static final String CATEGORY_ARTIFACTS = "artifacts";
    public static final String CATEGORY_VFX_CHANNELS = "vfx_channels";
    public static final String CATEGORY_WEAPON_VFX = "weapon_vfx";
    public static final String CATEGORY_PLAYER_VFX = "player_vfx";
    public static final String CATEGORY_WORLD_VFX = "world_vfx";
    public static final String CATEGORY_MOVES = "moves";
    public static final String CATEGORY_MOB_MODIFIERS = "mob_modifiers";

    private HnsCombatDomainSync() {
    }

    public static void applyCombatItems(CategorySyncData data) {
        applySchemaMap(CombatItem.class, data, CombatItemLoader.INSTANCE.items, false);
    }

    public static void applyFightStyles(CategorySyncData data) {
        applySchemaMap(FightStyle.class, data, FightStyleLoader.INSTANCE.fightStyles, true);
    }

    public static void applyAbilities(CategorySyncData data) {
        if (data == null) {
            return;
        }
        AbilityLoader.INSTANCE.abilities.clear();
        AbilityLoader.INSTANCE.loadBuiltinFallbackAbilities();
        ScriptSyncHelper.forEachEntry(data,
                (id, parsed) -> AbilityLoader.INSTANCE.registerAbility(
                        AbilityLoader.createAbility(parsed.rootObject(), parsed, id))
        );
    }

    public static void applyPlayerVfx(CategorySyncData data) {
        applySchemaMap(PlayerVfxDefinition.class, data, PlayerVfxLoader.INSTANCE.playerVfx, true);
    }

    public static void applyWorldVfx(CategorySyncData data) {
        applySchemaMap(WorldVfxDefinition.class, data, WorldVfxLoader.INSTANCE.worldVfx, true);
    }

    public static void applyRunes(CategorySyncData data) {
        if (data == null) {
            return;
        }
        Set<ResourceLocation> syncedIds = new HashSet<>();
        HnsObjectSchema<RuneDefinition> schema = HnsObjectSchema.of(RuneDefinition.class);
        ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
            syncedIds.add(id);
            RuneDefinition target = RuneDefinitionLoader.INSTANCE.runes.get(id);
            if (target != null) {
                target.populateFromParsedScript(parsed);
            } else {
                target = schema.fromParsedScript(parsed, id);
                RuneDefinitionLoader.INSTANCE.runes.put(id, target);
            }
            target.setItemTexture(RuneDefinitionLoader.resolveSyncedAssetPath(parsed, id, target.itemTexture()));
            target.setRuneTooltipNameDecorator(
                    RuneDefinitionLoader.resolveSyncedAssetPath(parsed, id, target.runeTooltipNameDecorator())
            );
        });
        RuneDefinitionLoader.INSTANCE.runes.keySet().retainAll(syncedIds);
    }

    public static void applyArtifacts(CategorySyncData data) {
        applySchemaMap(ArtifactDefinition.class, data, ArtifactLoader.INSTANCE.artifacts, true);
    }

    public static void applyWeaponVfx(CategorySyncData data) {
        applySchemaMap(TrailDefinition.class, data, TrailDefinitionLoader.INSTANCE.trails, true);
    }

    public static void applyMoves(CategorySyncData data) {
        applySchemaMap(MoveDefinition.class, data, MoveDefinitionLoader.INSTANCE.moves, true);
    }

    public static void applyMobModifiers(CategorySyncData data) {
        if (data == null) {
            return;
        }
        Map<ResourceLocation, MobModifiersOverride> loaded = new HashMap<>();
        applySchemaMap(MobModifiersOverride.class, data, loaded, true);
        MobBehaviorOverrideLoader.INSTANCE.replaceAll(loaded);
    }

    public static void applyResources(CategorySyncData data) {
        Map<ResourceLocation, CombatResourceDefinition> loaded = new HashMap<>();
        if (data != null) {
            HnsObjectSchema<CombatResourceDefinition> schema = HnsObjectSchema.of(CombatResourceDefinition.class);
            ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
                CombatResourceDefinition def = schema.fromParsedScript(parsed, id);
                if (def != null && def.getId() != null) {
                    loaded.put(def.getId(), def);
                }
            });
        }
        CombatResourceDefinitionLoader.INSTANCE.replaceAll(loaded);
    }

    public static void applyVfxChannels(CategorySyncData data) {
        Map<ResourceLocation, AnimatableChannelProfile> loaded = new HashMap<>();
        AnimatableChannelLoader.preloadBuiltins(loaded);
        if (data != null) {
            HnsObjectSchema<AnimatableChannelProfile> schema = HnsObjectSchema.of(AnimatableChannelProfile.class);
            ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
                JsonObject obj = parsed.rootObject();
                ResourceLocation profileId = AnimatableChannelLoader.resolveProfileId(id, obj);
                loaded.put(profileId, schema.fromParsedScript(parsed, profileId));
            });
        }
        HnsScriptReloadListener.replaceMapContents(AnimatableChannelLoader.INSTANCE.profiles, loaded);
    }

    private static <T extends ScriptableObject> void applySchemaMap(
            Class<T> type,
            CategorySyncData data,
            Map<ResourceLocation, T> target,
            boolean forceEntryId
    ) {
        if (data == null) {
            return;
        }
        target.clear();
        HnsObjectSchema<T> schema = HnsObjectSchema.of(type);
        ScriptSyncHelper.forEachEntry(data,
                (id, parsed) -> putSyncedEntry(target, id, schema.fromParsedScript(parsed, id), forceEntryId)
        );
    }

    private static <T extends ScriptableObject> void putSyncedEntry(
            Map<ResourceLocation, T> target,
            ResourceLocation id,
            T instance,
            boolean forceEntryId
    ) {
        if (instance == null) {
            return;
        }
        if (forceEntryId || instance.getId() == null) {
            instance.setId(id);
        }
        target.put(id, instance);
    }
}
