package net.dndats.hackersandslashers.impl.combat.mechanics.ability;

import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncAbilityCooldown;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncActiveAbilities;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketUltimateStateSync;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper.ResolvedAbility;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatEventDispatcher;
import net.dndats.hackersandslashers.impl.combat.resources.style.StyleResourceHelper;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Unified runtime manager governing the activation, cooldowns, active durations, and
 * lifecycle event dispatching ({@code PRE} / {@code DURING} / {@code POST}) for all
 * triggerable {@link Ability} instances ({@code ACTIVE} skills and {@code ULTIMATE} finishers).
 */
public final class AbilityManager {

    /**
     * Tracks an ongoing timed ability execution attached to a player.
     */
    public static final class ActiveAbilityInstance {
        private final ResourceLocation id;
        private final Ability ability;
        @Nullable
        private final Map<String, Object> paramOverrides;
        private final boolean weaponBound;
        private final int maxDurationTicks;
        private final int styleDrainStart;
        private final int styleDrainAmount;
        private int remainingTicks;

        public ActiveAbilityInstance(
                ResourceLocation id,
                Ability ability,
                @Nullable Map<String, Object> paramOverrides,
                boolean weaponBound,
                int durationTicks
        ) {
            this(id, ability, paramOverrides, weaponBound, durationTicks, 0, 0);
        }

        public ActiveAbilityInstance(
                ResourceLocation id,
                Ability ability,
                @Nullable Map<String, Object> paramOverrides,
                boolean weaponBound,
                int durationTicks,
                int styleDrainStart,
                int styleDrainAmount
        ) {
            this.id = id;
            this.ability = ability;
            this.paramOverrides = paramOverrides;
            this.weaponBound = weaponBound;
            this.maxDurationTicks = Math.max(0, durationTicks);
            this.styleDrainStart = Math.max(0, styleDrainStart);
            this.styleDrainAmount = Math.max(0, Math.min(this.styleDrainStart, styleDrainAmount));
            this.remainingTicks = Math.max(0, durationTicks);
        }

        public ResourceLocation getId() {
            return this.id;
        }

        public Ability getAbility() {
            return this.ability;
        }

        @Nullable
        public Map<String, Object> getParamOverrides() {
            return this.paramOverrides;
        }

        public boolean isWeaponBound() {
            return this.weaponBound;
        }

        public int getMaxDurationTicks() {
            return this.maxDurationTicks;
        }

        public int getRemainingTicks() {
            return this.remainingTicks;
        }

        public boolean isUltimate() {
            return this.ability != null && this.ability.isUltimate();
        }

        public boolean hasStyleDrain() {
            return this.maxDurationTicks > 0 && this.styleDrainAmount > 0;
        }

        public int getStyleTargetAfterDrain() {
            return Math.max(0, this.styleDrainStart - this.styleDrainAmount);
        }

        /**
         * Computes the proportional Style Points remaining for the current tick of a timed ultimate.
         */
        public int computeTargetStylePoints() {
            return computeTargetStylePointsForRemaining(this.remainingTicks);
        }

        /**
         * Computes the proportional Style Points corresponding to an explicit remaining tick count.
         */
        public int computeTargetStylePointsForRemaining(int remaining) {
            if (!hasStyleDrain()) {
                return this.styleDrainStart;
            }
            int clampedRemaining = Math.max(0, Math.min(this.maxDurationTicks, remaining));
            int remainingDrain = (int) Math.round((double) this.styleDrainAmount * clampedRemaining / this.maxDurationTicks);
            return getStyleTargetAfterDrain() + remainingDrain;
        }

        void decrementTicks() {
            this.remainingTicks--;
        }
    }

    private static final Map<UUID, List<ActiveAbilityInstance>> ACTIVE_ABILITIES = new ConcurrentHashMap<>();
    private static final Map<UUID, List<ActiveAbilityInstance>> CLIENT_ACTIVE_ABILITIES = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<ResourceLocation, Integer>> COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<ResourceLocation, Integer>> CLIENT_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAST_SELECTED_SLOTS = new ConcurrentHashMap<>();

    private AbilityManager() {
    }

    /**
     * Attempts to activate the triggerable ability bound to {@code keybind} (e.g. {@code "ultimate"},
     * {@code "ability_1"}..{@code "ability_4"}) on {@code player}.
     *
     * @return {@code true} if activation succeeded.
     */
    public static boolean activateByKeybind(@Nullable Player player, @Nullable String keybind) {
        return activateByKeybind(player, keybind, Collections.emptyMap());
    }

    /**
     * Attempts to activate the triggerable ability bound to {@code keybind} (e.g. {@code "ultimate"},
     * {@code "ability_1"}..{@code "ability_4"}) on {@code player}, forwarding client trigger parameters.
     *
     * @return {@code true} if activation succeeded.
     */
    public static boolean activateByKeybind(
            @Nullable Player player,
            @Nullable String keybind,
            @Nullable Map<String, Object> triggerParams
    ) {
        if (player == null || keybind == null || keybind.isBlank()
                || (player.level() != null && player.level().isClientSide())) {
            return false;
        }

        ResolvedAbility resolved = AbilityHelper.findAbilityByKeybind(player, keybind);
        if (resolved != null) {
            return tryActivateAbility(player, resolved, triggerParams);
        }

        // Preserve legacy unscripted Ultimate fallback when no custom ultimate is attached
        if ("ultimate".equalsIgnoreCase(keybind.trim())
                && !isUltimateActive(player)
                && StyleResourceHelper.getStylePoints(player) >= StyleResourceHelper.getMaxStylePoints()) {
            setUltimateState(player, true);
            return true;
        }
        return false;
    }

    /**
     * Legacy helper alias triggering the weapon's bound {@code "ultimate"} keybind.
     */
    public static void consumeStyle(@Nullable Player player) {
        activateByKeybind(player, "ultimate");
    }

    /**
     * Attempts to activate a standalone {@link Ability} with no weapon parameter overrides.
     */
    public static boolean tryActivateAbility(@Nullable Player player, @Nullable Ability ability) {
        if (ability == null) {
            return false;
        }
        return tryActivateAbility(player, new ResolvedAbility(ability, null, true, ability.getKeybind()));
    }

    /**
     * Validates cooldowns and resource costs, consumes resources, starts any configured duration timer,
     * and dispatches {@code Ability.PRE} (and immediate {@code Ability.POST} for instant abilities).
     */
    public static boolean tryActivateAbility(@Nullable Player player, @Nullable ResolvedAbility resolved) {
        return tryActivateAbility(player, resolved, Collections.emptyMap());
    }

    /**
     * Validates cooldowns and resource costs, consumes resources, starts any configured duration timer,
     * and dispatches {@code Ability.PRE} (and immediate {@code Ability.POST} for instant abilities)
     * with optional trigger-time parameters (such as movement direction and attack state).
     */
    public static boolean tryActivateAbility(
            @Nullable Player player,
            @Nullable ResolvedAbility resolved,
            @Nullable Map<String, Object> triggerParams
    ) {
        if (player == null || resolved == null || resolved.ability() == null) {
            return false;
        }
        Ability ability = resolved.ability();
        if (!ability.isActiveTriggerable()) {
            return false;
        }

        ResourceLocation abilityId = ability.getId();
        if (abilityId == null || isAbilityActive(player, abilityId) || isOnCooldown(player, abilityId)) {
            return false;
        }
        if (ability.isUltimate() && isUltimateActive(player)) {
            return false;
        }
        if (!AbilityHelper.consumeAbilityCosts(player, ability)) {
            return false;
        }

        if (ability.getCooldownTicks() > 0) {
            startCooldown(player, abilityId, ability.getCooldownTicks());
        }

        ItemStack weapon = player.getMainHandItem();
        Map<String, Object> effectiveStatics = AbilityHelper.mergeAbilityParameters(ability, resolved.paramOverrides());
        Map<String, Object> castParams = new HashMap<>(triggerParams != null ? triggerParams : Collections.emptyMap());
        castParams.putIfAbsent("abilityId", abilityId.toString());
        String sourceKey = buildSourceKey(ability);

        if (ability.getDurationTicks() <= 0) {
            CombatEventDispatcher.dispatchScriptableObject(
                    player, null, weapon, ability, sourceKey,
                    CombatEventRegistry.ABILITY, EventPhase.PRE, castParams, effectiveStatics
            );
            CombatEventDispatcher.dispatchScriptableObject(
                    player, null, weapon, ability, sourceKey,
                    CombatEventRegistry.ABILITY, EventPhase.POST, castParams, effectiveStatics
            );
            if (ability.isUltimate()) {
                setUltimateState(player, false);
            }
            return true;
        }

        int styleDrainStart = 0;
        int styleDrainAmount = 0;
        if (ability.isUltimate()) {
            int effectiveStyleCost = AbilityHelper.resolveEffectiveRequiredStyle(ability);
            if (effectiveStyleCost > 0) {
                styleDrainStart = StyleResourceHelper.getStylePoints(player);
                styleDrainAmount = Math.min(styleDrainStart, effectiveStyleCost);
            }
        }

        ActiveAbilityInstance instance = new ActiveAbilityInstance(
                abilityId, ability, effectiveStatics, resolved.weaponBound(),
                ability.getDurationTicks(), styleDrainStart, styleDrainAmount
        );
        ACTIVE_ABILITIES.computeIfAbsent(player.getUUID(), id -> new CopyOnWriteArrayList<>()).add(instance);
        syncActiveAbilitiesToClient(player);

        if (ability.isUltimate()) {
            setUltimateState(player, true);
        }

        CombatEventDispatcher.dispatchScriptableObject(
                player, null, weapon, ability, sourceKey,
                CombatEventRegistry.ABILITY, EventPhase.PRE, castParams, effectiveStatics
        );
        return true;
    }

    /**
     * Ticks all active ability durations and cooldown timers for {@code player} each server tick.
     */
    public static void tickAbilities(@Nullable Player player) {
        if (player == null || (player.level() != null && player.level().isClientSide())) {
            return;
        }

        tickCooldowns(player.getUUID());

        List<ActiveAbilityInstance> activeList = ACTIVE_ABILITIES.get(player.getUUID());
        if (activeList == null || activeList.isEmpty()) {
            return;
        }

        ItemStack weapon = player.getMainHandItem();
        for (ActiveAbilityInstance instance : activeList) {
            Ability ability = instance.getAbility();
            String sourceKey = buildSourceKey(ability);
            Map<String, Object> tickParams = instance.getId() != null
                    ? Map.of("abilityId", instance.getId().toString())
                    : Collections.emptyMap();
            CombatEventDispatcher.dispatchScriptableObject(
                    player, null, weapon, ability, sourceKey,
                    CombatEventRegistry.ABILITY, EventPhase.DURING, tickParams, instance.getParamOverrides()
            );

            if (instance.getRemainingTicks() > 0) {
                instance.decrementTicks();
                syncGradualStyleDrain(player, instance);
                if (instance.getRemainingTicks() <= 0) {
                    endActiveAbility(player, instance);
                }
            }
        }
    }

    /**
     * Ends a single active ability instance, dispatching {@code Ability.POST} and clearing any ultimate stance state.
     */
    public static void endActiveAbility(@Nullable Player player, @Nullable ActiveAbilityInstance instance) {
        if (player == null || instance == null) {
            return;
        }
        List<ActiveAbilityInstance> list = ACTIVE_ABILITIES.get(player.getUUID());
        boolean removed = list != null && list.remove(instance);
        if (!removed) {
            return;
        }
        if (list.isEmpty()) {
            ACTIVE_ABILITIES.remove(player.getUUID());
        }
        syncActiveAbilitiesToClient(player);

        if (instance.hasStyleDrain()) {
            byte endStyle = (byte) instance.getStyleTargetAfterDrain();
            if (StyleResourceHelper.getStylePoints(player) > endStyle) {
                StyleResourceHelper.setStylePoints(player, endStyle);
            }
        }

        Ability ability = instance.getAbility();
        if (ability != null) {
            Map<String, Object> endParams = instance.getId() != null
                    ? Map.of("abilityId", instance.getId().toString())
                    : Collections.emptyMap();
            CombatEventDispatcher.dispatchScriptableObject(
                    player, null, player.getMainHandItem(), ability, buildSourceKey(ability),
                    CombatEventRegistry.ABILITY, EventPhase.POST, endParams, instance.getParamOverrides()
            );
        }
        if (instance.isUltimate()) {
            FightStyleManager.clearRedirectedStyle(player);
            if (!hasAnyActiveUltimate(player)) {
                setUltimateState(player, false);
            }
        }
    }

    /**
     * Checks whether the player switched hotbar slots, resetting Style and cancelling weapon-bound active abilities.
     */
    public static void checkWeaponSlotChange(@Nullable Player player) {
        if (player == null || (player.level() != null && player.level().isClientSide())) {
            return;
        }
        int currentSlot = player.getInventory().selected;
        Integer lastSlot = LAST_SELECTED_SLOTS.put(player.getUUID(), currentSlot);
        if (lastSlot != null && lastSlot != currentSlot) {
            StyleResourceHelper.resetStyle(player);
            cancelWeaponBoundAbilities(player);
        }
    }

    /**
     * Cancels all active weapon-bound abilities on {@code player} while keeping rune/passive abilities intact.
     */
    public static void cancelWeaponBoundAbilities(@Nullable Player player) {
        cancelMatchingAbilities(player, true);
    }

    /**
     * Cancels every active ability running on {@code player} (e.g. on death or item toss).
     */
    public static void cancelAllAbilities(@Nullable Player player) {
        cancelMatchingAbilities(player, false);
    }

    public static void cancelAbilityById(@Nullable Player player, @Nullable ResourceLocation abilityId) {
        if (player == null || abilityId == null) {
            return;
        }
        List<ActiveAbilityInstance> activeList = ACTIVE_ABILITIES.get(player.getUUID());
        if (activeList == null || activeList.isEmpty()) {
            return;
        }
        List<ActiveAbilityInstance> toCancel = new ArrayList<>();
        for (ActiveAbilityInstance instance : activeList) {
            if (abilityId.equals(instance.getId())) {
                toCancel.add(instance);
            }
        }
        for (ActiveAbilityInstance instance : toCancel) {
            endActiveAbility(player, instance);
        }
    }

    private static void cancelMatchingAbilities(@Nullable Player player, boolean weaponBoundOnly) {
        if (player == null) {
            return;
        }
        List<ActiveAbilityInstance> activeList = ACTIVE_ABILITIES.get(player.getUUID());
        if (activeList != null && !activeList.isEmpty()) {
            List<ActiveAbilityInstance> toCancel = new ArrayList<>();
            for (ActiveAbilityInstance instance : activeList) {
                if (!weaponBoundOnly || instance.isWeaponBound()) {
                    toCancel.add(instance);
                }
            }
            for (ActiveAbilityInstance instance : toCancel) {
                endActiveAbility(player, instance);
            }
        }
        if (isUltimateActive(player) && !hasAnyActiveUltimate(player)) {
            FightStyleManager.clearRedirectedStyle(player);
            setUltimateState(player, false);
        }
    }

    /**
     * Reconciles persisted ultimate and Style state when a player logs into a world,
     * clearing any stale {@code IS_ULTIMATE_ACTIVE} flag left behind from a prior session
     * and syncing authoritative values to the client.
     */
    public static void reconcilePlayerStateOnLogin(@Nullable Player player) {
        if (player == null || (player.level() != null && player.level().isClientSide())) {
            return;
        }
        if (isUltimateActive(player) && !hasAnyActiveUltimate(player)) {
            FightStyleManager.clearRedirectedStyle(player);
            setUltimateState(player, false);
        } else if (player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketUltimateStateSync(isUltimateActive(player)));
        }
        StyleResourceHelper.syncStyleToClient(player);
    }

    public static void clearPlayer(@Nullable UUID uuid) {
        if (uuid == null) {
            return;
        }
        LAST_SELECTED_SLOTS.remove(uuid);
        ACTIVE_ABILITIES.remove(uuid);
        CLIENT_ACTIVE_ABILITIES.remove(uuid);
        COOLDOWNS.remove(uuid);
        CLIENT_COOLDOWNS.remove(uuid);
        FightStyleManager.clearPlayer(uuid);
    }

    public static List<ActiveAbilityInstance> getActiveAbilities(@Nullable Player player) {
        if (player == null) {
            return List.of();
        }
        Map<UUID, List<ActiveAbilityInstance>> sourceMap = isClientSidePlayer(player) ? CLIENT_ACTIVE_ABILITIES : ACTIVE_ABILITIES;
        List<ActiveAbilityInstance> list = sourceMap.get(player.getUUID());
        return list != null ? Collections.unmodifiableList(list) : List.of();
    }

    /**
     * Replaces the client-mirrored active ability instances from the server's active ID list.
     */
    public static void applySyncedActiveAbilities(@Nullable Player player, @Nullable List<ResourceLocation> activeAbilityIds) {
        if (player == null) {
            return;
        }
        if (activeAbilityIds == null || activeAbilityIds.isEmpty()) {
            CLIENT_ACTIVE_ABILITIES.remove(player.getUUID());
            return;
        }
        List<ActiveAbilityInstance> synced = new CopyOnWriteArrayList<>();
        for (ResourceLocation abilityId : activeAbilityIds) {
            if (abilityId == null) {
                continue;
            }
            Ability ability = AbilityLoader.INSTANCE.getAbility(abilityId);
            if (ability == null) {
                continue;
            }
            synced.add(new ActiveAbilityInstance(
                    abilityId,
                    ability,
                    AbilityHelper.mergeAbilityParameters(ability, null),
                    false,
                    ability.getDurationTicks(),
                    0,
                    0
            ));
        }
        if (synced.isEmpty()) {
            CLIENT_ACTIVE_ABILITIES.remove(player.getUUID());
        } else {
            CLIENT_ACTIVE_ABILITIES.put(player.getUUID(), synced);
        }
    }

    private static void syncActiveAbilitiesToClient(Player player) {
        if (player.level() != null && !player.level().isClientSide()
                && player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            List<ActiveAbilityInstance> active = ACTIVE_ABILITIES.get(player.getUUID());
            List<ResourceLocation> ids = new ArrayList<>();
            if (active != null) {
                for (ActiveAbilityInstance instance : active) {
                    if (instance.getId() != null) {
                        ids.add(instance.getId());
                    }
                }
            }
            PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketSyncActiveAbilities(ids));
        }
    }

    @Nullable
    public static Ability getActiveUltimate(@Nullable Player player) {
        for (ActiveAbilityInstance instance : getActiveAbilities(player)) {
            if (instance.isUltimate()) {
                return instance.getAbility();
            }
        }
        return null;
    }

    public static boolean isAbilityActive(@Nullable Player player, @Nullable ResourceLocation abilityId) {
        if (player == null || abilityId == null) {
            return false;
        }
        for (ActiveAbilityInstance instance : getActiveAbilities(player)) {
            if (abilityId.equals(instance.getId())) {
                return true;
            }
        }
        return false;
    }

    public static boolean isEnergyDecayFrozen(@Nullable Player player) {
        return isUltimateActive(player) || hasAnyActiveUltimate(player);
    }

    private static void syncGradualStyleDrain(Player player, ActiveAbilityInstance instance) {
        if (!instance.hasStyleDrain()) {
            return;
        }
        byte targetStyle = (byte) instance.computeTargetStylePoints();
        if (StyleResourceHelper.getStylePoints(player) != targetStyle) {
            StyleResourceHelper.setStylePoints(player, targetStyle);
        }
    }

    public static boolean isOnCooldown(@Nullable Player player, @Nullable ResourceLocation abilityId) {
        return getRemainingCooldownTicks(player, abilityId) > 0;
    }

    /**
     * Clears any active cooldown for {@code abilityId} on {@code player} and synchronizes the reset to the client.
     *
     * @param player    Target player.
     * @param abilityId Identifier of the ability whose cooldown should be cleared.
     */
    public static void resetCooldown(@Nullable Player player, @Nullable ResourceLocation abilityId) {
        if (player == null || abilityId == null) {
            return;
        }
        Map<UUID, Map<ResourceLocation, Integer>> targetMap = isClientSidePlayer(player) ? CLIENT_COOLDOWNS : COOLDOWNS;
        Map<ResourceLocation, Integer> playerCooldowns = targetMap.get(player.getUUID());
        if (playerCooldowns != null) {
            playerCooldowns.remove(abilityId);
            if (playerCooldowns.isEmpty()) {
                targetMap.remove(player.getUUID());
            }
        }
        syncCooldownToClient(player, abilityId, 0);
    }

    public static int getRemainingCooldownTicks(@Nullable Player player, @Nullable ResourceLocation abilityId) {
        if (player == null || abilityId == null) {
            return 0;
        }
        Map<UUID, Map<ResourceLocation, Integer>> targetMap = isClientSidePlayer(player) ? CLIENT_COOLDOWNS : COOLDOWNS;
        Map<ResourceLocation, Integer> playerCooldowns = targetMap.get(player.getUUID());
        return playerCooldowns != null ? Math.max(0, playerCooldowns.getOrDefault(abilityId, 0)) : 0;
    }

    public static void startCooldown(@Nullable Player player, @Nullable ResourceLocation abilityId, int ticks) {
        if (player == null || abilityId == null || ticks <= 0) {
            return;
        }
        Map<UUID, Map<ResourceLocation, Integer>> targetMap = isClientSidePlayer(player) ? CLIENT_COOLDOWNS : COOLDOWNS;
        targetMap.computeIfAbsent(player.getUUID(), id -> new ConcurrentHashMap<>()).put(abilityId, ticks);
        syncCooldownToClient(player, abilityId, ticks);
    }

    /**
     * Applies a server-synchronized cooldown tick value on the client side.
     */
    public static void applySyncedCooldown(@Nullable Player player, @Nullable ResourceLocation abilityId, int remainingTicks) {
        if (player == null || abilityId == null) {
            return;
        }
        if (remainingTicks <= 0) {
            Map<ResourceLocation, Integer> playerCooldowns = CLIENT_COOLDOWNS.get(player.getUUID());
            if (playerCooldowns != null) {
                playerCooldowns.remove(abilityId);
                if (playerCooldowns.isEmpty()) {
                    CLIENT_COOLDOWNS.remove(player.getUUID());
                }
            }
            return;
        }
        CLIENT_COOLDOWNS.computeIfAbsent(player.getUUID(), id -> new ConcurrentHashMap<>()).put(abilityId, remainingTicks);
    }

    /**
     * Advances client-mirrored ability cooldown timers each client tick.
     */
    public static void tickClientCooldowns(@Nullable Player player) {
        if (player == null || player.level() == null || !player.level().isClientSide()) {
            return;
        }
        tickCooldownMap(CLIENT_COOLDOWNS, player.getUUID());
    }

    private static boolean isClientSidePlayer(Player player) {
        return player.level() != null && player.level().isClientSide();
    }

    private static void syncCooldownToClient(Player player, ResourceLocation abilityId, int ticks) {
        if (player.level() != null && !player.level().isClientSide()
                && player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketSyncAbilityCooldown(abilityId, Math.max(0, ticks)));
        }
    }

    public static void setUltimateState(@Nullable Player player, boolean active) {
        if (player == null) {
            return;
        }
        boolean wasActive = isUltimateActive(player);
        player.setData(ModDataAttachments.IS_ULTIMATE_ACTIVE, active);

        if (active && !wasActive) {
            PlayerHelper.setComboIndex(player, 0);
        }

        if (player.level() != null && !player.level().isClientSide()
                && player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketUltimateStateSync(active));
        }
    }

    public static boolean isUltimateActive(@Nullable Player player) {
        return player != null && player.getData(ModDataAttachments.IS_ULTIMATE_ACTIVE);
    }

    private static boolean hasAnyActiveUltimate(Player player) {
        return getActiveUltimate(player) != null;
    }

    private static void tickCooldowns(UUID uuid) {
        tickCooldownMap(COOLDOWNS, uuid);
    }

    private static void tickCooldownMap(Map<UUID, Map<ResourceLocation, Integer>> targetMap, UUID uuid) {
        Map<ResourceLocation, Integer> playerCooldowns = targetMap.get(uuid);
        if (playerCooldowns == null || playerCooldowns.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<ResourceLocation, Integer>> it = playerCooldowns.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ResourceLocation, Integer> entry = it.next();
            int next = entry.getValue() - 1;
            if (next <= 0) {
                it.remove();
            } else {
                entry.setValue(next);
            }
        }
        if (playerCooldowns.isEmpty()) {
            targetMap.remove(uuid);
        }
    }

    private static String buildSourceKey(Ability ability) {
        String prefix = ability.isUltimate() ? "ultimate_" : "ability_";
        return prefix + (ability.getId() != null ? ability.getId() : "unknown");
    }
}
