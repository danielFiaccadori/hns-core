package net.dndats.hackersandslashers.impl.manager;

import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.common.data.RuneData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.common.setup.ModItems;
import net.dndats.hackersandslashers.datapacks.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.models.RuneDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Core manager responsible for rune business logic and player-bound rune operations.
 * Pure logic — no direct NeoForge event subscriptions.
 */
public class RuneManager {

    /**
     * Creates an ItemStack representing a specific rune.
     *
     * @param runeId The identifier of the rune definition.
     * @param count  The stack size.
     * @return Configured rune ItemStack.
     */
    public static ItemStack createRuneStack(ResourceLocation runeId, int count) {
        ItemStack stack = new ItemStack(ModItems.RUNE.get(), count);
        stack.set(ModDataComponents.RUNE_DATA.get(), new RuneData(runeId));
        return stack;
    }

    /**
     * Resolves the RuneDefinition from a rune item stack.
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
}
