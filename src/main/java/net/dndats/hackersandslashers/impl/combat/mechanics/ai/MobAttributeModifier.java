package net.dndats.hackersandslashers.impl.combat.mechanics.ai;

import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

public class MobAttributeModifier {

    public static void replaceFollowRange(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob mob) {
//            double vision = DatapackHelper.getMobVisionRange(mob);
//            double listening = DatapackHelper.getMobListeningRange(mob);
//            double maxPerceptionRange = Math.max(vision, listening);
//
//            AttributeInstance followRangeAttribute = mob.getAttribute(Attributes.FOLLOW_RANGE);
//
//            if (followRangeAttribute != null && maxPerceptionRange <= followRangeAttribute.getBaseValue()) {
//                double modifierValue = maxPerceptionRange - followRangeAttribute.getBaseValue();
//
//                AttributeModifier rangeModifier = new AttributeModifier(
//                        ResourceLocation.fromNamespaceAndPath("hackersandslashers", "follow_range_modifier"),
//                        modifierValue,
//                        AttributeModifier.Operation.ADD_VALUE
//                );
//
//                followRangeAttribute.addOrReplacePermanentModifier(rangeModifier);
//            }
        }
    }

}
