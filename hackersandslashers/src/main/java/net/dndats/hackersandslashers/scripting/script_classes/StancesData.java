package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.minecraft.world.entity.player.Player;
import java.util.HashMap;
import java.util.Map;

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

        @HnsProperty("onIdle")
        public StanceAnimation onIdle;
        @HnsProperty("onWalk")
        public StanceAnimation onWalk;
        @HnsProperty("onSprint")
        public StanceAnimation onSprint;
        @HnsProperty("onJump")
        public StanceAnimation onJump;
        @HnsProperty("onSneak")
        public StanceAnimation onSneak;
        @HnsProperty("onRoll")
        public StanceAnimation onRoll;
        @HnsProperty("onAirRoll")
        public StanceAnimation onAirRoll;
        @HnsProperty("onDefense")
        public StanceAnimation onDefense;

        @HnsProperty("onGrappleHold")
        public StanceAnimation onGrappleHold;
        @HnsProperty("onGrappleMove")
        public StanceAnimation onGrappleMove;

        @HnsProperty("onItemUse")
        public StanceAnimation onItemUse;
        @HnsProperty("onItemRelease")
        public StanceAnimation onItemRelease;
        @HnsProperty("onRightClickItem")
        public StanceAnimation onRightClickItem;
        @HnsProperty("onInspect")
        public StanceAnimation onInspect;

        @HnsProperty("mounted")
        public Map<String, StanceAnimation> mounted = new HashMap<>();

        private String getContextualAnim(Player player, boolean isFirstPerson, String key, StanceAnimation fallback) {
            if (isMounted(player) && mounted.containsKey(key)) return mounted.get(key).get(isFirstPerson);
            return fallback != null ? fallback.get(isFirstPerson) : null;
        }

        private boolean isMounted(Player player) {
            return player != null && PlayerHelper.isMounted(player);
        }

        public String getOnIdle(Player player) {
            return getOnIdle(player, false);
        }
        public String getOnIdle(Player player, boolean isFirstPerson) {
            return getContextualAnim(player, isFirstPerson, "onIdle", onIdle);
        }

        

        public String getOnWalk(Player player) {
            return getOnWalk(player, false);
        }
        public String getOnWalk(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onWalk", onWalk);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        public String getOnSprint(Player player) {
            return getOnSprint(player, false);
        }
        public String getOnSprint(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onSprint", onSprint);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        public String getOnJump(Player player) {
            return getOnJump(player, false);
        }
        public String getOnJump(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onJump", onJump);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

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

        public String getOnDefense(Player player) {
            return getOnDefense(player, false);
        }
        public String getOnDefense(Player player, boolean isFirstPerson) {
            String anim = getContextualAnim(player, isFirstPerson, "onDefense", onDefense);
            if (anim == null && isFirstPerson) return getOnIdle(player, true);
            return anim;
        }

        public String getExplicitOnDefense(Player player, boolean isFirstPerson) {
            return getContextualAnim(player, isFirstPerson, "onDefense", onDefense);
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

        public String getOnInspect(Player player) {
            return getOnInspect(player, false);
        }

        public String getOnInspect(Player player, boolean isFirstPerson) {
            return getContextualAnim(player, isFirstPerson, "onInspect", onInspect);
        }

        @HnsPostLoad
        private void pruneEmptyAnimations() {
            this.onIdle = prune(this.onIdle);
            this.onWalk = prune(this.onWalk);
            this.onSprint = prune(this.onSprint);
            this.onJump = prune(this.onJump);
            this.onSneak = prune(this.onSneak);
            this.onRoll = prune(this.onRoll);
            this.onAirRoll = prune(this.onAirRoll);
            this.onDefense = prune(this.onDefense);
            this.onGrappleHold = prune(this.onGrappleHold);
            this.onGrappleMove = prune(this.onGrappleMove);
            this.onItemUse = prune(this.onItemUse);
            this.onItemRelease = prune(this.onItemRelease);
            this.onRightClickItem = prune(this.onRightClickItem);
            this.onInspect = prune(this.onInspect);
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

        public StancesData mergeWith(StancesData fallback) {
            if (fallback == null) return this;
            StancesData merged = new StancesData();
            merged.onIdle = this.onIdle != null ? this.onIdle.mergeWith(fallback.onIdle) : fallback.onIdle;
            merged.onWalk = this.onWalk != null ? this.onWalk.mergeWith(fallback.onWalk) : fallback.onWalk;
            merged.onSprint = this.onSprint != null ? this.onSprint.mergeWith(fallback.onSprint) : fallback.onSprint;
            merged.onJump = this.onJump != null ? this.onJump.mergeWith(fallback.onJump) : fallback.onJump;
            merged.onSneak = this.onSneak != null ? this.onSneak.mergeWith(fallback.onSneak) : fallback.onSneak;
            merged.onRoll = this.onRoll != null ? this.onRoll.mergeWith(fallback.onRoll) : fallback.onRoll;
            merged.onAirRoll = this.onAirRoll != null ? this.onAirRoll.mergeWith(fallback.onAirRoll) : fallback.onAirRoll;
            merged.onDefense = this.onDefense != null ? this.onDefense.mergeWith(fallback.onDefense) : fallback.onDefense;

            merged.onGrappleHold = this.onGrappleHold != null ? this.onGrappleHold.mergeWith(fallback.onGrappleHold) : fallback.onGrappleHold;
            merged.onGrappleMove = this.onGrappleMove != null ? this.onGrappleMove.mergeWith(fallback.onGrappleMove) : fallback.onGrappleMove;
            merged.onItemUse = this.onItemUse != null ? this.onItemUse.mergeWith(fallback.onItemUse) : fallback.onItemUse;
            merged.onItemRelease = this.onItemRelease != null ? this.onItemRelease.mergeWith(fallback.onItemRelease) : fallback.onItemRelease;
            merged.onRightClickItem = this.onRightClickItem != null ? this.onRightClickItem.mergeWith(fallback.onRightClickItem) : fallback.onRightClickItem;
            merged.onInspect = this.onInspect != null ? this.onInspect.mergeWith(fallback.onInspect) : fallback.onInspect;
            merged.mounted.putAll(this.mounted);
            if (fallback.mounted != null) {
                for (Map.Entry<String, StanceAnimation> entry : fallback.mounted.entrySet()) {
                    merged.mounted.putIfAbsent(entry.getKey(), entry.getValue());
                }
            }
            return merged;
        }
    }

