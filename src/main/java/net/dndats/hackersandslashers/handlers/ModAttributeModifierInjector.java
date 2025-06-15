package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class ModAttributeModifierInjector {

    private static final double STEALTH_IMPACT_PER_DEFENSE_POINT = -0.5;

    @SubscribeEvent
    public static void injectStealthinessArmorModifiers(ItemAttributeModifierEvent event) {
        if (!(event.getItemStack().getItem() instanceof ArmorItem armorItem)) {
            return;
        }

        EquipmentSlot slot = armorItem.getEquipmentSlot();
        int defense = armorItem.getDefense();

        if (defense <= 0) {
            return;
        }

        double stealthValue = STEALTH_IMPACT_PER_DEFENSE_POINT * defense;

        if (Math.abs(stealthValue) < 0.0001) {
            return;
        }

        String baseModifierId = "armor_stealthiness_impact";

        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                HackersAndSlashers.MODID,
                baseModifierId + "_" + slot.getName()
        );

        AttributeModifier modifier = new AttributeModifier(
                id,
                stealthValue,
                AttributeModifier.Operation.ADD_VALUE
        );

        event.addModifier(
                ModAttributes.SNEAKINESS,
                modifier,
                EquipmentSlotGroup.bySlot(slot)
        );

    }
}