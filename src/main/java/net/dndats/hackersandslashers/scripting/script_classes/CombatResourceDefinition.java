package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.scripting.script_classes.ScriptLibrary;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.components.ResourceHudConfig;
import net.dndats.hnscript.scripting.components.SetupValidator;
import net.dndats.hackersandslashers.scripting.enums.ResourceHudType;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Data-driven {@code resource { ... }} definition loaded from {@code data/<ns>/resources/*.hns}.
 * Configures built-in resource overrides (such as {@code hackersandslashers:energy} and
 * {@code hackersandslashers:style}), cross-mod {@code redirectTo} rules, or brand new custom pools.
 */
public class CombatResourceDefinition extends ScriptableObject {

    /**
     * Passive regeneration settings extracted from a resource's {@code regeneration { ... }} block.
     */
    public record RegenerationConfig(
            double amount,
            @Nullable ResourceLocation intervalAttribute,
            int defaultIntervalTicks,
            int delayAfterUseTicks,
            int minFoodLevel,
            boolean pauseWhileDefending,
            boolean pauseWhileCharging,
            List<ResourceLocation> pauseOnEffects
    ) {
        public static RegenerationConfig disabled() {
            return new RegenerationConfig(0.0, null, 20, 0, 0, false, false, List.of());
        }
    }

    private List<String> aliases = List.of();
    private boolean enabled = true;
    private double max = 10.0;
    private double initial = 10.0;
    private double decayPerSecond = 0.0;
    private int decayDelayTicks = 0;
    @Nullable
    private String redirectTo = null;
    @Nullable
    private String mirrorOf = null;
    private double conversionScale = 1.0;
    private boolean hideDefaultHud = false;
    private RegenerationConfig regeneration = RegenerationConfig.disabled();
    private JsonObject hudConfig = new JsonObject();
    private ResourceHudConfig hudSpec = ResourceHudConfig.none();

    public CombatResourceDefinition() {
        super();
    }

    public CombatResourceDefinition(ResourceLocation id) {
        super(id);
    }

    @Override
    public ScriptEventCapability getEventCapability() {
        return ScriptEventCapability.COMBAT_AND_VISUAL;
    }

    public List<String> getAliases() {
        return this.aliases;
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    public double getMax() {
        return this.max;
    }

    public double getInitial() {
        return this.initial;
    }

    public double getDecayPerSecond() {
        return this.decayPerSecond;
    }

    public int getDecayDelayTicks() {
        return this.decayDelayTicks;
    }

    @Nullable
    public String getRedirectTo() {
        return this.redirectTo;
    }

    @Nullable
    public String getMirrorOf() {
        return this.mirrorOf;
    }

    public double getConversionScale() {
        return this.conversionScale;
    }

    public boolean isHideDefaultHud() {
        return this.hideDefaultHud;
    }

    public RegenerationConfig getRegeneration() {
        return this.regeneration;
    }

    public JsonObject getHudConfig() {
        return this.hudConfig != null ? this.hudConfig : new JsonObject();
    }

    public ResourceHudConfig getHudSpec() {
        return this.hudSpec != null ? this.hudSpec : ResourceHudConfig.none();
    }

    @Nullable
    public static CombatResourceDefinition fromParsedScript(@Nullable ParsedHnsScript parsed, @Nullable ResourceLocation fallbackId) {
        if (parsed == null) {
            return null;
        }
        CombatResourceDefinition def = fromJson(parsed.rootObject(), fallbackId);
        def.populateFromParsedScript(parsed);
        return def;
    }

    public static CombatResourceDefinition fromJson(JsonObject rootObj, @Nullable ResourceLocation fallbackId) {
        JsonObject setup = SetupValidator.requireSetupBlock(rootObj, "CombatResourceDefinition");
        String rawId = SetupValidator.requireNonBlankString(setup, "id", "CombatResourceDefinition");
        String defaultNs = fallbackId != null ? fallbackId.getNamespace() : HackersAndSlashers.MODID;
        ResourceLocation id = resolveResourceLocation(rawId, defaultNs);

        CombatResourceDefinition def = new CombatResourceDefinition(id);
        def.aliases = Collections.unmodifiableList(readAliases(setup, rootObj));
        def.enabled = readBoolean(true, setup, rootObj, "enabled");
        def.max = Math.max(0.0, readDouble(10.0, setup, rootObj, "max", "maxValue"));
        def.initial = Math.max(0.0, Math.min(def.max, readDouble(def.max, setup, rootObj, "initial", "initialValue")));
        def.decayPerSecond = Math.max(0.0, readDouble(0.0, setup, rootObj, "decayPerSecond", "decay_per_second"));
        def.decayDelayTicks = Math.max(0, readInt(0, setup, rootObj, "decayDelayTicks", "decay_delay_ticks"));
        def.redirectTo = readOptionalString(setup, rootObj, "redirectTo", "redirect_to");
        def.mirrorOf = readOptionalString(setup, rootObj, "mirrorOf", "mirror_of");
        double scale = readDouble(1.0, setup, rootObj, "conversionScale", "conversion_scale");
        def.conversionScale = (Double.isFinite(scale) && scale > 0.0) ? scale : 1.0;
        def.hideDefaultHud = readBoolean(false, setup, rootObj, "hideDefaultHud", "hide_default_hud");

        if (rootObj.has("regeneration") && rootObj.get("regeneration").isJsonObject()) {
            def.regeneration = parseRegeneration(rootObj.getAsJsonObject("regeneration"));
        }
        boolean isEnergy = "hackersandslashers:energy".equalsIgnoreCase(id.toString());
        ResourceHudType fallbackHudType = isEnergy ? ResourceHudType.PILLS : ResourceHudType.NONE;
        int defaultOrder = isEnergy ? 0 : 10;
        if (rootObj.has("hud") && rootObj.get("hud").isJsonObject()) {
            def.hudConfig = rootObj.getAsJsonObject("hud").deepCopy();
            def.hudSpec = ResourceHudConfig.fromJson(
                    def.hudConfig,
                    isEnergy ? ResourceHudType.PILLS : ResourceHudType.BAR,
                    defaultOrder
            );
        } else {
            def.hudSpec = ResourceHudConfig.fromJson(null, fallbackHudType, defaultOrder);
        }
        def.parseEventsFromJson(rootObj);
        return def;
    }

    public static ResourceLocation resolveResourceLocation(String rawId, String defaultNamespace) {
        String clean = rawId.trim();
        if (!clean.contains(":")) {
            clean = defaultNamespace + ":" + clean;
        }
        ResourceLocation parsed = ResourceLocation.tryParse(clean);
        if (parsed != null) {
            return parsed;
        }
        return ScriptLibrary.resolveCanonicalResourceId(rawId, defaultNamespace);
    }

    private static RegenerationConfig parseRegeneration(JsonObject regen) {
        double amount = Math.max(0.0, readDouble(0.0, regen, null, "amount"));
        String attrStr = readOptionalString(regen, null, "intervalAttribute", "interval_attribute");
        ResourceLocation attrId = (attrStr != null && !attrStr.isBlank()) ? ResourceLocation.tryParse(attrStr.trim()) : null;
        int intervalTicks = Math.max(1, readInt(20, regen, null, "defaultIntervalTicks", "default_interval_ticks", "intervalTicks"));
        int delayAfterUse = Math.max(0, readInt(0, regen, null, "delayAfterUseTicks", "delay_after_use_ticks"));
        int minFood = Math.max(0, readInt(0, regen, null, "minFoodLevel", "min_food_level"));
        boolean pauseDefend = readBoolean(false, regen, null, "pauseWhileDefending", "pause_while_defending");
        boolean pauseCharge = readBoolean(false, regen, null, "pauseWhileCharging", "pause_while_charging");

        List<ResourceLocation> effects = new ArrayList<>();
        JsonElement effectsElem = regen.has("pauseOnEffects") ? regen.get("pauseOnEffects")
                : (regen.has("pause_on_effects") ? regen.get("pause_on_effects") : null);
        if (effectsElem != null && effectsElem.isJsonArray()) {
            for (JsonElement el : effectsElem.getAsJsonArray()) {
                if (el != null && el.isJsonPrimitive()) {
                    ResourceLocation loc = ResourceLocation.tryParse(el.getAsString().trim());
                    if (loc != null) {
                        effects.add(loc);
                    }
                }
            }
        }
        return new RegenerationConfig(
                amount,
                attrId,
                intervalTicks,
                delayAfterUse,
                minFood,
                pauseDefend,
                pauseCharge,
                Collections.unmodifiableList(effects)
        );
    }

    private static List<String> readAliases(JsonObject setup, JsonObject root) {
        JsonElement elem = setup != null && setup.has("aliases") ? setup.get("aliases")
                : (root != null && root.has("aliases") ? root.get("aliases") : null);
        if (elem == null) {
            return List.of();
        }
        List<String> list = new ArrayList<>();
        if (elem.isJsonArray()) {
            JsonArray arr = elem.getAsJsonArray();
            for (JsonElement item : arr) {
                if (item != null && item.isJsonPrimitive()) {
                    String val = item.getAsString().trim();
                    if (!val.isBlank()) {
                        list.add(val);
                    }
                }
            }
        } else if (elem.isJsonPrimitive()) {
            String val = elem.getAsString().trim();
            if (!val.isBlank()) {
                list.add(val);
            }
        }
        return list;
    }

    @Nullable
    private static String readOptionalString(@Nullable JsonObject primary, @Nullable JsonObject secondary, String... keys) {
        for (String key : keys) {
            JsonElement elem = find(primary, secondary, key);
            if (elem != null && elem.isJsonPrimitive()) {
                String value = elem.getAsString();
                if (value != null && !value.isBlank()) {
                    return value.trim();
                }
            }
        }
        return null;
    }

    private static double readDouble(double fallback, @Nullable JsonObject primary, @Nullable JsonObject secondary, String... keys) {
        for (String key : keys) {
            JsonElement elem = find(primary, secondary, key);
            if (elem != null && elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isNumber()) {
                return elem.getAsDouble();
            }
        }
        return fallback;
    }

    private static int readInt(int fallback, @Nullable JsonObject primary, @Nullable JsonObject secondary, String... keys) {
        for (String key : keys) {
            JsonElement elem = find(primary, secondary, key);
            if (elem != null && elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isNumber()) {
                return elem.getAsInt();
            }
        }
        return fallback;
    }

    private static boolean readBoolean(boolean fallback, @Nullable JsonObject primary, @Nullable JsonObject secondary, String... keys) {
        for (String key : keys) {
            JsonElement elem = find(primary, secondary, key);
            if (elem != null && elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isBoolean()) {
                return elem.getAsBoolean();
            }
        }
        return fallback;
    }

    @Nullable
    private static JsonElement find(@Nullable JsonObject primary, @Nullable JsonObject secondary, String key) {
        if (primary != null && primary.has(key) && !primary.get(key).isJsonNull()) {
            return primary.get(key);
        }
        if (secondary != null && secondary.has(key) && !secondary.get(key).isJsonNull()) {
            return secondary.get(key);
        }
        return null;
    }
}
