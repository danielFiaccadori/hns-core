package net.dndats.hackersandslashers.utils.helper;

import com.google.gson.JsonObject;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Helper centralizing script-driven combat damage modifications ({@code modifyDamage})
 * and secondary damage delivery ({@code dealDamage}) with re-entrancy protection.
 */
public final class DamageModificationHelper {

    private static final ThreadLocal<DamageModifierState> ACTIVE_ATTACK_MODIFIER = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> IN_SCRIPT_DEAL_DAMAGE = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final ThreadLocal<Boolean> DEAL_DAMAGE_BYPASS_ARMOR = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private DamageModificationHelper() {
    }

    /**
     * Mutable per-hit damage accumulator shared across all scripts handling the current strike.
     */
    public static final class DamageModifierState {
        private double flatAdd = 0.0;
        private double multiplier = 1.0;
        private Double overrideAmount = null;
        private Double minDamage = null;
        private Double maxDamage = null;
        private boolean bypassArmor = false;
        private boolean forceCritical = false;
        private double extraCritMultiplier = 0.0;
        private boolean modified = false;

        public void addFlat(double amount) {
            if (Double.isFinite(amount)) {
                this.flatAdd += amount;
                this.modified = true;
            }
        }

        public void multiply(double factor) {
            if (Double.isFinite(factor)) {
                this.multiplier *= Math.max(0.0, factor);
                this.modified = true;
            }
        }

        public void setOverride(double amount) {
            if (Double.isFinite(amount)) {
                this.overrideAmount = Math.max(0.0, amount);
                this.modified = true;
            }
        }

        public void clampMin(double min) {
            if (Double.isFinite(min)) {
                double safeMin = Math.max(0.0, min);
                this.minDamage = this.minDamage == null ? safeMin : Math.max(this.minDamage, safeMin);
                this.modified = true;
            }
        }

        public void clampMax(double max) {
            if (Double.isFinite(max)) {
                double safeMax = Math.max(0.0, max);
                this.maxDamage = this.maxDamage == null ? safeMax : Math.min(this.maxDamage, safeMax);
                this.modified = true;
            }
        }

        public void setBypassArmor(boolean bypassArmor) {
            if (bypassArmor) {
                this.bypassArmor = true;
                this.modified = true;
            }
        }

        public void triggerCritical(double extraMultiplier) {
            this.forceCritical = true;
            if (Double.isFinite(extraMultiplier) && extraMultiplier > 0.0) {
                this.extraCritMultiplier += extraMultiplier;
            }
            this.modified = true;
        }

        public void addCriticalMultiplier(double bonusMultiplier) {
            if (Double.isFinite(bonusMultiplier) && bonusMultiplier != 0.0) {
                this.extraCritMultiplier += bonusMultiplier;
                this.modified = true;
            }
        }

        public boolean isBypassArmor() {
            return bypassArmor;
        }

        public boolean isForceCritical() {
            return forceCritical;
        }

        public double getExtraCritMultiplier() {
            return extraCritMultiplier;
        }

        public boolean isModified() {
            return modified;
        }

        /**
         * Resolves the effective critical multiplier after applying script-triggered criticals and extra bonuses.
         *
         * @param alreadyCritical        Whether pre-script critical checks already triggered a critical hit.
         * @param baseWeaponCriticalMult Base weapon critical multiplier used if forcing a critical without an explicit multiplier.
         * @param existingCritMultiplier Total multiplier already baked into {@code baseDamage} when {@code alreadyCritical} is true.
         * @param maxCritCap             Maximum allowed critical multiplier cap.
         * @return Effective critical multiplier for the strike.
         */
        public float resolveEffectiveCriticalMultiplier(
                boolean alreadyCritical,
                float baseWeaponCriticalMult,
                float existingCritMultiplier,
                float maxCritCap
        ) {
            float cap = Math.max(1.0f, maxCritCap);
            if (!alreadyCritical && !this.forceCritical) {
                return Math.max(1.0f, existingCritMultiplier);
            }
            double combined;
            if (alreadyCritical) {
                double baseMult = Math.max(1.0, existingCritMultiplier);
                combined = baseMult + this.extraCritMultiplier;
            } else if (this.extraCritMultiplier > 0.0) {
                combined = this.extraCritMultiplier;
            } else {
                combined = Math.max(1.0, baseWeaponCriticalMult);
            }
            return (float) Math.max(1.0, Math.min(combined, cap));
        }

        /**
         * Evaluates the final damage value from a base amount using accumulated additions, multipliers, and clamps.
         */
        public float applyTo(float baseDamage) {
            return applyTo(baseDamage, false, 1.0f, 1.0f, 100.0f);
        }

        /**
         * Evaluates the final damage value including script-triggered critical scaling, additions, multipliers, and clamps.
         *
         * @param baseDamage             Damage amount prior to {@code modifyDamage} and script critical adjustments.
         * @param alreadyCritical        Whether {@code baseDamage} already includes {@code existingCritMultiplier}.
         * @param baseWeaponCriticalMult Weapon critical multiplier applied if {@link #triggerCritical} promotes a non-crit hit.
         * @param existingCritMultiplier Critical multiplier already present in {@code baseDamage} when {@code alreadyCritical} is true.
         * @param maxCritCap             Maximum allowed critical multiplier cap.
         * @return Final clamped damage amount.
         */
        public float applyTo(
                float baseDamage,
                boolean alreadyCritical,
                float baseWeaponCriticalMult,
                float existingCritMultiplier,
                float maxCritCap
        ) {
            double critScale = 1.0;
            if (this.forceCritical || (alreadyCritical && this.extraCritMultiplier != 0.0)) {
                float effectiveCrit = resolveEffectiveCriticalMultiplier(
                        alreadyCritical, baseWeaponCriticalMult, existingCritMultiplier, maxCritCap
                );
                double priorCrit = alreadyCritical ? Math.max(1.0, existingCritMultiplier) : 1.0;
                critScale = effectiveCrit / priorCrit;
            }
            double scaledBase = overrideAmount != null ? overrideAmount : baseDamage * critScale;
            double result = (scaledBase + flatAdd) * multiplier;
            if (minDamage != null) {
                result = Math.max(minDamage, result);
            }
            if (maxDamage != null) {
                result = Math.min(maxDamage, result);
            }
            return (float) Math.max(0.0, result);
        }
    }

    /**
     * Pushes a fresh {@link DamageModifierState} onto the current thread and returns the previous state to restore.
     */
    @Nullable
    public static DamageModifierState pushAttackModifierScope(DamageModifierState newState) {
        DamageModifierState previous = ACTIVE_ATTACK_MODIFIER.get();
        ACTIVE_ATTACK_MODIFIER.set(newState);
        return previous;
    }

    /**
     * Restores a previously saved {@link DamageModifierState} scope on the current thread.
     */
    public static void popAttackModifierScope(@Nullable DamageModifierState previous) {
        if (previous == null) {
            ACTIVE_ATTACK_MODIFIER.remove();
        } else {
            ACTIVE_ATTACK_MODIFIER.set(previous);
        }
    }

    @Nullable
    public static DamageModifierState getActiveAttackModifier() {
        return ACTIVE_ATTACK_MODIFIER.get();
    }

    public static boolean isExecutingScriptDealDamage() {
        return Boolean.TRUE.equals(IN_SCRIPT_DEAL_DAMAGE.get());
    }

    public static boolean shouldBypassArmorForCurrentDealDamage() {
        return Boolean.TRUE.equals(DEAL_DAMAGE_BYPASS_ARMOR.get());
    }

    /**
     * Applies parameters from an HnScript {@code modifyDamage} action block onto the active attack damage state.
     *
     * @return {@code true} if an active attack modifier scope was present and updated.
     */
    public static boolean applyModifyDamageParams(@Nullable ActionParams params) {
        DamageModifierState state = ACTIVE_ATTACK_MODIFIER.get();
        if (state == null || params == null) {
            return false;
        }
        applyParamsToState(state, params);
        return true;
    }

    /**
     * Marks the active attack strike as a critical hit and optionally adds extra critical multiplier.
     *
     * @param extraMultiplier Additional critical multiplier stacked onto the weapon's critical multiplier.
     * @return {@code true} if an active attack modifier scope was present and updated.
     */
    public static boolean triggerActiveCritical(double extraMultiplier) {
        DamageModifierState state = ACTIVE_ATTACK_MODIFIER.get();
        if (state == null) {
            return false;
        }
        state.triggerCritical(extraMultiplier);
        return true;
    }

    /**
     * Adds an extra critical multiplier bonus to the active attack strike if it lands as a critical hit.
     *
     * @param bonusMultiplier Additional critical multiplier amount.
     * @return {@code true} if an active attack modifier scope was present and updated.
     */
    public static boolean addActiveCriticalMultiplier(double bonusMultiplier) {
        DamageModifierState state = ACTIVE_ATTACK_MODIFIER.get();
        if (state == null) {
            return false;
        }
        state.addCriticalMultiplier(bonusMultiplier);
        return true;
    }

    /**
     * Applies parameters from a JSON {@code modifyDamage} action block onto the active attack damage state.
     *
     * @return {@code true} if an active attack modifier scope was present and updated.
     */
    public static boolean applyModifyDamageParams(@Nullable JsonObject params) {
        return applyModifyDamageParams(params != null ? ActionParams.fromJson(params) : null);
    }

    /**
     * Parses and applies {@code modifyDamage} parameters directly onto a target {@link DamageModifierState}.
     */
    public static void applyParamsToState(DamageModifierState state, ActionParams params) {
        if (state == null || params == null) {
            return;
        }
        Double addVal = params.getFirstDouble("add", "amount", "flat");
        if (addVal != null) {
            state.addFlat(addVal);
        }

        boolean isCrit = params.getFirstBoolean(false, "isCrit", "crit", "critical");

        Double multVal = params.getFirstDouble("multiplier", "scale", "factor");
        if (isCrit) {
            state.triggerCritical(multVal != null ? multVal : 0.0);
        } else if (multVal != null) {
            state.multiply(multVal);
        }

        Double setVal = params.getFirstDouble("set", "override");
        if (setVal != null) {
            state.setOverride(setVal);
        }

        Double minVal = params.getFirstDouble("minDamage", "min");
        if (minVal != null) {
            state.clampMin(minVal);
        }

        Double maxVal = params.getFirstDouble("maxDamage", "max");
        if (maxVal != null) {
            state.clampMax(maxVal);
        }

        if (params.getFirstBoolean(false, "bypassArmor", "ignoreArmor", "trueDamage")) {
            state.setBypassArmor(true);
        }
    }

    /**
     * Parses and applies JSON {@code modifyDamage} parameters directly onto a target {@link DamageModifierState}.
     */
    public static void applyParamsToState(DamageModifierState state, JsonObject params) {
        if (params != null) {
            applyParamsToState(state, ActionParams.fromJson(params));
        }
    }

    /**
     * Executes a script-initiated {@code dealDamage} strike on a living target with optional damage type,
     * armor bypass, and invulnerability bypass, safely guarded against recursive attack event re-entry.
     */
    public static boolean executeDealDamage(
            ServerLevel level,
            @Nullable Player attacker,
            LivingEntity target,
            @Nullable ActionParams params
    ) {
        if (level == null || target == null || !target.isAlive() || params == null) {
            return false;
        }

        Double amountObj = params.getFirstDouble("amount", "damage");
        float amount = amountObj != null ? amountObj.floatValue() : 1.0f;
        if (amount <= 0.0f || !Float.isFinite(amount)) {
            return false;
        }

        String rawDamageType = params.getFirstString(null, "damageType", "type");
        boolean isTrueAlias = isTrueDamageAlias(rawDamageType);
        boolean bypassArmor = params.getFirstBoolean(isTrueAlias, "bypassArmor", "ignoreArmor", "trueDamage");
        boolean ignoreInvulnerability = params.getFirstBoolean(true, "ignoreInvulnerability", "bypassInvulnerability", "ignoreIframes");

        DamageSource source = resolveDamageSource(level, attacker, rawDamageType);

        Boolean prevInDealDamage = IN_SCRIPT_DEAL_DAMAGE.get();
        Boolean prevBypassArmor = DEAL_DAMAGE_BYPASS_ARMOR.get();
        int prevInvulnerableTime = target.invulnerableTime;

        IN_SCRIPT_DEAL_DAMAGE.set(Boolean.TRUE);
        DEAL_DAMAGE_BYPASS_ARMOR.set(bypassArmor);
        try {
            if (ignoreInvulnerability) {
                target.invulnerableTime = 0;
            }
            return target.hurt(source, amount);
        } finally {
            if (ignoreInvulnerability) {
                target.invulnerableTime = prevInvulnerableTime;
            }
            IN_SCRIPT_DEAL_DAMAGE.set(prevInDealDamage);
            DEAL_DAMAGE_BYPASS_ARMOR.set(prevBypassArmor);
        }
    }

    /**
     * Executes a script-initiated {@code dealDamage} strike from JSON parameters.
     */
    public static boolean executeDealDamage(
            ServerLevel level,
            @Nullable Player attacker,
            LivingEntity target,
            @Nullable JsonObject params
    ) {
        return executeDealDamage(level, attacker, target, params != null ? ActionParams.fromJson(params) : null);
    }

    /**
     * Resolves a {@link ResourceKey} for custom damage type IDs or built-in shorthand aliases,
     * returning {@code null} when default player melee / generic true damage should be used.
     */
    @Nullable
    public static ResourceKey<DamageType> resolveDamageTypeKey(@Nullable String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return null;
        }
        String normalized = rawType.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "player_attack", "melee", "physical", "true", "true_damage", "bypass_armor" -> null;
            case "magic" -> DamageTypes.MAGIC;
            case "fire", "in_fire" -> DamageTypes.IN_FIRE;
            case "on_fire" -> DamageTypes.ON_FIRE;
            case "lightning", "lightning_bolt" -> DamageTypes.LIGHTNING_BOLT;
            case "wither" -> DamageTypes.WITHER;
            case "freeze" -> DamageTypes.FREEZE;
            case "sonic_boom" -> DamageTypes.SONIC_BOOM;
            default -> {
                ResourceLocation loc = ResourceLocation.tryParse(rawType.trim());
                yield loc != null ? ResourceKey.create(Registries.DAMAGE_TYPE, loc) : null;
            }
        };
    }

    private static boolean isTrueDamageAlias(@Nullable String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return false;
        }
        String normalized = rawType.trim().toLowerCase(Locale.ROOT);
        return "true".equals(normalized) || "true_damage".equals(normalized) || "bypass_armor".equals(normalized);
    }

    private static DamageSource resolveDamageSource(ServerLevel level, @Nullable Player attacker, @Nullable String rawType) {
        ResourceKey<DamageType> typeKey = resolveDamageTypeKey(rawType);
        if (typeKey != null) {
            return attacker != null
                    ? level.damageSources().source(typeKey, attacker, attacker)
                    : level.damageSources().source(typeKey);
        }
        return attacker != null
                ? level.damageSources().playerAttack(attacker)
                : level.damageSources().generic();
    }
}

