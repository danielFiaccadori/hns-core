package net.dndats.hackersandslashers.impl.manager;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.common.data.RuneData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.common.setup.ModItems;
import net.dndats.hackersandslashers.scripting.enums.AugmentType;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject.ScriptAttributeModifier;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.impl.item.RuneItem;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;


public class RuneManager {

    private static final String MODIFIER_PREFIX = "augment_slot_";

    /**
     * Creates an ItemStack representing a specific rune or fragment augment.
     * Uses the amethyst shard-backed fragment item when the definition is of type FRAGMENT.
     *
     * @param runeId The identifier of the augment definition.
     * @param count  The stack size.
     * @return Configured augment ItemStack.
     */
    public static ItemStack createRuneStack(ResourceLocation runeId, int count) {
        RuneDefinition def = RuneDefinitionLoader.INSTANCE.getRune(runeId);
        Item baseItem = (def != null && def.augmentType() == AugmentType.FRAGMENT)
                ? ModItems.FRAGMENT.get()
                : ModItems.RUNE.get();
        ItemStack stack = new ItemStack(baseItem, count);
        stack.set(ModDataComponents.RUNE_DATA.get(), new RuneData(runeId));
        return stack;
    }

    /**
     * Resolves the RuneDefinition from an augment item stack.
     *
     * @param runeStack The item stack to inspect.
     * @return The corresponding RuneDefinition or null.
     */
    public static RuneDefinition getRuneDefinition(ItemStack runeStack) {
        if (runeStack == null || runeStack.isEmpty()) {
            return null;
        }
        RuneData data = runeStack.get(ModDataComponents.RUNE_DATA.get());
        if (data == null || data.runeId() == null) {
            return null;
        }
        return RuneDefinitionLoader.INSTANCE.getRune(data.runeId());
    }

    /**
     * Resolves the AugmentType of the given item stack.
     *
     * @param stack The item stack to check.
     * @return The resolved AugmentType, or null if not a valid augment item.
     */
    public static AugmentType getAugmentType(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof RuneItem)) {
            return null;
        }
        RuneDefinition def = getRuneDefinition(stack);
        if (def != null && def.augmentType() != null) {
            return def.augmentType();
        }
        return stack.is(ModItems.FRAGMENT.get()) ? AugmentType.FRAGMENT : AugmentType.RUNE;
    }

    /**
     * Validates whether the given augment stack can be socketed into the target slot index.
     * Slot 0 only accepts RUNE augments; slots 1, 2, and 3 only accept FRAGMENT augments.
     *
     * @param stack     The item stack being equipped.
     * @param slotIndex The target inspect slot index (0 to 3).
     * @return True if the augment fits in the target slot, false otherwise.
     */
    public static boolean canEquipInSlot(ItemStack stack, int slotIndex) {
        AugmentType type = getAugmentType(stack);
        if (type == null) {
            return false;
        }
        if (slotIndex == 0) {
            return type == AugmentType.RUNE;
        }
        if (slotIndex >= 1 && slotIndex < PlayerRuneData.SLOT_COUNT) {
            return type == AugmentType.FRAGMENT;
        }
        return false;
    }

    /**
     * Resolves an Attribute holder from BuiltInRegistries, transparently supporting
     * both modern 1.21.1 flat paths (e.g. "attack_damage") and legacy/1.20 "generic." prefixes.
     *
     * @param attrId The ResourceLocation identifier of the attribute.
     * @return Optional containing the resolved Attribute reference holder, or empty.
     */
    public static Optional<Holder.Reference<Attribute>> resolveAttributeHolder(ResourceLocation attrId) {
        if (attrId == null) {
            return Optional.empty();
        }
        Optional<Holder.Reference<Attribute>> holderOpt = BuiltInRegistries.ATTRIBUTE.getHolder(attrId);
        if (holderOpt.isPresent()) {
            return holderOpt;
        }

        if (attrId.getPath().startsWith("generic.")) {
            ResourceLocation trimmed = ResourceLocation.fromNamespaceAndPath(
                    attrId.getNamespace(),
                    attrId.getPath().substring("generic.".length())
            );
            holderOpt = BuiltInRegistries.ATTRIBUTE.getHolder(trimmed);
            if (holderOpt.isPresent()) {
                return holderOpt;
            }
        } else {
            ResourceLocation withGeneric = ResourceLocation.fromNamespaceAndPath(
                    attrId.getNamespace(),
                    "generic." + attrId.getPath()
            );
            holderOpt = BuiltInRegistries.ATTRIBUTE.getHolder(withGeneric);
            if (holderOpt.isPresent()) {
                return holderOpt;
            }
        }
        return Optional.empty();
    }

    /**
     * Refreshes all active attribute modifiers granted by the player's equipped runes and fragments.
     * Removes any stale augment modifiers and applies transient modifiers for currently socketed augments.
     *
     * @param player The player whose augment attributes should be updated.
     */
    public static void refreshPlayerRuneAttributes(Player player) {
        if (player == null) {
            return;
        }

        // 1. Remove all existing augment attribute modifiers from the player
        for (Holder<Attribute> attributeHolder : BuiltInRegistries.ATTRIBUTE.asHolderIdMap()) {
            if (player.getAttributes().hasAttribute(attributeHolder)) {
                AttributeInstance instance = player.getAttribute(attributeHolder);
                if (instance != null) {
                    List<ResourceLocation> toRemove = new ArrayList<>();
                    for (AttributeModifier mod : instance.getModifiers()) {
                        if (HackersAndSlashers.MODID.equals(mod.id().getNamespace())
                                && mod.id().getPath().startsWith(MODIFIER_PREFIX)) {
                            toRemove.add(mod.id());
                        }
                    }
                    for (ResourceLocation modId : toRemove) {
                        instance.removeModifier(modId);
                    }
                }
            }
        }

        // 2. Apply attribute modifiers from all currently equipped runes and fragments
        PlayerRuneData data = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
        if (data == null || !data.hasAnyRunes()) {
            return;
        }

        List<ItemStack> allSlots = data.getAllRunes();
        for (int slotIndex = 0; slotIndex < allSlots.size(); slotIndex++) {
            ItemStack stack = allSlots.get(slotIndex);
            if (stack.isEmpty()) {
                continue;
            }
            RuneDefinition def = getRuneDefinition(stack);
            if (def == null || (def.augmentType() != null && !def.augmentType().allowsAttributes())
                    || def.attributes() == null || def.attributes().isEmpty()) {
                continue;
            }

            List<ScriptAttributeModifier> mods = def.attributes();
            for (int modIdx = 0; modIdx < mods.size(); modIdx++) {
                ScriptAttributeModifier config = mods.get(modIdx);
                if (config == null || config.attribute == null) {
                    continue;
                }
                Optional<Holder.Reference<Attribute>> holderOpt = resolveAttributeHolder(config.attribute);
                if (holderOpt.isPresent()) {
                    AttributeInstance instance = player.getAttribute(holderOpt.get());
                    if (instance != null) {
                        String sanitizedAttr = config.attribute.getPath().replace('.', '_').replace('/', '_');
                        ResourceLocation modifierId = ResourceLocation.fromNamespaceAndPath(
                                HackersAndSlashers.MODID,
                                MODIFIER_PREFIX + slotIndex + "_" + modIdx + "_" + sanitizedAttr
                        );
                        instance.removeModifier(modifierId);
                        instance.addTransientModifier(new AttributeModifier(
                                modifierId,
                                config.amount,
                                config.operation
                        ));
                    }
                }
            }
        }
    }

    /**
     * Retrieves all active RuneDefinitions equipped on the player.
     *
     * @param player The player to query.
     * @return List of equipped RuneDefinitions.
     */
    public static List<RuneDefinition> getPlayerEquippedRunes(Player player) {
        if (player == null) {
            return Collections.emptyList();
        }
        PlayerRuneData data = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
        if (data == null || !data.hasAnyRunes()) {
            return Collections.emptyList();
        }

        List<RuneDefinition> definitions = new ArrayList<>();
        for (ItemStack runeStack : data.getAllRunes()) {
            if (!runeStack.isEmpty()) {
                RuneDefinition def = getRuneDefinition(runeStack);
                if (def != null) {
                    definitions.add(def);
                }
            }
        }
        return definitions;
    }

    /**
     * Retrieves all equipped player augments mapped by slot index as generic {@link ScriptableObject}s,
     * keeping rune storage details encapsulated from event dispatchers.
     */
    public static Map<Integer, ScriptableObject> getEquippedAugmentSlots(Player player) {
        if (player == null) {
            return Collections.emptyMap();
        }
        PlayerRuneData data = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
        if (data == null || !data.hasAnyRunes()) {
            return Collections.emptyMap();
        }
        List<ItemStack> runes = data.getAllRunes();
        Map<Integer, ScriptableObject> slots = new LinkedHashMap<>();
        for (int i = 0; i < runes.size(); i++) {
            ItemStack runeStack = runes.get(i);
            if (!runeStack.isEmpty()) {
                RuneDefinition def = getRuneDefinition(runeStack);
                if (def != null) {
                    slots.put(i, def);
                }
            }
        }
        return slots;
    }
}
