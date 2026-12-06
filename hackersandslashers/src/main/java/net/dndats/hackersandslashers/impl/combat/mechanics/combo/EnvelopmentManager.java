package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.loaders.TrailDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.scripting.enums.UsedHand;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages active weapon texture envelopments (overlays/coatings) on entities.
 * Follows the Manager pattern: pure state management and logic, without direct event subscriptions.
 */
public class EnvelopmentManager {

    /**
     * Represents an active envelopment instance running on a specific entity and hand.
     */
    public static class EnvelopmentInstance {
        public final String envelopmentId;
        public final TrailLayer layer;
        public final int durationTicks;
        public final boolean isLeftHand;
        public final ItemStack weapon;
        public int ageTicks;

        public EnvelopmentInstance(String envelopmentId, TrailLayer layer, int durationTicks, boolean isLeftHand, ItemStack weapon) {
            this.envelopmentId = envelopmentId;
            this.layer = layer;
            this.durationTicks = Math.max(1, durationTicks);
            this.isLeftHand = isLeftHand;
            this.weapon = weapon != null ? weapon.copy() : ItemStack.EMPTY;
            this.ageTicks = 0;
        }

        public boolean isFinished() {
            return ageTicks >= durationTicks;
        }

        /**
         * Computes the normalized animation progress from 0.0 to 1.0.
         *
         * @param partialTicks Current frame partial tick.
         * @return Normalized progress in range [0.0, 1.0).
         */
        public float getProgress(float partialTicks) {
            float current = ageTicks + partialTicks;
            return Mth.clamp(current / (float) durationTicks, 0.0f, 0.9999f);
        }
    }

    /**
     * Map of entity ID -> (isLeftHand -> EnvelopmentInstance)
     */
    private static final Map<Integer, Map<Boolean, EnvelopmentInstance>> ACTIVE_ENVELOPMENTS = new ConcurrentHashMap<>();

    /**
     * Triggers a weapon envelopment from an action callback (e.g. from attackEvents).
     * Ensures non-stacking behavior: if an envelopment is already active and playing on this hand,
     * the new trigger is ignored so the full animation executes cleanly.
     *
     * @param player The player executing the attack.
     * @param params JSON parameters containing the envelopment ID and optional duration.
     */
    public static void triggerEnvelopment(Player player, JsonObject params) {
        if (player == null || params == null) {
            return;
        }

        String envelopmentId = resolveVfxId(params);
        if (envelopmentId == null || envelopmentId.isEmpty()) {
            return;
        }

        ClientCombatState state = ComboManager.getState(player);
        if (state != null && state.isPowerAttackCharging && state.currentChargingStep != null) {
            if (state.currentChargingStep.usedHand == UsedHand.BOTH) {
                applyEnvelopmentToHand(player, params, envelopmentId, false);
                applyEnvelopmentToHand(player, params, envelopmentId, true);
                return;
            }
            applyEnvelopmentToHand(player, params, envelopmentId, state.currentChargingStep.usedHand == UsedHand.LEFT);
            return;
        }

        WeaponComboStep lastStep = PlayerHelper.lastComboStep(player);
        if (lastStep != null && lastStep.usedHand == UsedHand.BOTH) {
            applyEnvelopmentToHand(player, params, envelopmentId, false);
            applyEnvelopmentToHand(player, params, envelopmentId, true);
            return;
        }

        boolean isLeftHand = PlayerHelper.wasLastAttackLeftHanded(player);
        applyEnvelopmentToHand(player, params, envelopmentId, isLeftHand);
    }

    private static void applyEnvelopmentToHand(Player player, JsonObject params, String envelopmentId, boolean isLeftHand) {
        ItemStack weapon = isLeftHand ? player.getOffhandItem() : player.getMainHandItem();
        if (weapon.isEmpty() || ItemHelper.resolveScriptStats(weapon, player) == null) {
            return;
        }

        EnvelopmentInstance current = getActiveEnvelopment(player, isLeftHand);
        if (current != null && !current.isFinished()) {
            return;
        }

        TrailDefinition def = TrailDefinitionLoader.INSTANCE.getTrail(ScriptIdHelper.resolveScriptId(envelopmentId));
        if (def == null || def.getEffectiveEnvelopmentLayers().isEmpty()) {
            return;
        }

        TrailLayer matchedLayer = null;
        for (TrailLayer layer : def.getEffectiveEnvelopmentLayers()) {
            TrailLayer resolved = layer.resolveVariant(player, weapon);
            if (resolved != null) {
                matchedLayer = resolved;
                break;
            }
        }

        if (matchedLayer == null) {
            return;
        }

        int durationTicks = params.has("durationTicks")
                ? params.get("durationTicks").getAsInt()
                : (matchedLayer.getAnimation() != null ? matchedLayer.getAnimation().totalFrames : 7);

        EnvelopmentInstance instance = new EnvelopmentInstance(envelopmentId, matchedLayer, durationTicks, isLeftHand, weapon);

        ACTIVE_ENVELOPMENTS.computeIfAbsent(player.getId(), k -> new ConcurrentHashMap<>()).put(isLeftHand, instance);
    }

    private static String resolveVfxId(JsonObject params) {
        for (String key : new String[]{"envelopment", "weaponVfx", "weapon_vfx", "vfx"}) {
            if (params.has(key) && !params.get(key).isJsonNull()) {
                var el = params.get(key);
                if (el.isJsonPrimitive()) {
                    return el.getAsString();
                }
                if (el.isJsonObject()) {
                    JsonObject obj = el.getAsJsonObject();
                    if (obj.has("id") && obj.get("id").isJsonPrimitive()) {
                        return obj.get("id").getAsString();
                    }
                }
            }
        }
        return null;
    }

    /**
     * Updates active envelopment lifetimes. Called on client tick by ClientHandler.
     */
    public static void tickClient() {
        if (ACTIVE_ENVELOPMENTS.isEmpty()) {
            return;
        }

        Iterator<Map.Entry<Integer, Map<Boolean, EnvelopmentInstance>>> entityIterator = ACTIVE_ENVELOPMENTS.entrySet().iterator();
        while (entityIterator.hasNext()) {
            Map.Entry<Integer, Map<Boolean, EnvelopmentInstance>> entry = entityIterator.next();
            Map<Boolean, EnvelopmentInstance> handMap = entry.getValue();

            handMap.values().removeIf(instance -> {
                instance.ageTicks++;
                return instance.isFinished();
            });

            if (handMap.isEmpty()) {
                entityIterator.remove();
            }
        }
    }

    /**
     * Retrieves the active envelopment instance for an entity and hand if one is playing.
     *
     * @param entity The living entity holding the weapon.
     * @param isLeftHand True for offhand, false for main hand.
     * @return The active instance, or null if finished or none exists.
     */
    public static EnvelopmentInstance getActiveEnvelopment(LivingEntity entity, boolean isLeftHand) {
        if (entity == null) {
            return null;
        }

        Map<Boolean, EnvelopmentInstance> handMap = ACTIVE_ENVELOPMENTS.get(entity.getId());
        if (handMap == null) {
            return null;
        }

        EnvelopmentInstance instance = handMap.get(isLeftHand);
        if (instance != null && !instance.isFinished()) {
            return instance;
        }

        return null;
    }

    /**
     * Clears the active envelopment for a specific entity and hand.
     */
    public static void clearEnvelopment(LivingEntity entity, boolean isLeftHand) {
        if (entity == null) return;
        Map<Boolean, EnvelopmentInstance> handMap = ACTIVE_ENVELOPMENTS.get(entity.getId());
        if (handMap != null) {
            handMap.remove(isLeftHand);
            if (handMap.isEmpty()) {
                ACTIVE_ENVELOPMENTS.remove(entity.getId());
            }
        }
    }

    /**
     * Clears all active envelopments for a specific entity.
     */
    public static void clearAllEnvelopments(LivingEntity entity) {
        if (entity == null) return;
        ACTIVE_ENVELOPMENTS.remove(entity.getId());
    }

    /**
     * Clears all active envelopments globally.
     */
    public static void clearAll() {
        ACTIVE_ENVELOPMENTS.clear();
    }
}
