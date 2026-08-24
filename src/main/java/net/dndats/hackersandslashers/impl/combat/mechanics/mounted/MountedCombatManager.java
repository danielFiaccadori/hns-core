package net.dndats.hackersandslashers.impl.combat.mechanics.mounted;

import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.EntityMountEvent;

public class MountedCombatManager {

    private static final ResourceLocation MOUNT_SPRINT_ID = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "mount_sprint_modifier");
    private static final AttributeModifier MOUNT_SPRINT_MODIFIER = new AttributeModifier(MOUNT_SPRINT_ID, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    public static void tickMountSpeed(Player player) {
        if (player == null) return;

        if (PlayerHelper.isMounted(player)) {
            LivingEntity mount = (LivingEntity) player.getVehicle();
            if (mount == null) return;

            var attributeInstance = mount.getAttribute(Attributes.MOVEMENT_SPEED);
            if (attributeInstance == null) return;

            if (player.isSprinting()) {
                if (!attributeInstance.hasModifier(MOUNT_SPRINT_ID)) {
                    attributeInstance.addTransientModifier(MOUNT_SPRINT_MODIFIER);
                }
            } else {
                if (attributeInstance.hasModifier(MOUNT_SPRINT_ID)) {
                    attributeInstance.removeModifier(MOUNT_SPRINT_ID);
                }
            }
        }
    }

    public static void onDismount(EntityMountEvent event) {
        if (!event.isMounting() && event.getEntityBeingMounted() instanceof LivingEntity mount) {
            var attributeInstance = mount.getAttribute(Attributes.MOVEMENT_SPEED);
            if (attributeInstance != null && attributeInstance.hasModifier(MOUNT_SPRINT_ID)) {
                attributeInstance.removeModifier(MOUNT_SPRINT_ID);
            }
        }
    }
}
