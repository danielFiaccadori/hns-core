package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.ResourceHudConfig;
import net.dndats.hackersandslashers.scripting.enums.ResourceHudType;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.script_classes.ScriptLibrary;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Data-driven {@code resource { ... }} definition loaded from {@code data/<ns>/scripts/resources/*.hns}.
 * Configures built-in resource overrides (such as {@code hackersandslashers:energy} and
 * {@code hackersandslashers:style}), cross-mod {@code redirectTo} rules, or brand new custom pools.
 */
@HnsObject(
        value = "resource",
        aliases = {"resources", "combat_resource", "combat_resources"},
        directory = "scripts/resources",
        capability = ScriptEventCapability.COMBAT_AND_VISUAL,
        syncOrder = 20,
        requireSetupBlock = true,
        requireSetupId = true
)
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

    @HnsProperty("aliases")
    private List<String> aliases = new ArrayList<>();

    @HnsProperty("enabled")
    private boolean enabled = true;

    @HnsProperty(value = "max", aliases = {"maxValue"}, defaultDouble = 10.0)
    private double max = 10.0;

    @HnsProperty(value = "initial", aliases = {"initialValue"})
    private double initial = Double.NaN;

    @HnsProperty(value = "decayPerSecond", aliases = {"decay_per_second"})
    private double decayPerSecond = 0.0;

    @HnsProperty(value = "decayDelayTicks", aliases = {"decay_delay_ticks"})
    private int decayDelayTicks = 0;

    @Nullable
    @HnsProperty(value = "redirectTo", aliases = {"redirect_to"})
    private String redirectTo = null;

    @Nullable
    @HnsProperty(value = "mirrorOf", aliases = {"mirror_of"})
    private String mirrorOf = null;

    @HnsProperty(value = "conversionScale", aliases = {"conversion_scale"})
    private double conversionScale = 1.0;

    @HnsProperty(value = "hideDefaultHud", aliases = {"hide_default_hud"})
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

    @HnsPostLoad
    private void finalizeResourceDefinition(JsonObject rootObj) {
        List<String> cleanAliases = new ArrayList<>();
        if (this.aliases != null) {
            for (String alias : this.aliases) {
                if (alias != null && !alias.isBlank()) {
                    cleanAliases.add(alias.trim());
                }
            }
        }
        this.aliases = Collections.unmodifiableList(cleanAliases);
        this.max = Math.max(0.0, this.max);
        this.initial = Double.isNaN(this.initial)
                ? this.max
                : Math.max(0.0, Math.min(this.max, this.initial));
        this.decayPerSecond = Math.max(0.0, this.decayPerSecond);
        this.decayDelayTicks = Math.max(0, this.decayDelayTicks);
        this.redirectTo = (this.redirectTo != null && !this.redirectTo.isBlank()) ? this.redirectTo.trim() : null;
        this.mirrorOf = (this.mirrorOf != null && !this.mirrorOf.isBlank()) ? this.mirrorOf.trim() : null;
        if (!Double.isFinite(this.conversionScale) || this.conversionScale <= 0.0) {
            this.conversionScale = 1.0;
        }

        if (rootObj != null && rootObj.has("regeneration") && rootObj.get("regeneration").isJsonObject()) {
            this.regeneration = parseRegeneration(rootObj.getAsJsonObject("regeneration"));
        }

        boolean isEnergy = this.id != null && "hackersandslashers:energy".equalsIgnoreCase(this.id.toString());
        ResourceHudType fallbackHudType = isEnergy ? ResourceHudType.PILLS : ResourceHudType.NONE;
        int defaultOrder = isEnergy ? 0 : 10;
        if (rootObj != null && rootObj.has("hud") && rootObj.get("hud").isJsonObject()) {
            this.hudConfig = rootObj.getAsJsonObject("hud").deepCopy();
            this.hudSpec = ResourceHudConfig.fromHudObject(
                    this.hudConfig,
                    isEnergy ? ResourceHudType.PILLS : ResourceHudType.BAR,
                    defaultOrder
            );
        } else {
            this.hudSpec = ResourceHudConfig.fromHudObject(null, fallbackHudType, defaultOrder);
        }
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
