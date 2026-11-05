package net.dndats.hackersandslashers.impl.manager;

import java.util.Optional;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.CombatScript;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject.PresetAttributeModifier;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

/**
 * Manages the dynamic application of weapon preset attribute modifiers.
 * Integrates with NeoForge's ItemAttributeModifierEvent to attach attributes defined in presets or overrides.
 */
public class WeaponAttributeManager {

    private static final ThreadLocal<Boolean> IS_PROCESSING = ThreadLocal.withInitial(() -> false);

    /**
     * Applies preset-configured attribute modifiers to the item stack.
     *
     * @param event the NeoForge ItemAttributeModifierEvent
     */
    public static void applyPresetAttributes(ItemAttributeModifierEvent event) {
        if (IS_PROCESSING.get()) {
            return;
        }

        try {
            IS_PROCESSING.set(true);

            ItemStack stack = event.getItemStack();
            if (stack.isEmpty()) {
                return;
            }

            CombatScript override = ItemHelper.resolvePresetStats(stack);
            if (override == null || override.attributes == null || override.attributes.isEmpty()) {
                return;
            }

            for (PresetAttributeModifier config : override.attributes) {
                Optional<Holder.Reference<Attribute>> holderOpt = BuiltInRegistries.ATTRIBUTE.getHolder(config.attribute);
                if (holderOpt.isPresent()) {
                    String sanitizedPath = config.attribute.getPath().replace('.', '_');
                    ResourceLocation modifierId = ResourceLocation.fromNamespaceAndPath(
                            HackersAndSlashers.MODID,
                            "preset_" + sanitizedPath + "_" + config.slot.getSerializedName()
                    );

                    AttributeModifier modifier = new AttributeModifier(
                            modifierId,
                            config.amount,
                            config.operation
                    );

                    event.addModifier(holderOpt.get(), modifier, config.slot);
                }
            }
        } finally {
            IS_PROCESSING.set(false);
        }
    }
}
