package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.extras.rework.sweeping.SweepingWaveEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;

public record C2S_PacketTriggerSweepAttack(float damage, float targetYaw) implements CustomPacketPayload {

    public static final Type<C2S_PacketTriggerSweepAttack> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "trigger_sweep"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketTriggerSweepAttack> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeFloat(msg.damage());
                        buf.writeFloat(msg.targetYaw());
                    },
                    (buf) -> new C2S_PacketTriggerSweepAttack(
                            buf.readFloat(),
                            buf.readFloat()
                    )
            );

    public static void handleData(final C2S_PacketTriggerSweepAttack message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();

            int sweepLevel = player.getMainHandItem().getEnchantmentLevel(player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SWEEPING_EDGE));
            float damageMultiplier = sweepLevel * 0.10f;
            float baseDamage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            float safeDamage = baseDamage * damageMultiplier;

            SweepingWaveEntity wave = new SweepingWaveEntity(player.level(), player, safeDamage, 1.0f, message.targetYaw());

            player.level().addFreshEntity(wave);

            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, 1.0f, 1.5f);
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
