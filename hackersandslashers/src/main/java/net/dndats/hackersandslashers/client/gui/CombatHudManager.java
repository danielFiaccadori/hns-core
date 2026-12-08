package net.dndats.hackersandslashers.client.gui;

import com.mojang.blaze3d.platform.Window;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.handlers.keybinds.DefenseKeybindHandler;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper.ResolvedAbility;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.defense.DefenseManager;
import net.dndats.hackersandslashers.impl.combat.resources.style.StyleResourceHelper;
import net.dndats.hackersandslashers.scripting.components.AbilityHudComponent;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.utils.helper.CombatHudHelper;
import net.dndats.hackersandslashers.utils.helper.CombatHudHelper.MaskedTexture;
import net.dndats.hackersandslashers.utils.helper.CombatHudKeybindHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hnscript.data.PlayerScriptData;
import net.dndats.hnscript.setup.HnsDataAttachments;
import net.dndats.hnscript.utils.helper.HnsTimeHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Client manager centralizing logic, capability inspection, contextual ability evaluation,
 * cooldown tracking, and dynamic layout positioning for the weapon Combat HUD.
 */
@OnlyIn(Dist.CLIENT)
public class CombatHudManager {

    public static final String SLOT_BASIC_ATTACK = "basic_attack";
    public static final String SLOT_DEFENSE = "defense";

    private static final int SLOT_SIZE = 15;
    private static final int SLOT_STRIDE = 18;
    private static final int ULTIMATE_SIZE = 21;
    private static final int TRAY_HEIGHT = 17;

    /**
     * Descriptor for a single standard or contextual slot rendered inside the Combat HUD tray.
     */
    private record HudSlotSpec(
            String slotId,
            MaskedTexture icon,
            float progress,
            @Nullable String keybind
    ) {
    }

    /**
     * Determines whether the Combat HUD has at least one weapon function, contextual ability,
     * or ultimate to display for the given player.
     *
     * @param player The local client player instance.
     * @return True if enabled and at least one visible HUD entry is active.
     */
    public static boolean shouldRender(Player player) {
        if (player == null || player.isSpectator()) {
            return false;
        }
        if (!ClientConfig.ENABLE_COMBAT_HUD.get()) {
            return false;
        }
        if (ItemHelper.hasBasicAttackMoveset(player) || hasDefenseCapability(player)) {
            return true;
        }
        if (AbilityHelper.resolveEquippedUltimate(player) != null) {
            return true;
        }
        for (ResolvedAbility resolved : AbilityHelper.resolveHudAbilities(player)) {
            if (isAbilityVisibleInCurrentContext(player, resolved)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Evaluates weapon capabilities, contextual abilities, and cooldown states,
     * and renders the dynamically sized Combat HUD.
     *
     * @param event The RenderGuiEvent.Pre event intercepting GUI rendering.
     */
    public static void render(RenderGuiEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || player.isSpectator() || !ClientConfig.ENABLE_COMBAT_HUD.get()) {
            return;
        }

        ItemStack mainHand = player.getMainHandItem();
        Ability ultimate = AbilityHelper.resolveEquippedUltimate(player);
        List<HudSlotSpec> slots = collectStandardSlots(player, mainHand);

        if (slots.isEmpty() && ultimate == null) {
            return;
        }

        Window window = mc.getWindow();
        double scale = window.getGuiScale();
        int screenWidth = (int) (window.getScreenWidth() / scale);
        int screenHeight = (int) (window.getScreenHeight() / scale);

        int hudX = (screenWidth / 2) + ClientConfig.COMBAT_HUD_OFFSET_X.get();
        int hudY = screenHeight + ClientConfig.COMBAT_HUD_OFFSET_Y.get();

        renderDynamicHud(event.getGuiGraphics(), hudX, hudY, player, ultimate, slots);
    }

    /**
     * Collects all visible HUD slots by combining base weapon mechanics with active
     * and contextually triggered abilities, applying any slot replacements in place.
     *
     * @param player   The local player.
     * @param mainHand Active main-hand item stack.
     * @return Ordered list of active {@link HudSlotSpec} entries.
     */
    private static List<HudSlotSpec> collectStandardSlots(Player player, ItemStack mainHand) {
        List<HudSlotSpec> slots = new ArrayList<>();

        if (ItemHelper.hasBasicAttackMoveset(player)) {
            MaskedTexture basicAttackIcon = CombatHudHelper.getMaskedTexture(
                    CombatHudHelper.DEFAULT_POWER_ATTACK_ICON, CombatHudHelper.ABILITY_BG);
            slots.add(new HudSlotSpec(SLOT_BASIC_ATTACK, basicAttackIcon, resolveBasicAttackProgress(player), "power_attack"));
        }

        if (hasDefenseCapability(player)) {
            MaskedTexture blockIcon = CombatHudHelper.getMaskedTexture(
                    CombatHudHelper.DEFAULT_BLOCK_ICON, CombatHudHelper.ABILITY_BG);
            ItemStack shieldStack = ItemHelper.getEquippedShieldStack(player);
            String defenseBind = !shieldStack.isEmpty() ? "use" : "defense";
            float defenseProgress = !shieldStack.isEmpty()
                    ? resolveVanillaShieldProgress(player, shieldStack)
                    : resolveParryProgress(player, mainHand);
            slots.add(new HudSlotSpec(SLOT_DEFENSE, blockIcon, defenseProgress, defenseBind));
        }

        for (ResolvedAbility resolved : AbilityHelper.resolveHudAbilities(player)) {
            applyHudAbilityEntry(player, resolved, slots);
        }

        return slots;
    }

    /**
     * Evaluates a single HUD-eligible ability entry and either replaces a target base slot
     * in-place or appends a new slot when its contextual condition is met.
     */
    private static void applyHudAbilityEntry(Player player, ResolvedAbility resolved, List<HudSlotSpec> slots) {
        Ability ability = resolved.ability();
        if (ability == null || ability.isUltimate() || !isAbilityVisibleInCurrentContext(player, resolved)) {
            return;
        }

        AbilityHudComponent hudComp = ability.getComponent(AbilityHudComponent.class);
        String rawIcon = (hudComp != null && hudComp.getHudIcon() != null) ? hudComp.getHudIcon() : ability.getIcon();
        if (rawIcon == null || rawIcon.isBlank()) {
            return;
        }

        MaskedTexture icon = CombatHudHelper.getMaskedTexture(rawIcon, CombatHudHelper.ABILITY_BG);
        float abilityProgress = resolveAbilityProgressOrNegative(player, resolved, hudComp);
        boolean showBind = hudComp != null ? hudComp.shouldShowKeybind(ability) : !ability.isPassive();
        String slotKey = ability.getId() != null ? ability.getId().toString() : rawIcon;
        String replaces = hudComp != null ? hudComp.getReplacesSlot() : null;

        if (replaces != null && !replaces.isBlank()) {
            for (int i = 0; i < slots.size(); i++) {
                HudSlotSpec existing = slots.get(i);
                if (existing.slotId().equalsIgnoreCase(replaces)) {
                    float mergedProgress = abilityProgress < 0.0f ? existing.progress() : abilityProgress;
                    String mergedBind = showBind
                            ? (resolved.effectiveKeybind() != null ? resolved.effectiveKeybind() : existing.keybind())
                            : null;
                    slots.set(i, new HudSlotSpec(existing.slotId(), icon, mergedProgress, mergedBind));
                    return;
                }
            }
        }

        String resolvedBind = showBind ? resolved.effectiveKeybind() : null;
        float finalProgress = abilityProgress < 0.0f ? 1.0f : abilityProgress;
        slots.add(new HudSlotSpec(slotKey, icon, finalProgress, resolvedBind));
    }

    private static boolean isAbilityVisibleInCurrentContext(Player player, ResolvedAbility resolved) {
        Ability ability = resolved.ability();
        if (ability == null || ability.isUltimate()) {
            return false;
        }
        AbilityHudComponent hudComp = ability.getComponent(AbilityHudComponent.class);
        String rawIcon = (hudComp != null && hudComp.getHudIcon() != null) ? hudComp.getHudIcon() : ability.getIcon();
        if (rawIcon == null || rawIcon.isBlank()) {
            return false;
        }
        if (hudComp != null) {
            if (!hudComp.isShowInHud()) {
                return false;
            }
            if (isActiveAttackTagMatching(player, hudComp.getActiveAttackTag())) {
                return true;
            }
            return HudContextCondition.fromString(hudComp.getCondition()).matches(player);
        }
        return ability.isActiveTriggerable() || ability.getCooldownTicks() > 0;
    }

    /**
     * Checks whether the player is currently recovering from an attack whose step tag matches {@code expectedTag}.
     *
     * @param player      The local player.
     * @param expectedTag Configured attack tag from {@link AbilityHudComponent}.
     * @return {@code true} if an attack with {@code expectedTag} is currently in slowdown recovery.
     */
    private static boolean isActiveAttackTagMatching(Player player, @Nullable String expectedTag) {
        if (expectedTag == null || expectedTag.isBlank()) {
            return false;
        }
        ClientCombatState state = ComboManager.getState(player);
        return state != null
                && state.attackSlowdownTicks > 0
                && expectedTag.equalsIgnoreCase(state.activeAttackTag);
    }

    /**
     * Checks whether the player currently holds a weapon capable of defense stance or a blocking shield.
     *
     * @param player The player to inspect.
     * @return {@code true} if weapon defense or vanilla shield blocking is available.
     */
    private static boolean hasDefenseCapability(Player player) {
        if (!ItemHelper.getEquippedShieldStack(player).isEmpty()) {
            return true;
        }
        return ServerConfig.ENABLE_PARRY_SYSTEM.get() && ItemHelper.isHoldingDefenseItem(player);
    }

    /**
     * Evaluates basic/power attack readiness progress in [0.0, 1.0].
     *
     * @param player The local player.
     * @return Normalized readiness value (1.0 = ready).
     */
    private static float resolveBasicAttackProgress(Player player) {
        ClientCombatState state = ComboManager.getState(player);
        if (state == null) {
            return 1.0f;
        }
        if (state.isPowerAttackCharging) {
            int heldTicks = Math.max(0, player.tickCount - state.pressStartTick);
            return Math.clamp((float) heldTicks / 7.0f, 0.0f, 1.0f);
        }
        if (state.attackSlowdownTicks > 0 && state.maxAttackSlowdownDuration > 0) {
            return 1.0f - Math.clamp((float) state.attackSlowdownTicks / state.maxAttackSlowdownDuration, 0.0f, 1.0f);
        }
        return 1.0f;
    }

    /**
     * Evaluates weapon parry cooldown readiness progress in [0.0, 1.0].
     *
     * @param player   The local player.
     * @param mainHand Active main-hand item stack.
     * @return Normalized readiness value (1.0 = ready).
     */
    private static float resolveParryProgress(Player player, ItemStack mainHand) {
        int curParryCd = DefenseKeybindHandler.getCurrentParryCooldown();
        int maxParryCd = DefenseManager.getCooldown(player, mainHand);
        return maxParryCd <= 0 ? 1.0f : Math.clamp((float) curParryCd / maxParryCd, 0.0f, 1.0f);
    }

    /**
     * Evaluates vanilla shield item cooldown readiness in [0.0, 1.0] (1.0 = ready).
     */
    private static float resolveVanillaShieldProgress(Player player, ItemStack shieldStack) {
        float percent = player.getCooldowns().getCooldownPercent(shieldStack.getItem(), 0.0f);
        return 1.0f - Math.clamp(percent, 0.0f, 1.0f);
    }

    /**
     * Evaluates cooldown progress for an ability via script variable tracking or {@link AbilityManager},
     * returning {@code -1.0f} when the ability defines no cooldown of its own.
     */
    private static float resolveAbilityProgressOrNegative(
            Player player,
            ResolvedAbility resolved,
            @Nullable AbilityHudComponent hudComp
    ) {
        Ability ability = resolved.ability();
        ResourceLocation abilityId = ability.getId();

        if (hudComp != null && hudComp.getCooldownVar() != null) {
            String paramKey = hudComp.getCooldownParam() != null ? hudComp.getCooldownParam() : "cooldownTicks";
            int durationTicks = resolved.resolveEffectiveIntParam(paramKey, ability.getCooldownTicks());
            if (durationTicks <= 0) {
                return 1.0f;
            }
            PlayerScriptData data = player.getData(HnsDataAttachments.PLAYER_SCRIPT_DATA);
            if (data == null || abilityId == null) {
                return 1.0f;
            }
            Object rawLastTick = data.getVariable(abilityId.toString(), hudComp.getCooldownVar());
            if (!(rawLastTick instanceof Number num)) {
                return 1.0f;
            }
            double sinceTick = num.doubleValue();
            if (!Double.isFinite(sinceTick) || sinceTick < 0.0) {
                return 1.0f;
            }
            double elapsed = HnsTimeHelper.getGameTime(player.level()) - sinceTick;
            return Math.clamp((float) (elapsed / durationTicks), 0.0f, 1.0f);
        }

        int maxCd = ability.getCooldownTicks();
        if (maxCd <= 0) {
            return -1.0f;
        }
        int remaining = AbilityManager.getRemainingCooldownTicks(player, abilityId);
        return 1.0f - Math.clamp((float) remaining / maxCd, 0.0f, 1.0f);
    }

    /**
     * Evaluates Style Points readiness progress in [0.0, 1.0] for the equipped ultimate ability.
     *
     * @param player   The local player.
     * @param ultimate Active ultimate ability definition.
     * @return Normalized readiness value (1.0 = ready).
     */
    private static float resolveUltimateProgress(Player player, Ability ultimate) {
        byte stylePoints = StyleResourceHelper.getStylePoints(player);
        int reqPoints = ultimate.getRequiredStylePoints();
        return reqPoints <= 0 ? 1.0f : Math.clamp((float) stylePoints / reqPoints, 0.0f, 1.0f);
    }

    /**
     * Renders the adaptive Combat HUD frame, sizing the 3-slice tray to fit {@code slots}
     * and anchoring the Ultimate slot on the left when present.
     *
     * @param guiGraphics Target {@link GuiGraphics} context.
     * @param hudX        Base X coordinate of the HUD.
     * @param hudY        Base Y coordinate of the HUD.
     * @param player      Local player instance.
     * @param ultimate    Equipped ultimate ability, or null if absent.
     * @param slots       Dynamic list of standard HUD slots to display.
     */
    private static void renderDynamicHud(GuiGraphics guiGraphics, int hudX, int hudY,
                                         Player player, @Nullable Ability ultimate, List<HudSlotSpec> slots) {
        boolean hasUltimate = (ultimate != null);
        int slotCount = slots.size();

        if (slotCount > 0) {
            int trayX = hasUltimate ? hudX + 11 : hudX;
            int trayWidth = hasUltimate ? (15 + SLOT_STRIDE * slotCount) : (SLOT_STRIDE * slotCount + 8);
            CombatHudHelper.drawThreeSlice(guiGraphics, CombatHudHelper.BACKGROUND,
                    trayX, hudY, trayWidth, TRAY_HEIGHT, 52, TRAY_HEIGHT, 4, 6);
        }

        int firstSlotX = hasUltimate ? (hudX + 24) : (hudX + 5);
        int slotY = hudY - 3;
        float badgeCenterY = hudY + CombatHudKeybindHelper.DEFAULT_BADGE_ROW_OFFSET;

        for (int i = 0; i < slotCount; i++) {
            HudSlotSpec spec = slots.get(i);
            int slotX = firstSlotX + (i * SLOT_STRIDE);
            CombatHudHelper.renderSlot(guiGraphics, slotX, slotY, SLOT_SIZE,
                    CombatHudHelper.ABILITY_BG, CombatHudHelper.ABILITY_RING, spec.icon(), spec.progress());
        }

        if (hasUltimate) {
            MaskedTexture ultIcon = CombatHudHelper.getMaskedTexture(ultimate.getIcon(), CombatHudHelper.ULTIMATE_BG);
            float ultimateProgress = resolveUltimateProgress(player, ultimate);
            CombatHudHelper.renderSlot(guiGraphics, hudX, hudY - 6, ULTIMATE_SIZE,
                    CombatHudHelper.ULTIMATE_BG, CombatHudHelper.ULTIMATE_RING, ultIcon, ultimateProgress);
            CombatHudKeybindHelper.renderAbilityKeybindBadge(guiGraphics, hudX, ULTIMATE_SIZE, badgeCenterY, ultimate);
        }

        for (int i = 0; i < slotCount; i++) {
            HudSlotSpec spec = slots.get(i);
            int slotX = firstSlotX + (i * SLOT_STRIDE);
            CombatHudKeybindHelper.renderKeybindBadge(guiGraphics, slotX, SLOT_SIZE, badgeCenterY, spec.keybind());
        }
    }
}
