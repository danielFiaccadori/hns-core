package net.dndats.hackersandslashers.impl.combat.mechanics.balancement;

import net.dndats.hackersandslashers.impl.manager.stats.WeightStats;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public class BalancementManager {

    public static void armorReduceMovespeed(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide() || player.onGround()) {
            float totalPenalty = 0f;
            float armorPieces = 0f;

            for (ItemStack armor : player.getArmorSlots()) {
                if (armor.getItem() instanceof ArmorItem armorItem) {
                   WeightStats armorPieceWeight = StealthHelper.getArmorWeight(armorItem, player);

                   switch (armorPieceWeight.getArmorWeight()) {
                       case MEDIUM -> totalPenalty += 0.05f;
                       case HEAVY -> totalPenalty += 0.1f;
                   }
                   armorPieces ++;
                }
            }

            if (armorPieces == 0) {
                return;
            }

            float averagePenalty = totalPenalty / armorPieces;
            float speedMultiplier = 1.0f - averagePenalty;

            Vec3 velocity = player.getDeltaMovement();

            if (velocity.x != 0 || velocity.z != 0) {
                player.setDeltaMovement(
                        velocity.x * speedMultiplier,
                        velocity.y,
                        velocity.z * speedMultiplier
                );
            }
        }
    }

}
