package net.dndats.hackersandslashers.impl.item;

import net.dndats.hackersandslashers.common.data.RuneData;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.NotNull;

import java.util.List;


public class RuneItem extends Item {

    public RuneItem(Properties properties) {
        super(properties);
    }

    /**
     * Resolves the display name of the augment dynamically based on its loaded RuneDefinition.
     * Supports '&amp;' color codes identically to tooltip entry title and description.
     *
     * @param stack The augment item stack.
     * @return The formatted display name component.
     */
    @Override
    public @NotNull Component getName(@NotNull ItemStack stack) {
        RuneData data = stack.get(ModDataComponents.RUNE_DATA.get());
        if (data != null) {
            RuneDefinition def = RuneDefinitionLoader.INSTANCE.getRune(data.runeId());
            if (def != null && def.name() != null && !def.name().isEmpty()) {
                return Component.literal(def.name().replace('&', '§'));
            }
        }
        return super.getName(stack);
    }

    /**
     * Appends contextual tooltip lines instructing how to socket the augment onto the character.
     *
     * @param stack             The augment item stack.
     * @param context           The tooltip context.
     * @param tooltipComponents The component list to append into.
     * @param tooltipFlag       Flags describing tooltip verbosity.
     */
    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltipComponents, @NotNull TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
    
}
