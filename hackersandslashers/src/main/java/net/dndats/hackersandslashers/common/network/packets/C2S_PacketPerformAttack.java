package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AttackContext;
import net.dndats.hackersandslashers.impl.combat.resources.style.StyleResourceHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import org.jetbrains.annotations.NotNull;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.ArrayList;
import java.util.List;
import net.dndats.hackersandslashers.scripting.script_classes.SoundLayer;
import net.dndats.hackersandslashers.impl.manager.BondingManager;
import net.dndats.hackersandslashers.impl.manager.SynergyManager;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;

public record C2S_PacketPerformAttack(
        int targetId,
        boolean isPowerAttack,
        float damageMultiplier,
        boolean hasExactHitPos,
        double hitX,
        double hitY,
        double hitZ,
        HitType hitType,
        double moveDirX,
        double moveDirY,
        double moveDirZ,
        List<SoundLayer> impactSounds,
        boolean isDualHit,
        boolean isOffhand,
        boolean hasBladePositions,
        double tipX,
        double tipY,
        double tipZ,
        double baseX,
        double baseY,
        double baseZ
) implements CustomPacketPayload {

    public C2S_PacketPerformAttack(
            int targetId,
            boolean isPowerAttack,
            float damageMultiplier,
            boolean hasExactHitPos,
            double hitX,
            double hitY,
            double hitZ,
            HitType hitType,
            double moveDirX,
            double moveDirY,
            double moveDirZ,
            List<SoundLayer> impactSounds
    ) {
        this(targetId, isPowerAttack, damageMultiplier, hasExactHitPos, hitX, hitY, hitZ, hitType, moveDirX, moveDirY, moveDirZ, impactSounds, false, false, false, 0, 0, 0, 0, 0, 0);
    }

    public C2S_PacketPerformAttack(
            int targetId,
            boolean isPowerAttack,
            float damageMultiplier,
            boolean hasExactHitPos,
            double hitX,
            double hitY,
            double hitZ,
            HitType hitType,
            double moveDirX,
            double moveDirY,
            double moveDirZ,
            List<SoundLayer> impactSounds,
            boolean isDualHit,
            boolean isOffhand
    ) {
        this(targetId, isPowerAttack, damageMultiplier, hasExactHitPos, hitX, hitY, hitZ, hitType, moveDirX, moveDirY, moveDirZ, impactSounds, isDualHit, isOffhand, false, 0, 0, 0, 0, 0, 0);
    }

    public static final Type<C2S_PacketPerformAttack> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "perform_attack"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketPerformAttack> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeVarInt(msg.targetId);
                        buf.writeBoolean(msg.isPowerAttack);
                        buf.writeFloat(msg.damageMultiplier);
                        buf.writeBoolean(msg.hasExactHitPos);
                        buf.writeDouble(msg.hitX);
                        buf.writeDouble(msg.hitY);
                        buf.writeDouble(msg.hitZ);
                        buf.writeUtf(msg.hitType.name());
                        buf.writeDouble(msg.moveDirX);
                        buf.writeDouble(msg.moveDirY);
                        buf.writeDouble(msg.moveDirZ);
                        if (msg.impactSounds != null) {
                            buf.writeInt(msg.impactSounds.size());
                            for (SoundLayer layer : msg.impactSounds) {
                                layer.write(buf);
                            }
                        } else {
                            buf.writeInt(0);
                        }
                        buf.writeBoolean(msg.isDualHit);
                        buf.writeBoolean(msg.isOffhand);
                        buf.writeBoolean(msg.hasBladePositions);
                        if (msg.hasBladePositions) {
                            buf.writeDouble(msg.tipX);
                            buf.writeDouble(msg.tipY);
                            buf.writeDouble(msg.tipZ);
                            buf.writeDouble(msg.baseX);
                            buf.writeDouble(msg.baseY);
                            buf.writeDouble(msg.baseZ);
                        }
                    },
                    (buf) -> {
                        int targetId = buf.readVarInt();
                        boolean isPowerAttack = buf.readBoolean();
                        float damageMultiplier = buf.readFloat();
                        boolean hasExactHitPos = buf.readBoolean();
                        double hitX = buf.readDouble();
                        double hitY = buf.readDouble();
                        double hitZ = buf.readDouble();
                        HitType hitType = HitType.fromString(buf.readUtf());
                        double moveDirX = buf.readDouble();
                        double moveDirY = buf.readDouble();
                        double moveDirZ = buf.readDouble();
                        int soundsCount = buf.readInt();
                        List<SoundLayer> impactSounds = null;
                        if (soundsCount > 0) {
                            impactSounds = new ArrayList<>(soundsCount);
                            for (int i = 0; i < soundsCount; i++) {
                                impactSounds.add(SoundLayer.read(buf));
                            }
                        }
                        boolean isDualHit = buf.readBoolean();
                        boolean isOffhand = buf.readBoolean();
                        boolean hasBladePositions = buf.readBoolean();
                        double tipX = 0, tipY = 0, tipZ = 0;
                        double baseX = 0, baseY = 0, baseZ = 0;
                        if (hasBladePositions) {
                            tipX = buf.readDouble();
                            tipY = buf.readDouble();
                            tipZ = buf.readDouble();
                            baseX = buf.readDouble();
                            baseY = buf.readDouble();
                            baseZ = buf.readDouble();
                        }
                        return new C2S_PacketPerformAttack(
                                targetId, isPowerAttack, damageMultiplier, hasExactHitPos,
                                hitX, hitY, hitZ, hitType, moveDirX, moveDirY, moveDirZ,
                                impactSounds, isDualHit, isOffhand,
                                hasBladePositions, tipX, tipY, tipZ, baseX, baseY, baseZ
                        );
                    }
            );

    public static void handleData(final C2S_PacketPerformAttack message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            Entity target = player.level().getEntity(message.targetId);

            if (target instanceof LivingEntity victim && victim.isAlive() && !target.isVehicle()) {

                double maxReach = player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
                double distanceToTarget = player.distanceTo(target);

                // Validation: Target must be within interaction range + leniency (target width + lag comp)
                if (distanceToTarget > maxReach + target.getBbWidth() + 2.5) {
                    return; 
                }

                float safeDamageMultiplier = Mth.clamp(message.damageMultiplier(), 0.0f, 10.0f);

                AttackContext.setHitboxAttack(true);
                AttackContext.setIsPowerAttack(message.isPowerAttack());
                AttackContext.setPowerMultiplier(safeDamageMultiplier);
                
                AttackContext.setHasExactHitPos(message.hasExactHitPos());
                AttackContext.setHitX(message.hitX());
                AttackContext.setHitY(message.hitY());
                AttackContext.setHitZ(message.hitZ());

                AttackContext.setHasBladePositions(message.hasBladePositions());
                AttackContext.setTipX(message.tipX());
                AttackContext.setTipY(message.tipY());
                AttackContext.setTipZ(message.tipZ());
                AttackContext.setBaseX(message.baseX());
                AttackContext.setBaseY(message.baseY());
                AttackContext.setBaseZ(message.baseZ());
                
                AttackContext.setCurrentHitType(message.hitType());
                AttackContext.setMoveDirX(message.moveDirX());
                AttackContext.setMoveDirY(message.moveDirY());
                AttackContext.setMoveDirZ(message.moveDirZ());
                AttackContext.setCurrentImpactSounds(message.impactSounds());
                AttackContext.setIsDualHit(message.isDualHit());
                AttackContext.setIsOffhand(message.isOffhand());

                victim.invulnerableTime = 0;
                player.attack(target);
                StyleResourceHelper.addStylePoints(player, (byte) 5);

                boolean hasPaired = SynergyHelper.hasPairedWeapon(player.getMainHandItem());
                if (message.isDualHit()) {
                    BondingManager.addWeaponExp(player, player.getMainHandItem(), 1);
                    if (hasPaired) {
                        SynergyManager.updateSecondaryWeapon(player.getMainHandItem(), sec -> {
                            BondingManager.addWeaponExp(player, sec, 1);
                            return sec;
                        });
                    } else {
                        BondingManager.addWeaponExp(player, player.getOffhandItem(), 1);
                    }
                } else if (message.isOffhand()) {
                    if (hasPaired) {
                        SynergyManager.updateSecondaryWeapon(player.getMainHandItem(), sec -> {
                            BondingManager.addWeaponExp(player, sec, 1);
                            return sec;
                        });
                    } else {
                        BondingManager.addWeaponExp(player, player.getOffhandItem(), 1);
                    }
                } else {
                    BondingManager.addWeaponExp(player, player.getMainHandItem(), 1);
                }

                AttackContext.clear();
            }
        }).exceptionally(e -> {
            context.connection().disconnect(Component.literal("HnS Hit Error: " + e.getMessage()));
            return null;
        });
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
