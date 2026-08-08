package net.dndats.hackersandslashers.handlers.movement;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketParkourHit;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ParkourRollHandler {

    private static int parkourCooldown = 0;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (parkourCooldown > 0) {
            parkourCooldown--;
        }

        if (player.onGround() || !PlayerHelper.isDodging(player)) return;

        if (ItemHelper.getHandedness(player.getMainHandItem()) == WeaponHandedness.TWO_HANDED) return;

        if (parkourCooldown > 0) return;

        AABB searchBox = player.getBoundingBox().inflate(0.3);
        List<LivingEntity> entities = player.level().getEntitiesOfClass(LivingEntity.class, searchBox, e -> e != player && e.isAlive());

        if (!entities.isEmpty()) {
            LivingEntity target = entities.get(0);
            
            Vec3 moveVec = player.getDeltaMovement();
            Vec3 horizontalMove = new Vec3(moveVec.x, 0, moveVec.z);
            if (horizontalMove.lengthSqr() < 0.01) return;

            Vec3 toTarget = target.position().subtract(player.position()).normalize();
            Vec3 moveDir = horizontalMove.normalize();

            double dotProduct = moveDir.dot(toTarget);

            if (dotProduct > 0.5) {
                // Head-on collision
                player.setDeltaMovement(moveDir.scale(-0.5).add(0, 0.4, 0));
                
                Vec3 targetPush = moveDir.scale(0.6).add(0, 0.2, 0);
                PacketDistributor.sendToServer(new C2S_PacketParkourHit(target.getId(), targetPush.x, targetPush.y, targetPush.z));

                player.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 1.2f);
                parkourCooldown = 15;
            } else if (dotProduct > -0.5) {
                // Diagonal / side collision
                Vec3 sideBounce = toTarget.scale(-0.4);
                player.setDeltaMovement(player.getDeltaMovement().add(sideBounce.x, 0.2, sideBounce.z));
                
                Vec3 targetPush = toTarget.scale(0.6).add(0, 0.2, 0);
                PacketDistributor.sendToServer(new C2S_PacketParkourHit(target.getId(), targetPush.x, targetPush.y, targetPush.z));

                player.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 1.5f);
                parkourCooldown = 15;
            }
        }
    }
}
