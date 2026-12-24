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

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltipComponents, @NotNull TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
    
}
