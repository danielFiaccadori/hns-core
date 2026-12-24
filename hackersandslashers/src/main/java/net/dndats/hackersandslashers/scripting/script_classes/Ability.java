package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.AbilityActivationComponent;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hackersandslashers.utils.helper.CombatSoundHelper;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@HnsObject(value = "ability", syncOrder = 110, requireSetupId = true)
public class Ability extends CombatScriptableObject {

    public enum AbilityHudFrame {
        NONE,
        ABILITY,
        ULTIMATE
    }

    @HnsProperty(value = "type", scope = PropertyScope.SETUP_ONLY, required = true)
    protected AbilityType abilityType = null;
    @Nullable
    protected TooltipEntry tooltipEntry = null;
    @Nullable
    @HnsProperty(value = "description", scope = PropertyScope.SETUP_ONLY)
    protected TooltipEntry setupDescriptionBlock = null;
    @Nullable
    @HnsProperty(value = "icon", scope = PropertyScope.SETUP_ONLY, assetRef = true)
    protected String setupIcon = null;
    @Nullable
    @HnsProperty(value = "title", scope = PropertyScope.SETUP_ONLY)
    protected String setupTitle = null;
    @HnsProperty(value = "showInTooltip", scope = PropertyScope.SETUP_ONLY)
    protected boolean showInTooltip = true;
    @HnsProperty(value = "durationTicks", scope = PropertyScope.SETUP_ONLY)
    protected int durationTicks = 0;
    @Nullable
    @HnsProperty(value = "keybind", scope = PropertyScope.SETUP_ONLY)
    protected String keybind = null;
    @HnsProperty(value = "cooldownTicks", scope = PropertyScope.SETUP_ONLY)
    protected int cooldownTicks = 0;
    protected int requiredStylePoints = 0;
    protected ResourceCostSpec costSpec = ResourceCostSpec.EMPTY;
    protected final Map<String, Object> declaredParameters = new LinkedHashMap<>();

    public Ability() {
        super();
    }

    public Ability(ResourceLocation id) {
        super(id);
    }

    public Ability(ResourceLocation id, AbilityType abilityType) {
        super(id);
        setAbilityType(abilityType);
    }

    public AbilityType getType() {
        return this.abilityType;
    }

    public void setAbilityType(@Nullable AbilityType abilityType) {
        this.abilityType = abilityType != null ? abilityType : AbilityType.PASSIVE;
        if (this.abilityType == AbilityType.PASSIVE) {
            this.keybind = null;
        } else if (this.abilityType == AbilityType.ULTIMATE) {
            if (this.keybind == null) {
                this.keybind = "ultimate";
            }
            if (this.requiredStylePoints == 0) {
                this.requiredStylePoints = 100;
            }
        }
    }

    public String getAbilityType() {
        return this.abilityType.canonicalName();
    }

    public AbilityHudFrame getHudFrame() {
        return this.abilityType.defaultHudFrame();
    }

    public boolean hasHudSlot() {
        return this.abilityType.hasHudSlot(getIcon());
    }

    public boolean isActiveTriggerable() {
        return this.abilityType.isActiveTriggerable();
    }

    public boolean isPassive() {
        return this.abilityType == AbilityType.PASSIVE;
    }

    public boolean isActive() {
        return this.abilityType == AbilityType.ACTIVE;
    }

    public boolean isUltimate() {
        return this.abilityType == AbilityType.ULTIMATE;
    }

    @Nullable
    public String getKeybind() {
        return this.keybind;
    }

    public void setKeybind(@Nullable String keybind) {
        if (this.abilityType == AbilityType.PASSIVE) {
            this.keybind = null;
            return;
        }
        this.keybind = (keybind != null && !keybind.isBlank()) ? keybind.trim() : null;
    }

    @Nullable
    public String keybind() {
        return this.keybind;
    }

    private TooltipEntry ensureTooltipEntry() {
        if (this.tooltipEntry == null) {
            this.tooltipEntry = new TooltipEntry();
        }
        return this.tooltipEntry;
    }

    @Nullable
    public TooltipEntry getTooltipEntry() {
        return this.tooltipEntry;
    }

    public String getIcon() {
        return this.tooltipEntry != null ? this.tooltipEntry.icon : null;
    }

    public void setIcon(@Nullable String icon) {
        String normalized = (icon != null && !icon.isBlank()) ? icon : null;
        if (normalized == null && this.tooltipEntry == null) {
            return;
        }
        ensureTooltipEntry().icon = normalized;
    }

    public String icon() {
        return getIcon();
    }

    @Nullable
    public String getTitle() {
        return this.tooltipEntry != null ? this.tooltipEntry.title : null;
    }

    public void setTitle(@Nullable String title) {
        String normalized = (title != null && !title.isBlank()) ? title : null;
        if (normalized == null && this.tooltipEntry == null) {
            return;
        }
        ensureTooltipEntry().title = normalized;
    }

    @Nullable
    public String getDescription() {
        return this.tooltipEntry != null ? this.tooltipEntry.description : null;
    }

    public void setDescription(@Nullable String description) {
        String normalized = (description != null && !description.isBlank()) ? description : null;
        if (normalized == null && this.tooltipEntry == null) {
            return;
        }
        ensureTooltipEntry().description = normalized;
    }

    public boolean isShowInTooltip() {
        return this.showInTooltip;
    }

    public void setShowInTooltip(boolean showInTooltip) {
        this.showInTooltip = showInTooltip;
    }

    public boolean shouldDisplayInTooltip() {
        if (!this.showInTooltip || this.tooltipEntry == null) {
            return false;
        }
        return (this.tooltipEntry.title != null && !this.tooltipEntry.title.isBlank())
                || (this.tooltipEntry.description != null && !this.tooltipEntry.description.isBlank());
    }

    @Nullable
    public TooltipEntry toTooltipEntry(@Nullable Map<String, Object> parameterValues) {
        if (!shouldDisplayInTooltip()) {
            return null;
        }
        String resolvedTitle = interpolateTooltipPlaceholders(this.tooltipEntry.title, parameterValues);
        String resolvedDescription = interpolateTooltipPlaceholders(this.tooltipEntry.description, parameterValues);
        return new TooltipEntry(this.tooltipEntry.icon, resolvedTitle, resolvedDescription);
    }

    @Nullable
    private static String interpolateTooltipPlaceholders(@Nullable String text, @Nullable Map<String, Object> params) {
        if (text == null || params == null || params.isEmpty() || !text.contains("{")) {
            return text;
        }
        String result = text;
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            String token = "{" + entry.getKey() + "}";
            if (result.contains(token)) {
                result = result.replace(token, formatTooltipParamValue(entry.getValue()));
            }
        }
        return result;
    }

    private static String formatTooltipParamValue(Object value) {
        if (value instanceof Number num) {
            double d = num.doubleValue();
            if (Double.isFinite(d) && d == Math.rint(d)) {
                return Long.toString((long) d);
            }
            return Double.toString(d);
        }
        return String.valueOf(value);
    }

    public int getDurationTicks() {
        return this.durationTicks;
    }

    public void setDurationTicks(int durationTicks) {
        this.durationTicks = durationTicks;
    }

    public int durationTicks() {
        return this.durationTicks;
    }

    public int getCooldownTicks() {
        return this.cooldownTicks;
    }

    public void setCooldownTicks(int cooldownTicks) {
        this.cooldownTicks = Math.max(0, cooldownTicks);
    }

    public int cooldownTicks() {
        return this.cooldownTicks;
    }

    public int getRequiredStylePoints() {
        return this.requiredStylePoints;
    }

    public void setRequiredStylePoints(int requiredStylePoints) {
        this.requiredStylePoints = Math.max(0, requiredStylePoints);
    }

    public int requiredStylePoints() {
        return this.requiredStylePoints;
    }

    public double getEnergyCost() {
        return getCostSpec().extractEnergyCost();
    }

    public ResourceCostSpec getCostSpec() {
        return this.costSpec != null ? this.costSpec : ResourceCostSpec.EMPTY;
    }

    public void setCostSpec(@Nullable ResourceCostSpec costSpec) {
        this.costSpec = costSpec != null ? costSpec : ResourceCostSpec.EMPTY;
    }

    public Map<String, Object> getDeclaredParameters() {
        return Collections.unmodifiableMap(this.declaredParameters);
    }

    @Override
    public void populateFromParsedScript(ParsedHnsScript script) {
        super.populateFromParsedScript(script);
        if (script != null && script.abilityParameters() != null) {
            for (Map.Entry<String, Object> entry : script.abilityParameters().entrySet()) {
                Object val = CombatSoundHelper.resolveCombatSoundParameterValue(entry.getKey(), entry.getValue());
                this.declaredParameters.put(entry.getKey(), val);
            }
        }
    }

    @HnsPostLoad
    private void finalizeAbility(JsonObject json) {
        if (this.abilityType == null) {
            throw new IllegalArgumentException("Missing required property 'type' inside 'setup' of ability.");
        }

        AbilityActivationComponent activation = getComponent(AbilityActivationComponent.class);
        if (activation == null) {
            setAbilityType(this.abilityType);
        } else {
            if (this.abilityType == AbilityType.PASSIVE) {
                this.keybind = null;
            } else if (this.abilityType == AbilityType.ULTIMATE && (this.keybind == null || this.keybind.isBlank())) {
                this.keybind = "ultimate";
            }
        }
        setKeybind(this.keybind);

        if (this.setupDescriptionBlock != null) {
            if (this.setupDescriptionBlock.icon != null && !this.setupDescriptionBlock.icon.isBlank()) {
                setIcon(this.setupDescriptionBlock.icon);
            }
            if (this.setupDescriptionBlock.title != null && !this.setupDescriptionBlock.title.isBlank()) {
                setTitle(this.setupDescriptionBlock.title);
            }
            if (this.setupDescriptionBlock.description != null && !this.setupDescriptionBlock.description.isBlank()) {
                setDescription(this.setupDescriptionBlock.description);
            }
            if (this.setupDescriptionBlock.showInTooltip != null) {
                setShowInTooltip(this.setupDescriptionBlock.showInTooltip);
            }
        }
        if (this.setupIcon != null && !this.setupIcon.isBlank() && getIcon() == null) {
            setIcon(this.setupIcon);
        }
        if (this.setupTitle != null && !this.setupTitle.isBlank() && getTitle() == null) {
            setTitle(this.setupTitle);
        }
    }
}
