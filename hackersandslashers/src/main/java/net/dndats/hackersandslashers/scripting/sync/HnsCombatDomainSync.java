package net.dndats.hackersandslashers.scripting.sync;

import net.dndats.hackersandslashers.scripting.sync.HnsCombatDomainSync;

import com.google.gson.JsonObject;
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
import net.dndats.hackersandslashers.scripting.script_classes.AnimatableChannelProfile;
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
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper.CategorySyncData;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Hackers 'n Slashers domain-specific sync handlers and category keys plugged into
 * HnScript's {@link ScriptSyncHelper} during engine bootstrap.
 */
public final class HnsCombatDomainSync {

    public static final String CATEGORY_RESOURCES = "resources";
    public static final String CATEGORY_COMBAT_ITEMS = "combat_items";
    public static final String CATEGORY_FIGHT_STYLES = "fightstyles";
    public static final String CATEGORY_ABILITIES = "abilities";
    public static final String CATEGORY_RUNES = "runes";
    public static final String CATEGORY_VFX_CHANNELS = "vfx_channels";
    public static final String CATEGORY_WEAPON_VFX = "weapon_vfx";
    public static final String CATEGORY_PLAYER_VFX = "player_vfx";
    public static final String CATEGORY_WORLD_VFX = "world_vfx";
    public static final String CATEGORY_MOVES = "moves";
    public static final String CATEGORY_MOB_MODIFIERS = "mob_modifiers";

    private HnsCombatDomainSync() {
    }

    public static void applyCombatItems(CategorySyncData data) {
        if (data == null) {
            return;
        }
        CombatItemLoader.INSTANCE.items.clear();
        ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
            CombatItem item = CombatItem.fromJson(parsed.rootObject());
            item.populateFromParsedScript(parsed);
            CombatItemLoader.INSTANCE.items.put(id, item);
        }, (id, json) -> {
            CombatItem item = CombatItem.fromJson(json);
            CombatItemLoader.INSTANCE.items.put(id, item);
        });
    }

    public static void applyFightStyles(CategorySyncData data) {
        if (data == null) {
            return;
        }
        FightStyleLoader.INSTANCE.fightStyles.clear();
        ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
            FightStyle style = FightStyle.fromJson(parsed.rootObject());
            style.setId(id);
            style.populateFromParsedScript(parsed);
            FightStyleLoader.INSTANCE.fightStyles.put(id, style);
        }, (id, json) -> {
            FightStyle style = FightStyle.fromJson(json);
            style.setId(id);
            FightStyleLoader.INSTANCE.fightStyles.put(id, style);
        });
    }

    public static void applyAbilities(CategorySyncData data) {
        if (data == null) {
            return;
        }
        AbilityLoader.INSTANCE.abilities.clear();
        AbilityLoader.INSTANCE.loadBuiltinFallbackAbilities();
        ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
            Ability ability = AbilityLoader.createAbility(parsed.rootObject(), parsed, id);
            AbilityLoader.INSTANCE.registerAbility(ability);
        }, (id, json) -> {
            Ability ability = AbilityLoader.createAbility(json, null, id);
            AbilityLoader.INSTANCE.registerAbility(ability);
        });
    }

    public static void applyPlayerVfx(CategorySyncData data) {
        if (data == null) {
            return;
        }
        PlayerVfxLoader.INSTANCE.playerVfx.clear();
        ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
            PlayerVfxDefinition def = PlayerVfxDefinition.fromJson(id, parsed.rootObject());
            def.setId(id);
            def.populateFromParsedScript(parsed);
            PlayerVfxLoader.INSTANCE.playerVfx.put(id, def);
        }, (id, json) -> {
            PlayerVfxDefinition def = PlayerVfxDefinition.fromJson(id, json);
            def.setId(id);
            PlayerVfxLoader.INSTANCE.playerVfx.put(id, def);
        });
    }

    public static void applyWorldVfx(CategorySyncData data) {
        if (data == null) {
            return;
        }
        WorldVfxLoader.INSTANCE.worldVfx.clear();
        ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
            WorldVfxDefinition def = WorldVfxDefinition.fromJson(id, parsed.rootObject());
            def.setId(id);
            def.populateFromParsedScript(parsed);
            WorldVfxLoader.INSTANCE.worldVfx.put(id, def);
        }, (id, json) -> {
            WorldVfxDefinition def = WorldVfxDefinition.fromJson(id, json);
            def.setId(id);
            WorldVfxLoader.INSTANCE.worldVfx.put(id, def);
        });
    }

    public static void applyRunes(CategorySyncData data) {
        if (data == null) {
            return;
        }
        Set<ResourceLocation> syncedIds = new HashSet<>();
        ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
            syncedIds.add(id);
            RuneDefinition existing = RuneDefinitionLoader.INSTANCE.runes.get(id);
            if (existing != null) {
                existing.populateFromParsedScript(parsed);
            } else {
                RuneDefinition def = RuneDefinition.fromJson(id, parsed.rootObject());
                def.populateFromParsedScript(parsed);
                RuneDefinitionLoader.INSTANCE.runes.put(id, def);
            }
        }, (id, json) -> {
            syncedIds.add(id);
            if (!RuneDefinitionLoader.INSTANCE.runes.containsKey(id)) {
                RuneDefinition def = RuneDefinition.fromJson(id, json);
                RuneDefinitionLoader.INSTANCE.runes.put(id, def);
            }
        });
        RuneDefinitionLoader.INSTANCE.runes.keySet().retainAll(syncedIds);
    }

    public static void applyWeaponVfx(CategorySyncData data) {
        if (data == null) {
            return;
        }
        TrailDefinitionLoader.INSTANCE.trails.clear();
        ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
            TrailDefinition def = TrailDefinition.fromJson(parsed.rootObject());
            def.setId(id);
            def.populateFromParsedScript(parsed);
            TrailDefinitionLoader.INSTANCE.trails.put(id, def);
        }, (id, json) -> {
            TrailDefinition def = TrailDefinition.fromJson(json);
            def.setId(id);
            TrailDefinitionLoader.INSTANCE.trails.put(id, def);
        });
    }

    public static void applyMoves(CategorySyncData data) {
        if (data == null) {
            return;
        }
        MoveDefinitionLoader.INSTANCE.moves.clear();
        ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
            MoveDefinition move = MoveDefinition.fromJson(parsed.rootObject());
            move.setId(id);
            move.populateFromParsedScript(parsed);
            MoveDefinitionLoader.INSTANCE.moves.put(id, move);
        }, (id, json) -> {
            MoveDefinition move = MoveDefinition.fromJson(json);
            move.setId(id);
            MoveDefinitionLoader.INSTANCE.moves.put(id, move);
        });
    }

    public static void applyMobModifiers(CategorySyncData data) {
        if (data == null) {
            return;
        }
        Map<ResourceLocation, MobModifiersOverride> loaded = new HashMap<>();
        ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
            MobModifiersOverride override = MobModifiersOverride.fromJson(parsed.rootObject());
            override.setId(id);
            override.populateFromParsedScript(parsed);
            loaded.put(id, override);
        }, (id, json) -> {
            MobModifiersOverride override = MobModifiersOverride.fromJson(json);
            override.setId(id);
            loaded.put(id, override);
        });
        MobBehaviorOverrideLoader.INSTANCE.replaceAll(loaded);
    }

    public static void applyResources(CategorySyncData data) {
        Map<ResourceLocation, CombatResourceDefinition> loaded = new HashMap<>();
        if (data != null) {
            ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
                CombatResourceDefinition def = CombatResourceDefinition.fromParsedScript(parsed, id);
                if (def != null && def.getId() != null) {
                    loaded.put(def.getId(), def);
                }
            }, (id, json) -> {
                CombatResourceDefinition def = CombatResourceDefinition.fromJson(json, id);
                if (def.getId() != null) {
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
            ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
                JsonObject obj = parsed.rootObject();
                ResourceLocation profileId = AnimatableChannelLoader.resolveProfileId(id, obj);
                AnimatableChannelProfile profile = AnimatableChannelProfile.fromJson(obj);
                AnimatableChannelProfile withId = profile.getId() != null
                        ? profile
                        : new AnimatableChannelProfile(profileId.toString(), profile.getTracks());
                loaded.put(profileId, withId);
            }, (id, json) -> {
                ResourceLocation profileId = AnimatableChannelLoader.resolveProfileId(id, json);
                AnimatableChannelProfile profile = AnimatableChannelProfile.fromJson(json);
                AnimatableChannelProfile withId = profile.getId() != null
                        ? profile
                        : new AnimatableChannelProfile(profileId.toString(), profile.getTracks());
                loaded.put(profileId, withId);
            });
        }
        HnsScriptReloadListener.replaceMapContents(AnimatableChannelLoader.INSTANCE.profiles, loaded);
    }
}
