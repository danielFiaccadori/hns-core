package net.dndats.hackersandslashers.utils.helper;

import com.google.gson.JsonObject;
import net.dndats.hnscript.scripting.ast.ActionParams;
import org.jetbrains.annotations.Nullable;

/**
 * Helper centralizing script-driven defense outcome modifications ({@code modifyDefense})
 * during {@code onDefenseHit} evaluation.
 */
public final class DefenseModificationHelper {

    private static final ThreadLocal<DefenseModifierState> ACTIVE_DEFENSE_MODIFIER = new ThreadLocal<>();

    private DefenseModificationHelper() {
    }

    /**
     * Mutable per-hit defense accumulator shared across all scripts handling the current block or parry.
     */
    public static final class DefenseModifierState {
        private double energyCostMultiplier = 1.0;
        private Double overrideEnergyCost = null;
        private double durabilityCostMultiplier = 1.0;
        private Integer overrideDurabilityCost = null;
        private boolean suppressBlockSound = false;
        private boolean cancelDefense = false;
        private boolean modified = false;
        @Nullable
        private String resourceTarget = null;

        public void multiplyEnergyCost(double factor) {
            if (Double.isFinite(factor)) {
                this.energyCostMultiplier *= Math.max(0.0, factor);
                this.modified = true;
            }
        }

        public void setOverrideEnergyCost(double cost) {
            if (Double.isFinite(cost)) {
                this.overrideEnergyCost = Math.max(0.0, cost);
                this.modified = true;
            }
        }

        public void multiplyDurabilityCost(double factor) {
            if (Double.isFinite(factor)) {
                this.durabilityCostMultiplier *= Math.max(0.0, factor);
                this.modified = true;
            }
        }

        public void setOverrideDurabilityCost(int cost) {
            this.overrideDurabilityCost = Math.max(0, cost);
            this.modified = true;
        }

        public void setSuppressBlockSound(boolean suppressBlockSound) {
            if (suppressBlockSound) {
                this.suppressBlockSound = true;
                this.modified = true;
            }
        }

        public void setCancelDefense(boolean cancelDefense) {
            if (cancelDefense) {
                this.cancelDefense = true;
                this.modified = true;
            }
        }

        public boolean shouldSuppressBlockSound() {
            return suppressBlockSound;
        }

        public boolean shouldCancelDefense() {
            return cancelDefense;
        }

        public boolean isModified() {
            return modified;
        }

        public void setResourceTarget(@Nullable String resourceTarget) {
            if (resourceTarget != null && !resourceTarget.isBlank()) {
                this.resourceTarget = resourceTarget.trim();
                this.modified = true;
            }
        }

        public String getResourceTarget() {
            return (this.resourceTarget != null && !this.resourceTarget.isBlank())
                    ? this.resourceTarget
                    : "hackersandslashers:energy";
        }

        /**
         * Resolves the final energy cost to consume for defending against a strike.
         */
        public float resolveEnergyCost(float baseMitigatedDamage) {
            double result = overrideEnergyCost != null
                    ? overrideEnergyCost
                    : Math.max(0.0, baseMitigatedDamage) * energyCostMultiplier;
            return (float) Math.max(0.0, result);
        }

        /**
         * Resolves the final item durability loss for defending against a strike.
         */
        public int resolveDurabilityCost(float baseMitigatedDamage) {
            if (overrideDurabilityCost != null) {
                return Math.max(0, overrideDurabilityCost);
            }
            int baseDurability = Math.max(1, Math.round(baseMitigatedDamage));
            return (int) Math.max(0L, Math.round(baseDurability * durabilityCostMultiplier));
        }
    }

    /**
     * Pushes a fresh {@link DefenseModifierState} onto the current thread and returns the previous state to restore.
     */
    @Nullable
    public static DefenseModifierState pushDefenseModifierScope(DefenseModifierState newState) {
        DefenseModifierState previous = ACTIVE_DEFENSE_MODIFIER.get();
        ACTIVE_DEFENSE_MODIFIER.set(newState);
        return previous;
    }

    /**
     * Restores a previously saved {@link DefenseModifierState} scope on the current thread.
     */
    public static void popDefenseModifierScope(@Nullable DefenseModifierState previous) {
        if (previous == null) {
            ACTIVE_DEFENSE_MODIFIER.remove();
        } else {
            ACTIVE_DEFENSE_MODIFIER.set(previous);
        }
    }

    @Nullable
    public static DefenseModifierState getActiveDefenseModifier() {
        return ACTIVE_DEFENSE_MODIFIER.get();
    }

    /**
     * Applies parameters from an HnScript {@code modifyDefense} action block onto the active defense state.
     *
     * @return {@code true} if an active defense modifier scope was present and updated.
     */
    public static boolean applyModifyDefenseParams(@Nullable ActionParams params) {
        DefenseModifierState state = ACTIVE_DEFENSE_MODIFIER.get();
        if (state == null || params == null) {
            return false;
        }
        applyParamsToState(state, params);
        return true;
    }

    /**
     * Applies parameters from a JSON {@code modifyDefense} action block onto the active defense state.
     *
     * @return {@code true} if an active defense modifier scope was present and updated.
     */
    public static boolean applyModifyDefenseParams(@Nullable JsonObject params) {
        return applyModifyDefenseParams(params != null ? ActionParams.fromJson(params) : null);
    }

    /**
     * Parses and applies {@code modifyDefense} parameters directly onto a target {@link DefenseModifierState}.
     */
    public static void applyParamsToState(DefenseModifierState state, ActionParams params) {
        if (state == null || params == null) {
            return;
        }

        if (params.has("energyCostMultiplier")) {
            double energyCostMult = params.getDouble("energyCostMultiplier", Double.NaN);
            if (Double.isFinite(energyCostMult)) {
                state.multiplyEnergyCost(energyCostMult);
            }
        }

        ActionParams costParams = params.getObject("cost");
        if (costParams != null && costParams.has("energy")) {
            double energyCost = costParams.getDouble("energy", Double.NaN);
            if (Double.isFinite(energyCost)) {
                state.setOverrideEnergyCost(energyCost);
            }
        }

        if (params.has("durabilityCostMultiplier")) {
            double durabilityCostMult = params.getDouble("durabilityCostMultiplier", Double.NaN);
            if (Double.isFinite(durabilityCostMult)) {
                state.multiplyDurabilityCost(durabilityCostMult);
            }
        }

        if (params.has("durabilityCost")) {
            double durabilityCost = params.getDouble("durabilityCost", Double.NaN);
            if (Double.isFinite(durabilityCost)) {
                state.setOverrideDurabilityCost((int) Math.round(durabilityCost));
            }
        }

        if (params.has("suppressBlockSound")) {
            state.setSuppressBlockSound(params.getBoolean("suppressBlockSound", false));
        }

        if (params.has("cancelDefense")) {
            state.setCancelDefense(params.getBoolean("cancelDefense", false));
        }

        String resource = params.getString("resource", null);
        if (resource != null && !resource.isBlank()) {
            state.setResourceTarget(resource);
        }
    }
}

