package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import org.jetbrains.annotations.Nullable;

/**
 * Component configuring optional Combat HUD visibility, contextual replacement,
 * keybind badge display, and variable-backed cooldown tracking for any {@link Ability}.
 * Strict {@code hud { ... }} root block only.
 */
@HnsComponent(
        value = "hud",
        targets = {Ability.class},
        scope = PropertyScope.ROOT_ONLY
)
public class AbilityHudComponent implements ScriptComponent {

    @HnsProperty("showInHud")
    private boolean showInHud = true;

    @HnsProperty("when")
    private String condition = "always";

    @Nullable
    @HnsProperty("activeAttackTag")
    private String activeAttackTag = null;

    @Nullable
    @HnsProperty("replaces")
    private String replacesSlot = null;

    @Nullable
    @HnsProperty("showKeybind")
    private Boolean showKeybind = null;

    @Nullable
    @HnsProperty("cooldownVar")
    private String cooldownVar = null;

    @Nullable
    @HnsProperty("cooldownParam")
    private String cooldownParam = null;

    @Nullable
    @HnsProperty(value = "hudIcon", assetRef = true)
    private String hudIcon = null;

    public AbilityHudComponent() {
    }

    @Override
    public String getComponentId() {
        return "hud";
    }

    @HnsPostLoad
    private void normalize() {
        if (this.condition == null || this.condition.isBlank()) {
            this.condition = "always";
        } else {
            this.condition = this.condition.trim();
        }
        this.activeAttackTag = blankToNull(this.activeAttackTag);
        this.replacesSlot = blankToNull(this.replacesSlot);
        this.cooldownVar = blankToNull(this.cooldownVar);
        this.cooldownParam = blankToNull(this.cooldownParam);
        this.hudIcon = blankToNull(this.hudIcon);
    }

    @Nullable
    private static String blankToNull(@Nullable String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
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
     * defaulting to {@code !ability.isPassive()} when not explicitly configured.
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
}
