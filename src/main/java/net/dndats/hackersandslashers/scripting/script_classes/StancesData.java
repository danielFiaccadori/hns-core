package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.impl.combat.mechanics.ultimate.UltimateManager;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.player.Player;
import java.util.HashMap;
import java.util.Map;

/**
 * Data model representing weapon stance animations across perspectives (first-person and third-person).
 */
public class StancesData {

        public static class StanceAnimation {
            public String thirdPerson;
            public String firstPerson;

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

            public static StanceAnimation fromJson(JsonElement json) {
                if (json == null || json.isJsonNull()) return null;
                if (json.isJsonPrimitive()) {
                    String anim = json.getAsString();
                    return anim.isBlank() ? null : new StanceAnimation(anim);
                } else if (json.isJsonObject()) {
                    JsonObject obj = json.getAsJsonObject();
                    String tp = obj.has("third_person") && !obj.get("third_person").isJsonNull()
                            ? obj.get("third_person").getAsString()
                            : null;
                    String fp = obj.has("first_person") && !obj.get("first_person").isJsonNull()
                            ? obj.get("first_person").getAsString()
                            : null;
                    return (tp == null && fp == null) ? null : new StanceAnimation(tp, fp);
                }
                return null;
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
        public StanceAnimation onIdle;
                /** Walking animation identifier. */
        public StanceAnimation onWalk;
        /** Sprinting animation identifier. */
        public StanceAnimation onSprint;
        /** Jump animation identifier (with jump_start, jump_vertex, and jump_end instructions). */
        public StanceAnimation onJump;
        /** Sneaking animation identifier. */
        public StanceAnimation onSneak;
        /** Dodge roll animation identifier. */
        public StanceAnimation onRoll;
        /** Dash animation identifier. */
        public StanceAnimation onDash;
        /** Kick-off maneuver animation identifier. */
        public StanceAnimation onKickOff;
        /** Air dash animation identifier. */
        public StanceAnimation onAirDash;
        /** Air roll animation identifier. */
        public StanceAnimation onAirRoll;
        /** Obstacle vault animation identifier. */
        public StanceAnimation onVault;
        /** Shield/weapon bash animation identifier. */
        public StanceAnimation onBash;
        /** Parry animation identifier. */
        public StanceAnimation onParry;
        /** Successful parry impact reaction animation identifier. */
        public StanceAnimation onParryHit;
        
        /** Grapple hold animation identifier. */
        public StanceAnimation onGrappleHold;
        /** Grapple move animation identifier. */
        public StanceAnimation onGrappleMove;
        /** One-handed power attack charge animation identifier. */
        public StanceAnimation onPowerCharge;
        
        public StanceAnimation onItemUse;
        public StanceAnimation onItemRelease;
        public StanceAnimation onRightClickItem;

        public Map<String, StanceAnimation> onUltimateStance = new HashMap<>();
        
        public Map<String, StanceAnimation> mounted = new HashMap<>();

        public Map<String, StanceAnimation> oneHanded = new HashMap<>();
        public Map<String, StanceAnimation> dualHanded = new HashMap<>();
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
            return player != null && !onUltimateStance.isEmpty() && UltimateManager.isUltimateActive(player);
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

        public String getOnParry(Player player) {
            return getOnParry(player, false);
        }
        public String getOnParry(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onParry", onParry);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        /**
         * Returns the explicitly defined parry animation for the given perspective,
         * without falling back to idle. Returns {@code null} if no animation was configured.
         *
         * @param player the player performing the parry
         * @param isFirstPerson true if requesting the first-person variant
         * @return the parry animation identifier, or null if not explicitly defined
         */
        public String getExplicitOnParry(Player player, boolean isFirstPerson) {
            return getContextualAnim(player, isFirstPerson, "onParry", onParry);
        }

        public String getOnParryHit(Player player) {
            return getOnParryHit(player, false);
        }
        public String getOnParryHit(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onParryHit", onParryHit);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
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

        /**
         * Deserializes a {@link StancesData} instance from a JSON object.
         *
         * <p><b>Example:</b></p>
         * <pre>{@code
         * JsonObject stancesJson = json.getAsJsonObject("stances");
         * StancesData stances = StancesData.fromJson(stancesJson);
         * }</pre>
         *
         * @param json the JSON object containing stance animation keys
         * @return the parsed {@link StancesData}
         */
        public static StancesData fromJson(JsonObject json) {
            StancesData stances = new StancesData();
            if (json.has("onIdle")) stances.onIdle = StanceAnimation.fromJson(json.get("onIdle"));
            if (json.has("onWalk")) stances.onWalk = StanceAnimation.fromJson(json.get("onWalk"));
            if (json.has("onSprint")) stances.onSprint = StanceAnimation.fromJson(json.get("onSprint"));
            if (json.has("onJump")) stances.onJump = StanceAnimation.fromJson(json.get("onJump"));
            if (json.has("onSneak")) stances.onSneak = StanceAnimation.fromJson(json.get("onSneak"));
            if (json.has("onRoll")) stances.onRoll = StanceAnimation.fromJson(json.get("onRoll"));
            if (json.has("onDash")) stances.onDash = StanceAnimation.fromJson(json.get("onDash"));
            if (json.has("onKickOff")) stances.onKickOff = StanceAnimation.fromJson(json.get("onKickOff"));
            if (json.has("onAirDash")) stances.onAirDash = StanceAnimation.fromJson(json.get("onAirDash"));
            if (json.has("onAirRoll")) stances.onAirRoll = StanceAnimation.fromJson(json.get("onAirRoll"));
            if (json.has("onVault")) stances.onVault = StanceAnimation.fromJson(json.get("onVault"));
            if (json.has("onBash")) stances.onBash = StanceAnimation.fromJson(json.get("onBash"));
            if (json.has("onParry")) stances.onParry = StanceAnimation.fromJson(json.get("onParry"));
            if (json.has("onParryHit")) stances.onParryHit = StanceAnimation.fromJson(json.get("onParryHit"));
            
            if (json.has("onGrappleHold")) stances.onGrappleHold = StanceAnimation.fromJson(json.get("onGrappleHold"));
            if (json.has("onGrappleMove")) stances.onGrappleMove = StanceAnimation.fromJson(json.get("onGrappleMove"));
            if (json.has("onPowerCharge")) stances.onPowerCharge = StanceAnimation.fromJson(json.get("onPowerCharge"));
            
            if (json.has("onItemUse")) stances.onItemUse = StanceAnimation.fromJson(json.get("onItemUse"));
            if (json.has("onItemRelease")) stances.onItemRelease = StanceAnimation.fromJson(json.get("onItemRelease"));
            if (json.has("onRightClickItem")) stances.onRightClickItem = StanceAnimation.fromJson(json.get("onRightClickItem"));
            
            if (json.has("onUltimateStance")) {
                JsonObject stanceJson = json.getAsJsonObject("onUltimateStance");
                for (Map.Entry<String, JsonElement> entry : stanceJson.entrySet()) {
                    stances.onUltimateStance.put(entry.getKey(), StanceAnimation.fromJson(entry.getValue()));
                }
            }
            
            
            if (json.has("oneHanded")) {
                JsonObject obj = json.getAsJsonObject("oneHanded");
                for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                    stances.oneHanded.put(entry.getKey(), StanceAnimation.fromJson(entry.getValue()));
                }
            }
            if (json.has("dualHanded")) {
                JsonObject obj = json.getAsJsonObject("dualHanded");
                for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                    stances.dualHanded.put(entry.getKey(), StanceAnimation.fromJson(entry.getValue()));
                }
            }
            if (json.has("twoHanded")) {
                JsonObject obj = json.getAsJsonObject("twoHanded");
                for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                    stances.twoHanded.put(entry.getKey(), StanceAnimation.fromJson(entry.getValue()));
                }
            }

            if (json.has("mounted")) {
                JsonObject mountedJson = json.getAsJsonObject("mounted");
                for (Map.Entry<String, JsonElement> entry : mountedJson.entrySet()) {
                    stances.mounted.put(entry.getKey(), StanceAnimation.fromJson(entry.getValue()));
                }
            }
            
            return stances;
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
            merged.onParry = this.onParry != null ? this.onParry.mergeWith(fallback.onParry) : fallback.onParry;
            merged.onParryHit = this.onParryHit != null ? this.onParryHit.mergeWith(fallback.onParryHit) : fallback.onParryHit;
            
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

