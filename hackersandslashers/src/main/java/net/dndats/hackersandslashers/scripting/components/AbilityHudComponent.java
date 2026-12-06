package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import org.jetbrains.annotations.Nullable;

/**
 * Component configuring optional Combat HUD visibility, contextual replacement,
 * keybind badge display, and variable-backed cooldown tracking for any {@link Ability}.
 */
@HnsComponent(
        value = "hud",
        aliases = {"combat_hud", "hudSlot", "hud_slot"},
        targets = {Ability.class},
        rootLevel = true,
        scope = PropertyScope.SETUP_THEN_ROOT,
        presenceKeys = {
                "when", "condition", "visibleWhen", "visible_when",
                "activeAttackTag", "active_attack_tag", "duringAttackTag", "during_attack_tag",
                "replaces", "replacesSlot", "replaces_slot",
                "showInHud", "show_in_hud",
                "showKeybind", "show_keybind",
                "cooldownVar", "cooldown_var", "cooldownSource", "cooldown_source",
                "cooldownParam", "cooldown_param",
                "hudIcon", "hud_icon"
        }
)
public class AbilityHudComponent implements ScriptComponent {

    private boolean showInHud = true;
    private String condition = "always";
    @Nullable
    private String activeAttackTag = null;
    @Nullable
    private String replacesSlot = null;
    @Nullable
    private Boolean showKeybind = null;
    @Nullable
    private String cooldownVar = null;
    @Nullable
    private String cooldownParam = null;
    @Nullable
    private String hudIcon = null;

    public AbilityHudComponent() {
    }

    @Override
    public String getComponentId() {
        return "ability_hud";
    }

    @HnsPostLoad
    private void onLoad(@Nullable ScriptableObject owner, @Nullable JsonObject rootJson) {
        if (rootJson == null) {
            return;
        }
        JsonObject hudObj = getObject(rootJson, "hud", "combat_hud", "hudSlot", "hud_slot");
        JsonObject setupObj = rootJson.has("setup") && rootJson.get("setup").isJsonObject()
                ? rootJson.getAsJsonObject("setup")
                : null;

        this.showInHud = readBoolean(true, hudObj, setupObj, rootJson, "showInHud", "show_in_hud");
        String parsedCondition = readString(hudObj, setupObj, rootJson, "when", "condition", "visibleWhen", "visible_when");
        this.condition = parsedCondition != null ? parsedCondition : "always";
        this.activeAttackTag = readString(hudObj, setupObj, rootJson, "activeAttackTag", "active_attack_tag", "duringAttackTag", "during_attack_tag");
        this.replacesSlot = readString(hudObj, setupObj, rootJson, "replaces", "replacesSlot", "replaces_slot");
        this.showKeybind = readNullableBoolean(hudObj, setupObj, rootJson, "showKeybind", "show_keybind");
        this.cooldownVar = readString(hudObj, setupObj, rootJson, "cooldownVar", "cooldown_var", "cooldownSource", "cooldown_source");
        this.cooldownParam = readString(hudObj, setupObj, rootJson, "cooldownParam", "cooldown_param");
        this.hudIcon = readString(hudObj, setupObj, rootJson, "hudIcon", "hud_icon");
    }

    public boolean isShowInHud() {
        return this.showInHud;
    }

    public String getCondition() {
        return this.condition;
    }

    @Nullable
    public String getActiveAttackTag() {
        return this.activeAttackTag;
    }

    @Nullable
    public String getReplacesSlot() {
        return this.replacesSlot;
    }

    /**
     * Resolves whether a keybind badge should be shown under this HUD slot,
     * falling back to {@code !ability.isPassive()} when not explicitly configured.
     *
     * @param ability Owning ability instance.
     * @return {@code true} if a keybind badge should render.
     */
    public boolean shouldShowKeybind(Ability ability) {
        if (this.showKeybind != null) {
            return this.showKeybind;
        }
        return ability != null && !ability.isPassive();
    }

    @Nullable
    public String getCooldownVar() {
        return this.cooldownVar;
    }

    @Nullable
    public String getCooldownParam() {
        return this.cooldownParam;
    }

    @Nullable
    public String getHudIcon() {
        return this.hudIcon;
    }

    @Nullable
    private static JsonObject getObject(JsonObject root, String... keys) {
        for (String key : keys) {
            if (root.has(key) && root.get(key).isJsonObject()) {
                return root.getAsJsonObject(key);
            }
        }
        return null;
    }

    @Nullable
    private static String readString(@Nullable JsonObject first, @Nullable JsonObject second, JsonObject third, String... keys) {
        for (String key : keys) {
            JsonElement elem = findElement(first, second, third, key);
            if (elem != null && elem.isJsonPrimitive()) {
                String value = elem.getAsString();
                if (value != null && !value.isBlank()) {
                    return value.trim();
                }
            }
        }
        return null;
    }

    private static boolean readBoolean(boolean fallback, @Nullable JsonObject first, @Nullable JsonObject second, JsonObject third, String... keys) {
        Boolean value = readNullableBoolean(first, second, third, keys);
        return value != null ? value : fallback;
    }

    @Nullable
    private static Boolean readNullableBoolean(@Nullable JsonObject first, @Nullable JsonObject second, JsonObject third, String... keys) {
        for (String key : keys) {
            JsonElement elem = findElement(first, second, third, key);
            if (elem != null && elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isBoolean()) {
                return elem.getAsBoolean();
            }
        }
        return null;
    }

    @Nullable
    private static JsonElement findElement(@Nullable JsonObject first, @Nullable JsonObject second, @Nullable JsonObject third, String key) {
        if (first != null && first.has(key) && !first.get(key).isJsonNull()) {
            return first.get(key);
        }
        if (second != null && second.has(key) && !second.get(key).isJsonNull()) {
            return second.get(key);
        }
        if (third != null && third.has(key) && !third.get(key).isJsonNull()) {
            return third.get(key);
        }
        return null;
    }
}
