package net.dndats.hackersandslashers.impl.manager;

import java.util.Optional;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject.ScriptAttributeModifier;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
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

            CombatItem override = SynergyHelper.resolveEffectivePairedStats(stack, ItemHelper.resolveScriptStats(stack));
            if (override == null || override.attributes == null || override.attributes.isEmpty()) {
                return;
            }

            for (ScriptAttributeModifier config : override.attributes) {
                Optional<Holder.Reference<Attribute>> holderOpt = BuiltInRegistries.ATTRIBUTE.getHolder(config.attribute);
                if (holderOpt.isPresent()) {
                    Holder.Reference<Attribute> holder = holderOpt.get();
                    String sanitizedPath = config.attribute.getPath().replace('.', '_');
                    ResourceLocation modifierId = ResourceLocation.fromNamespaceAndPath(
                            HackersAndSlashers.MODID,
                            "preset_" + sanitizedPath + "_" + config.slot.getSerializedName()
                    );

                    double finalAmount = config.amount;
                    if (config.isSet) {
                        event.removeAllModifiersFor(holder);
                        if (holder.is(Attributes.ATTACK_DAMAGE) || config.attribute.getPath().equals("attack_damage")) {
                            // Player unarmed base damage is 1.0, weapon modifier brings total to target
                            finalAmount = Math.max(0.0, config.amount - 1.0);
                        } else if (holder.is(Attributes.ATTACK_SPEED) || config.attribute.getPath().equals("attack_speed")) {
                            // Player base attack speed is 4.0, weapon modifier brings total to target
                            finalAmount = config.amount - 4.0;
                        }
                    }

                    AttributeModifier modifier = new AttributeModifier(
                            modifierId,
                            finalAmount,
                            config.operation
                    );

                    event.addModifier(holder, modifier, config.slot);
                }
            }
        } finally {
            IS_PROCESSING.set(false);
        }
    }
}
