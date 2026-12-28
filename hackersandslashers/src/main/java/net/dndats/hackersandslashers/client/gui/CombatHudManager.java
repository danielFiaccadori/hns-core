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
import net.dndats.hackersandslashers.scripting.script_classes.Ability.AbilityHudFrame;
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
import java.util.function.Predicate;

@OnlyIn(Dist.CLIENT)
public class CombatHudManager {

    public static final String SLOT_BASIC_ATTACK = "basic_attack";
    public static final String SLOT_DEFENSE = "defense";

    private static final int SLOT_SIZE = 15;
    private static final int SLOT_GAP = 3;
    private static final int ULTIMATE_SIZE = 21;
    private static final int TRAY_HEIGHT = 17;
    private static final ResourceLocation PARRY_ABILITY_ID = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "parry");

    private record HudSlotSpec(
            String slotId,
            MaskedTexture icon,
            float progress,
            @Nullable String keybind,
            AbilityHudFrame frame
    ) {
    }

    public record OrderedSlotEntry(
            String slotId,
            AbilityHudFrame frame,
            @Nullable ResolvedAbility resolvedAbility,
            boolean isBaseBasicAttack,
            boolean isBaseDefense
    ) {
    }

    public record SlotPlacement(
            int index,
            int x,
            int y,
            int size,
            AbilityHudFrame frame
    ) {
    }

    public record HudLayout(
            int trayX,
            int trayWidth,
            List<SlotPlacement> placements
    ) {
    }

    public static boolean shouldRender(Player player) {
        if (player == null || player.isSpectator()) {
            return false;
        }
        if (!ClientConfig.ENABLE_COMBAT_HUD.get()) {
            return false;
        }
        return !buildOrderedSlotPlan(
                AbilityHelper.resolveAllAbilitiesInOrder(player),
                ItemHelper.hasBasicAttackMoveset(player),
                hasDefenseCapability(player),
                resolved -> isAbilityVisibleInCurrentContext(player, resolved)
        ).isEmpty();
    }

    public static void render(RenderGuiEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || player.isSpectator() || !ClientConfig.ENABLE_COMBAT_HUD.get()) {
            return;
        }

        ItemStack mainHand = player.getMainHandItem();
        List<HudSlotSpec> slots = collectOrderedSlots(player, mainHand);

        if (slots.isEmpty()) {
            return;
        }

        Window window = mc.getWindow();
        double scale = window.getGuiScale();
        int screenWidth = (int) (window.getScreenWidth() / scale);
        int screenHeight = (int) (window.getScreenHeight() / scale);

        int[] offset = ClientHudLayoutManager.getOffset(
                ClientHudLayoutManager.COMBAT_HUD_ID,
                ClientHudLayoutManager.DEFAULT_COMBAT_HUD_OFFSET_X,
                ClientHudLayoutManager.DEFAULT_COMBAT_HUD_OFFSET_Y
        );
        int hudX = (screenWidth / 2) + offset[0];
        int hudY = screenHeight + offset[1];

        renderDynamicHud(event.getGuiGraphics(), hudX, hudY, slots);
    }

    public static List<OrderedSlotEntry> buildOrderedSlotPlan(
            List<ResolvedAbility> orderedAbilities,
            boolean hasBasicAttackMoveset,
            boolean hasDefenseCapability,
            Predicate<ResolvedAbility> isVisibleInContext
    ) {
        List<OrderedSlotEntry> planned = new ArrayList<>();
        List<ResolvedAbility> deferredReplacements = new ArrayList<>();

        for (ResolvedAbility resolved : orderedAbilities) {
            if (resolved == null || resolved.ability() == null) {
                continue;
            }
            Ability ability = resolved.ability();
            AbilityHudComponent hudComp = ability.getComponent(AbilityHudComponent.class);
            String replaces = hudComp != null ? hudComp.getReplacesSlot() : null;

            if (PARRY_ABILITY_ID.equals(ability.getId())) {
                if (hasDefenseCapability && findSlotIndex(planned, SLOT_DEFENSE) == -1) {
                    planned.add(new OrderedSlotEntry(SLOT_DEFENSE, AbilityHudFrame.ABILITY, null, false, true));
                }
                continue;
            }

            if (SLOT_BASIC_ATTACK.equalsIgnoreCase(replaces)) {
                anchorAndMaybeReplaceBaseSlot(planned, deferredReplacements, resolved, SLOT_BASIC_ATTACK, hasBasicAttackMoveset, true, false, isVisibleInContext);
                continue;
            }

            if (SLOT_DEFENSE.equalsIgnoreCase(replaces)) {
                anchorAndMaybeReplaceBaseSlot(planned, deferredReplacements, resolved, SLOT_DEFENSE, hasDefenseCapability, false, true, isVisibleInContext);
                continue;
            }

            if (isVisibleInContext.test(resolved)) {
                if (replaces != null && !replaces.isBlank()) {
                    int targetIdx = findSlotIndex(planned, replaces);
                    if (targetIdx != -1) {
                        OrderedSlotEntry existing = planned.get(targetIdx);
                        planned.set(targetIdx, new OrderedSlotEntry(existing.slotId(), ability.getHudFrame(), resolved, existing.isBaseBasicAttack(), existing.isBaseDefense()));
                    } else {
                        deferredReplacements.add(resolved);
                    }
                    continue;
                }
                String slotId = ability.getId() != null ? ability.getId().toString() : "ability_" + planned.size();
                planned.add(new OrderedSlotEntry(slotId, ability.getHudFrame(), resolved, false, false));
            }
        }

        if (hasBasicAttackMoveset && findSlotIndex(planned, SLOT_BASIC_ATTACK) == -1) {
            planned.add(new OrderedSlotEntry(SLOT_BASIC_ATTACK, AbilityHudFrame.ABILITY, null, true, false));
        }
        if (hasDefenseCapability && findSlotIndex(planned, SLOT_DEFENSE) == -1) {
            planned.add(new OrderedSlotEntry(SLOT_DEFENSE, AbilityHudFrame.ABILITY, null, false, true));
        }

        for (ResolvedAbility deferred : deferredReplacements) {
            Ability ability = deferred.ability();
            AbilityHudComponent hudComp = ability.getComponent(AbilityHudComponent.class);
            String replaces = hudComp != null ? hudComp.getReplacesSlot() : null;
            int targetIdx = replaces != null ? findSlotIndex(planned, replaces) : -1;
            if (targetIdx != -1) {
                OrderedSlotEntry existing = planned.get(targetIdx);
                planned.set(targetIdx, new OrderedSlotEntry(existing.slotId(), ability.getHudFrame(), deferred, existing.isBaseBasicAttack(), existing.isBaseDefense()));
            } else {
                String slotId = ability.getId() != null ? ability.getId().toString() : "ability_" + planned.size();
                planned.add(new OrderedSlotEntry(slotId, ability.getHudFrame(), deferred, false, false));
            }
        }

        return planned;
    }

    private static void anchorAndMaybeReplaceBaseSlot(
            List<OrderedSlotEntry> planned,
            List<ResolvedAbility> deferredReplacements,
            ResolvedAbility resolved,
            String baseSlotId,
            boolean hasCapability,
            boolean isBasicAttack,
            boolean isDefense,
            Predicate<ResolvedAbility> isVisibleInContext
    ) {
        if (hasCapability && findSlotIndex(planned, baseSlotId) == -1) {
            planned.add(new OrderedSlotEntry(baseSlotId, AbilityHudFrame.ABILITY, null, isBasicAttack, isDefense));
        }
        if (isVisibleInContext.test(resolved)) {
            int idx = findSlotIndex(planned, baseSlotId);
            if (idx != -1) {
                planned.set(idx, new OrderedSlotEntry(baseSlotId, resolved.ability().getHudFrame(), resolved, isBasicAttack, isDefense));
            } else {
                deferredReplacements.add(resolved);
            }
        }
    }

    private static int findSlotIndex(List<OrderedSlotEntry> entries, String slotId) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).slotId().equalsIgnoreCase(slotId)) {
                return i;
            }
        }
        return -1;
    }

    private static List<HudSlotSpec> collectOrderedSlots(Player player, ItemStack mainHand) {
        List<OrderedSlotEntry> plan = buildOrderedSlotPlan(
                AbilityHelper.resolveAllAbilitiesInOrder(player),
                ItemHelper.hasBasicAttackMoveset(player),
                hasDefenseCapability(player),
                resolved -> isAbilityVisibleInCurrentContext(player, resolved)
        );
        List<HudSlotSpec> slots = new ArrayList<>(plan.size());
        for (OrderedSlotEntry entry : plan) {
            slots.add(materializeSlotSpec(player, mainHand, entry));
        }
        return slots;
    }

    private static HudSlotSpec materializeSlotSpec(Player player, ItemStack mainHand, OrderedSlotEntry entry) {
        if (entry.isBaseBasicAttack() && entry.resolvedAbility() == null) {
            MaskedTexture basicAttackIcon = CombatHudHelper.getMaskedTexture(
                    CombatHudHelper.DEFAULT_POWER_ATTACK_ICON, CombatHudHelper.ABILITY_BG);
            return new HudSlotSpec(SLOT_BASIC_ATTACK, basicAttackIcon, resolveBasicAttackProgress(player), "power_attack", AbilityHudFrame.ABILITY);
        }
        if (entry.isBaseDefense() && entry.resolvedAbility() == null) {
            return createBaseDefenseSpec(player, mainHand);
        }

        ResolvedAbility resolved = entry.resolvedAbility();
        Ability ability = resolved.ability();
        AbilityHudComponent hudComp = ability.getComponent(AbilityHudComponent.class);
        String rawIcon = (hudComp != null && hudComp.getHudIcon() != null) ? hudComp.getHudIcon() : ability.getIcon();
        boolean isUltimateFrame = entry.frame() == AbilityHudFrame.ULTIMATE;
        ResourceLocation bgMask = isUltimateFrame ? CombatHudHelper.ULTIMATE_BG : CombatHudHelper.ABILITY_BG;
        MaskedTexture icon = CombatHudHelper.getMaskedTexture(rawIcon, bgMask);

        float progress;
        String keybind;
        if (entry.isBaseBasicAttack()) {
            float abilityProgress = resolveAbilityProgressOrNegative(player, resolved, hudComp);
            progress = abilityProgress < 0.0f ? resolveBasicAttackProgress(player) : abilityProgress;
            boolean showBind = hudComp != null ? hudComp.shouldShowKeybind(ability) : !ability.isPassive();
            keybind = showBind ? (resolved.effectiveKeybind() != null ? resolved.effectiveKeybind() : "power_attack") : null;
        } else if (entry.isBaseDefense()) {
            HudSlotSpec baseDefense = createBaseDefenseSpec(player, mainHand);
            float abilityProgress = resolveAbilityProgressOrNegative(player, resolved, hudComp);
            progress = abilityProgress < 0.0f ? baseDefense.progress() : abilityProgress;
            boolean showBind = hudComp != null ? hudComp.shouldShowKeybind(ability) : !ability.isPassive();
            keybind = showBind ? (resolved.effectiveKeybind() != null ? resolved.effectiveKeybind() : baseDefense.keybind()) : null;
        } else if (isUltimateFrame) {
            progress = resolveUltimateProgress(player, ability);
            boolean showBind = hudComp != null ? hudComp.shouldShowKeybind(ability) : true;
            keybind = showBind ? resolved.effectiveKeybind() : null;
        } else {
            float abilityProgress = resolveAbilityProgressOrNegative(player, resolved, hudComp);
            progress = abilityProgress < 0.0f ? 1.0f : abilityProgress;
            boolean showBind = hudComp != null ? hudComp.shouldShowKeybind(ability) : !ability.isPassive();
            keybind = showBind ? resolved.effectiveKeybind() : null;
        }

        return new HudSlotSpec(entry.slotId(), icon, progress, keybind, entry.frame());
    }

    private static HudSlotSpec createBaseDefenseSpec(Player player, ItemStack mainHand) {
        MaskedTexture blockIcon = CombatHudHelper.getMaskedTexture(
                CombatHudHelper.DEFAULT_BLOCK_ICON, CombatHudHelper.ABILITY_BG);
        ItemStack shieldStack = ItemHelper.getEquippedShieldStack(player);
        String defenseBind = !shieldStack.isEmpty() ? "use" : "defense";
        float defenseProgress = !shieldStack.isEmpty()
                ? resolveVanillaShieldProgress(player, shieldStack)
                : resolveParryProgress(player, mainHand);
        return new HudSlotSpec(SLOT_DEFENSE, blockIcon, defenseProgress, defenseBind, AbilityHudFrame.ABILITY);
    }

    private static boolean isAbilityVisibleInCurrentContext(Player player, ResolvedAbility resolved) {
        Ability ability = resolved.ability();
        if (ability == null) {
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

    private static boolean isActiveAttackTagMatching(Player player, @Nullable String expectedTag) {
        if (expectedTag == null || expectedTag.isBlank()) {
            return false;
        }
        ClientCombatState state = ComboManager.getState(player);
        return state != null
                && state.attackSlowdownTicks > 0
                && expectedTag.equalsIgnoreCase(state.activeAttackTag);
    }

    private static boolean hasDefenseCapability(Player player) {
        if (!ItemHelper.getEquippedShieldStack(player).isEmpty()) {
            return true;
        }
        if (!ServerConfig.ENABLE_PARRY_SYSTEM.get() || !ItemHelper.isHoldingDefenseItem(player)) {
            return false;
        }
        return DefenseManager.canDefendWithOffhandItem(player);
    }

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

    private static float resolveParryProgress(Player player, ItemStack mainHand) {
        int curParryCd = DefenseKeybindHandler.getCurrentParryCooldown();
        int maxParryCd = DefenseManager.getCooldown(player, mainHand);
        return maxParryCd <= 0 ? 1.0f : Math.clamp((float) curParryCd / maxParryCd, 0.0f, 1.0f);
    }

    private static float resolveVanillaShieldProgress(Player player, ItemStack shieldStack) {
        float percent = player.getCooldowns().getCooldownPercent(shieldStack.getItem(), 0.0f);
        return 1.0f - Math.clamp(percent, 0.0f, 1.0f);
    }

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

    private static float resolveUltimateProgress(Player player, Ability ultimate) {
        byte stylePoints = StyleResourceHelper.getStylePoints(player);
        int reqPoints = ultimate.getRequiredStylePoints();
        return reqPoints <= 0 ? 1.0f : Math.clamp((float) stylePoints / reqPoints, 0.0f, 1.0f);
    }

    public static HudLayout computeHudLayout(List<AbilityHudFrame> frames, int hudX, int hudY) {
        if (frames == null || frames.isEmpty()) {
            return new HudLayout(hudX, 0, List.of());
        }

        boolean firstIsUlt = frames.get(0) == AbilityHudFrame.ULTIMATE;
        int trayX = firstIsUlt ? (hudX + 11) : hudX;
        int cursorX = firstIsUlt ? hudX : (hudX + 5);

        List<SlotPlacement> placements = new ArrayList<>(frames.size());
        for (int i = 0; i < frames.size(); i++) {
            AbilityHudFrame frame = frames.get(i);
            int size = frame == AbilityHudFrame.ULTIMATE ? ULTIMATE_SIZE : SLOT_SIZE;
            int slotY = frame == AbilityHudFrame.ULTIMATE ? (hudY - 6) : (hudY - 3);
            placements.add(new SlotPlacement(i, cursorX, slotY, size, frame));
            cursorX += size + SLOT_GAP;
        }

        if (placements.size() == 1 && firstIsUlt) {
            return new HudLayout(trayX, 0, placements);
        }

        SlotPlacement last = placements.get(placements.size() - 1);
        int trayRight = last.frame() == AbilityHudFrame.ULTIMATE
                ? (last.x() + 10)
                : (last.x() + SLOT_SIZE + 6);
        int trayWidth = Math.max(0, trayRight - trayX);
        return new HudLayout(trayX, trayWidth, placements);
    }

    private static void renderDynamicHud(GuiGraphics guiGraphics, int hudX, int hudY, List<HudSlotSpec> slots) {
        List<AbilityHudFrame> frames = new ArrayList<>(slots.size());
        for (HudSlotSpec spec : slots) {
            frames.add(spec.frame());
        }
        HudLayout layout = computeHudLayout(frames, hudX, hudY);

        if (layout.trayWidth() > 0) {
            CombatHudHelper.drawThreeSlice(guiGraphics, CombatHudHelper.BACKGROUND,
                    layout.trayX(), hudY, layout.trayWidth(), TRAY_HEIGHT, 52, TRAY_HEIGHT, 4, 6);
        }

        for (SlotPlacement p : layout.placements()) {
            if (p.frame() != AbilityHudFrame.ULTIMATE) {
                HudSlotSpec spec = slots.get(p.index());
                CombatHudHelper.renderSlot(guiGraphics, p.x(), p.y(), p.size(),
                        CombatHudHelper.ABILITY_BG, CombatHudHelper.ABILITY_RING, spec.icon(), spec.progress());
            }
        }

        for (SlotPlacement p : layout.placements()) {
            if (p.frame() == AbilityHudFrame.ULTIMATE) {
                HudSlotSpec spec = slots.get(p.index());
                CombatHudHelper.renderSlot(guiGraphics, p.x(), p.y(), p.size(),
                        CombatHudHelper.ULTIMATE_BG, CombatHudHelper.ULTIMATE_RING, spec.icon(), spec.progress());
            }
        }

        float badgeCenterY = hudY + CombatHudKeybindHelper.DEFAULT_BADGE_ROW_OFFSET;
        for (SlotPlacement p : layout.placements()) {
            HudSlotSpec spec = slots.get(p.index());
            CombatHudKeybindHelper.renderKeybindBadge(guiGraphics, p.x(), p.size(), badgeCenterY, spec.keybind());
        }
    }
}
