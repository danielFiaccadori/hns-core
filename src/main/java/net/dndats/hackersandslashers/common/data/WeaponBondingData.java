package net.dndats.hackersandslashers.common.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Stores the bonding EXP and level for a weapon.
 * Level is derived from EXP: level = (exp / EXP_PER_LEVEL) + 1.
 */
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

    /**
     * Returns a new WeaponBondingData with the given amount of EXP added,
     * and the level recalculated accordingly.
     */
    public WeaponBondingData withAddedExp(int amount) {
        int newExp = this.exp + amount;
        int newLevel = computeLevel(newExp);
        return new WeaponBondingData(newExp, newLevel);
    }

    /**
     * Computes the level from a given EXP total.
     * Level 1 = 0-9 EXP, Level 2 = 10-19 EXP, etc.
     */
    public static int computeLevel(int totalExp) {
        return (totalExp / EXP_PER_LEVEL) + 1;
    }
}
