package net.dndats.hackersandslashers.common.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record WeaponBondingData(int exp, int level) {

    public static final int EXP_PER_LEVEL = 10;

    public static final WeaponBondingData DEFAULT = new WeaponBondingData(0, 1);

    public static final Codec<WeaponBondingData> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                    Codec.INT.fieldOf("exp").forGetter(WeaponBondingData::exp),
                    Codec.INT.fieldOf("level").forGetter(WeaponBondingData::level)
            ).apply(instance, WeaponBondingData::new)
    );

    public static final StreamCodec<ByteBuf, WeaponBondingData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WeaponBondingData::exp,
            ByteBufCodecs.VAR_INT, WeaponBondingData::level,
            WeaponBondingData::new
    );

    public WeaponBondingData withAddedExp(int amount) {
        int newExp = this.exp + amount;
        int newLevel = computeLevel(newExp);
        return new WeaponBondingData(newExp, newLevel);
    }

    public static int computeLevel(int totalExp) {
        return (totalExp / EXP_PER_LEVEL) + 1;
    }
}
