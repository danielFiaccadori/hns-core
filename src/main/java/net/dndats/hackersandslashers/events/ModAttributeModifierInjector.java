package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

import java.util.Map;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class ModAttributeModifierInjector {

    private static final Map<String, AttributeModifier> ARMOR_STEALTHINESS = Map.of(
            "stealthiness", new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath("hackersandslashers", "armor_stealthiness_modifier"),
                    -2, AttributeModifier.Operation.ADD_VALUE)
    );

    @SubscribeEvent
    public static void injectStealthinessArmorModifiers(ItemAttributeModifierEvent event) {
        if (event.getItemStack().getItem() instanceof ArmorItem armorItem) {
            event.addModifier(
                    ModAttributes.SNEAKINESS,
                    ARMOR_STEALTHINESS.get("stealthiness"),
                    EquipmentSlotGroup.bySlot(armorItem.getEquipmentSlot())
            );
        }
    }

}
