package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.minecraft.world.entity.player.Player;
import java.util.HashMap;
import java.util.Map;

/**
 * Data model representing weapon stance animations across perspectives (first-person and third-person).
 */
public class StancesData {

        public static class StanceAnimation {
            @HnsProperty("thirdPerson")
            public String thirdPerson;
            @HnsProperty("firstPerson")
            public String firstPerson;

            public StanceAnimation() {
            }

            public StanceAnimation(String tp) {
                this.thirdPerson = tp;
                this.firstPerson = null;
            }

            public StanceAnimation(String tp, String fp) {
                this.thirdPerson = tp;
                this.firstPerson = fp;
            }

            public String get(boolean isFirstPerson) {
                if (isFirstPerson) return firstPerson;
                return thirdPerson;
            }

            public boolean isEmpty() {
                return (this.thirdPerson == null || this.thirdPerson.isBlank())
                        && (this.firstPerson == null || this.firstPerson.isBlank());
            }

            @HnsPostLoad
            private void onLoad(JsonElement json) {
                if (json != null && json.isJsonPrimitive()) {
                    String anim = json.getAsString();
                    this.thirdPerson = anim != null && !anim.isBlank() ? anim : null;
                }
                if (this.thirdPerson != null && this.thirdPerson.isBlank()) {
                    this.thirdPerson = null;
                }
                if (this.firstPerson != null && this.firstPerson.isBlank()) {
                    this.firstPerson = null;
                }
            }

            public StanceAnimation mergeWith(StanceAnimation fallback) {
                if (fallback == null) return this;
                return new StanceAnimation(
                        this.thirdPerson != null ? this.thirdPerson : fallback.thirdPerson,
                        this.firstPerson != null ? this.firstPerson : fallback.firstPerson
                );
            }
        }

        /** Idle animation identifier. */
        @HnsProperty("onIdle")
        public StanceAnimation onIdle;
        /** Walking animation identifier. */
        @HnsProperty("onWalk")
        public StanceAnimation onWalk;
        /** Sprinting animation identifier. */
        @HnsProperty("onSprint")
        public StanceAnimation onSprint;
        /** Jump animation identifier (with jump_start, jump_vertex, and jump_end instructions). */
        @HnsProperty("onJump")
        public StanceAnimation onJump;
        /** Sneaking animation identifier. */
        @HnsProperty("onSneak")
        public StanceAnimation onSneak;
        /** Dodge roll animation identifier. */
        @HnsProperty("onRoll")
        public StanceAnimation onRoll;
        /** Dash animation identifier. */
        @HnsProperty("onDash")
        public StanceAnimation onDash;
        /** Kick-off maneuver animation identifier. */
        @HnsProperty("onKickOff")
        public StanceAnimation onKickOff;
        /** Air dash animation identifier. */
        @HnsProperty("onAirDash")
        public StanceAnimation onAirDash;
        /** Air roll animation identifier. */
        @HnsProperty("onAirRoll")
        public StanceAnimation onAirRoll;
        /** Obstacle vault animation identifier. */
        @HnsProperty("onVault")
        public StanceAnimation onVault;
        /** Shield/weapon bash animation identifier. */
        @HnsProperty("onBash")
        public StanceAnimation onBash;
        /** Defense guard stance animation identifier. */
        @HnsProperty("onDefense")
        public StanceAnimation onDefense;

        /** Grapple hold animation identifier. */
        @HnsProperty("onGrappleHold")
        public StanceAnimation onGrappleHold;
        /** Grapple move animation identifier. */
        @HnsProperty("onGrappleMove")
        public StanceAnimation onGrappleMove;
        /** One-handed power attack charge animation identifier. */
        @HnsProperty("onPowerCharge")
        public StanceAnimation onPowerCharge;

        @HnsProperty("onItemUse")
        public StanceAnimation onItemUse;
        @HnsProperty("onItemRelease")
        public StanceAnimation onItemRelease;
        @HnsProperty("onRightClickItem")
        public StanceAnimation onRightClickItem;

        @HnsProperty("onUltimateStance")
        public Map<String, StanceAnimation> onUltimateStance = new HashMap<>();

        @HnsProperty("mounted")
        public Map<String, StanceAnimation> mounted = new HashMap<>();

        @HnsProperty("oneHanded")
        public Map<String, StanceAnimation> oneHanded = new HashMap<>();
        @HnsProperty("dualHanded")
        public Map<String, StanceAnimation> dualHanded = new HashMap<>();
        @HnsProperty("twoHanded")
        public Map<String, StanceAnimation> twoHanded = new HashMap<>();

        private String getContextualAnim(Player player, boolean isFirstPerson, String key, StanceAnimation fallback) {
            if (isMounted(player) && mounted.containsKey(key)) return mounted.get(key).get(isFirstPerson);
            if (hasUltimateStance(player) && onUltimateStance.containsKey(key)) return onUltimateStance.get(key).get(isFirstPerson);

            if (player != null) {
                boolean dual = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
                if (dual && dualHanded.containsKey(key)) return dualHanded.get(key).get(isFirstPerson);
                
                boolean offhandEmpty = player.getOffhandItem().isEmpty();
                CombatItem mainStats = ItemHelper.resolveScriptStats(player.getMainHandItem());
                boolean isTwoHanded = mainStats != null && mainStats.handedness == WeaponHandedness.TWO_HANDED && offhandEmpty;
                
                if (isTwoHanded && twoHanded.containsKey(key)) return twoHanded.get(key).get(isFirstPerson);
                if (!isTwoHanded && oneHanded.containsKey(key)) return oneHanded.get(key).get(isFirstPerson);
            }
            return fallback != null ? fallback.get(isFirstPerson) : null;
        }


        private boolean hasUltimateStance(Player player) {
            return player != null && !onUltimateStance.isEmpty() && AbilityManager.isUltimateActive(player);
        }

        private boolean isMounted(Player player) {
            return player != null && PlayerHelper.isMounted(player);
        }

        /**
         * Returns the idle animation ID, or {@code null} if not configured.
         *
         * @return the idle animation ID
         */
        public String getOnIdle(Player player) {
            return getOnIdle(player, false);
        }
        public String getOnIdle(Player player, boolean isFirstPerson) {
            return getContextualAnim(player, isFirstPerson, "onIdle", onIdle);
        }

        

        /**
         * Returns the walking animation ID, falling back to {@code "idle"} if unassigned.
         *
         * @return the walking animation ID or fallback
         */
        public String getOnWalk(Player player) {
            return getOnWalk(player, false);
        }
        public String getOnWalk(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onWalk", onWalk);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        /**
         * Returns the sprinting animation ID, falling back to the walking animation if unassigned.
         *
         * @return the sprinting animation ID or fallback
         */
        public String getOnSprint(Player player) {
            return getOnSprint(player, false);
        }
        public String getOnSprint(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onSprint", onSprint);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        /**
         * Returns the jump animation ID, falling back to null if unassigned.
         *
         * @return the jump animation ID or null
         */
        public String getOnJump(Player player) {
            return getOnJump(player, false);
        }
        public String getOnJump(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onJump", onJump);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        /**
         * Returns the sneaking animation ID, falling back to the idle animation if unassigned.
         *
         * @return the sneaking animation ID or fallback
         */
        public String getOnSneak(Player player) {
            return getOnSneak(player, false);
        }
        public String getOnSneak(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onSneak", onSneak);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        public String getOnRoll(Player player) {
            return getOnRoll(player, false);
        }
        public String getOnRoll(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onRoll", onRoll);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        public String getOnDash(Player player) {
            return getOnDash(player, false);
        }
        public String getOnDash(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onDash", onDash);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        public String getOnKickOff(Player player) {
            return getOnKickOff(player, false);
        }
        public String getOnKickOff(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onKickOff", onKickOff);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        public String getOnAirDash(Player player) {
            return getOnAirDash(player, false);
        }
        public String getOnAirDash(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onAirDash", onAirDash);
            if (anim == null && isFirstPerson) {
                String dash = getOnDash(player, true);
                return dash != null ? dash : getOnIdle(player, true);
            }
            return anim;
        }

        public String getOnAirRoll(Player player) {
            return getOnAirRoll(player, false);
        }
        public String getOnAirRoll(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onAirRoll", onAirRoll);
            if (anim == null && isFirstPerson) {
                String roll = getOnRoll(player, true);
                return roll != null ? roll : getOnIdle(player, true);
            }
            return anim;
        }

        public String getOnVault(Player player) {
            return getOnVault(player, false);
        }
        public String getOnVault(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onVault", onVault);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        public String getOnDefense(Player player) {
            return getOnDefense(player, false);
        }
        public String getOnDefense(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onDefense", onDefense);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        /**
         * Returns the explicitly defined defense guard animation for the given perspective,
         * without falling back to idle. Returns {@code null} if no animation was configured.
         *
         * @param player the player holding the defense stance
         * @param isFirstPerson true if requesting the first-person variant
         * @return the defense animation identifier, or null if not explicitly defined
         */
        public String getExplicitOnDefense(Player player, boolean isFirstPerson) {
            return getContextualAnim(player, isFirstPerson, "onDefense", onDefense);
        }

        public String getOnBash(Player player) {
            return getOnBash(player, false);
        }
        public String getOnBash(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onBash", onBash);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        public String getOnPowerCharge(Player player) {
            return getOnPowerCharge(player, false);
        }
        public String getOnPowerCharge(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onPowerCharge", onPowerCharge);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        public String getOnGrappleHold(Player player) {
            return getOnGrappleHold(player, false);
        }
        public String getOnGrappleHold(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onGrappleHold", onGrappleHold);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }
        
        public String getOnGrappleMove(Player player) {
            return getOnGrappleMove(player, false);
        }
        public String getOnGrappleMove(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onGrappleMove", onGrappleMove);
            if (anim == null && isFirstPerson) {
                String hold = getOnGrappleHold(player, true);
                return hold != null ? hold : getOnIdle(player, true);
            }
            return anim;
        }
        
        public String getOnItemUse(Player player) {
            return getOnItemUse(player, false);
        }
        public String getOnItemUse(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onItemUse", onItemUse);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        /**
         * Returns the explicitly defined item-use animation for the given perspective,
         * without falling back to idle. Returns {@code null} if no animation was configured.
         *
         * @param player        the player currently using the item
         * @param isFirstPerson true if requesting the first-person variant
         * @return the item-use animation identifier, or null if not explicitly defined
         */
        public String getExplicitOnItemUse(Player player, boolean isFirstPerson) {
            return getContextualAnim(player, isFirstPerson, "onItemUse", onItemUse);
        }

        public String getOnItemRelease(Player player) {
            return getOnItemRelease(player, false);
        }
        public String getOnItemRelease(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onItemRelease", onItemRelease);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        public String getOnRightClickItem(Player player) {
            return getOnRightClickItem(player, false);
        }
        public String getOnRightClickItem(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onRightClickItem", onRightClickItem);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        @HnsPostLoad
        private void pruneEmptyAnimations() {
            this.onIdle = prune(this.onIdle);
            this.onWalk = prune(this.onWalk);
            this.onSprint = prune(this.onSprint);
            this.onJump = prune(this.onJump);
            this.onSneak = prune(this.onSneak);
            this.onRoll = prune(this.onRoll);
            this.onDash = prune(this.onDash);
            this.onKickOff = prune(this.onKickOff);
            this.onAirDash = prune(this.onAirDash);
            this.onAirRoll = prune(this.onAirRoll);
            this.onVault = prune(this.onVault);
            this.onBash = prune(this.onBash);
            this.onDefense = prune(this.onDefense);
            this.onGrappleHold = prune(this.onGrappleHold);
            this.onGrappleMove = prune(this.onGrappleMove);
            this.onPowerCharge = prune(this.onPowerCharge);
            this.onItemUse = prune(this.onItemUse);
            this.onItemRelease = prune(this.onItemRelease);
            this.onRightClickItem = prune(this.onRightClickItem);
            pruneMap(this.onUltimateStance);
            pruneMap(this.oneHanded);
            pruneMap(this.dualHanded);
            pruneMap(this.twoHanded);
            pruneMap(this.mounted);
        }

        private static StanceAnimation prune(StanceAnimation anim) {
            return (anim != null && !anim.isEmpty()) ? anim : null;
        }

        private static void pruneMap(Map<String, StanceAnimation> map) {
            if (map != null) {
                map.values().removeIf(anim -> anim == null || anim.isEmpty());
            }
        }

        /**
         * Merges this stance dataset with a fallback dataset, retaining current values where defined.
         *
         * <p><b>Example:</b></p>
         * <pre>{@code
         * StancesData mergedStances = customStances.mergeWith(defaultPresetStances);
         * }</pre>
         *
         * @param fallback the fallback stance dataset
         * @return a new merged {@link StancesData} instance
         */
        public StancesData mergeWith(StancesData fallback) {
            if (fallback == null) return this;
            StancesData merged = new StancesData();
            merged.onIdle = this.onIdle != null ? this.onIdle.mergeWith(fallback.onIdle) : fallback.onIdle;
            merged.onWalk = this.onWalk != null ? this.onWalk.mergeWith(fallback.onWalk) : fallback.onWalk;
            merged.onSprint = this.onSprint != null ? this.onSprint.mergeWith(fallback.onSprint) : fallback.onSprint;
            merged.onJump = this.onJump != null ? this.onJump.mergeWith(fallback.onJump) : fallback.onJump;
            merged.onSneak = this.onSneak != null ? this.onSneak.mergeWith(fallback.onSneak) : fallback.onSneak;
            merged.onRoll = this.onRoll != null ? this.onRoll.mergeWith(fallback.onRoll) : fallback.onRoll;
            merged.onDash = this.onDash != null ? this.onDash.mergeWith(fallback.onDash) : fallback.onDash;
            merged.onKickOff = this.onKickOff != null ? this.onKickOff.mergeWith(fallback.onKickOff) : fallback.onKickOff;
            merged.onAirDash = this.onAirDash != null ? this.onAirDash.mergeWith(fallback.onAirDash) : fallback.onAirDash;
            merged.onAirRoll = this.onAirRoll != null ? this.onAirRoll.mergeWith(fallback.onAirRoll) : fallback.onAirRoll;
            merged.onVault = this.onVault != null ? this.onVault.mergeWith(fallback.onVault) : fallback.onVault;
            merged.onBash = this.onBash != null ? this.onBash.mergeWith(fallback.onBash) : fallback.onBash;
            merged.onDefense = this.onDefense != null ? this.onDefense.mergeWith(fallback.onDefense) : fallback.onDefense;

            merged.onGrappleHold = this.onGrappleHold != null ? this.onGrappleHold.mergeWith(fallback.onGrappleHold) : fallback.onGrappleHold;
            merged.onGrappleMove = this.onGrappleMove != null ? this.onGrappleMove.mergeWith(fallback.onGrappleMove) : fallback.onGrappleMove;
            merged.onPowerCharge = this.onPowerCharge != null ? this.onPowerCharge.mergeWith(fallback.onPowerCharge) : fallback.onPowerCharge;
            merged.onItemUse = this.onItemUse != null ? this.onItemUse.mergeWith(fallback.onItemUse) : fallback.onItemUse;
            merged.onItemRelease = this.onItemRelease != null ? this.onItemRelease.mergeWith(fallback.onItemRelease) : fallback.onItemRelease;
            merged.onRightClickItem = this.onRightClickItem != null ? this.onRightClickItem.mergeWith(fallback.onRightClickItem) : fallback.onRightClickItem;
            merged.mounted.putAll(this.mounted);
            if (fallback.mounted != null) {
                for (Map.Entry<String, StanceAnimation> entry : fallback.mounted.entrySet()) {
                    merged.mounted.putIfAbsent(entry.getKey(), entry.getValue());
                }
            }

            merged.oneHanded.putAll(this.oneHanded);
            if (fallback.oneHanded != null) {
                for (Map.Entry<String, StanceAnimation> entry : fallback.oneHanded.entrySet()) {
                    merged.oneHanded.putIfAbsent(entry.getKey(), entry.getValue());
                }
            }

            merged.dualHanded.putAll(this.dualHanded);
            if (fallback.dualHanded != null) {
                for (Map.Entry<String, StanceAnimation> entry : fallback.dualHanded.entrySet()) {
                    merged.dualHanded.putIfAbsent(entry.getKey(), entry.getValue());
                }
            }

            merged.twoHanded.putAll(this.twoHanded);
            if (fallback.twoHanded != null) {
                for (Map.Entry<String, StanceAnimation> entry : fallback.twoHanded.entrySet()) {
                    merged.twoHanded.putIfAbsent(entry.getKey(), entry.getValue());
                }
            }
            
            return merged;
        }
    }

