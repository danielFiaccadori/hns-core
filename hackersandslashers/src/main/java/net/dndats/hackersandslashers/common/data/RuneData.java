package net.dndats.hackersandslashers.common.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * This data component holds the identifier for the creation of the runes on the creative tabs
 * Here, for now, we only store its id.
 */
public record RuneData(ResourceLocation runeId) {

        // TODO: add a way for reading low quality pixel art images to replace the icons

    public static final Codec<RuneData> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                    ResourceLocation.CODEC.fieldOf("rune_id").forGetter(RuneData::runeId)
            ).apply(instance, RuneData::new)
    );

    public static final StreamCodec<ByteBuf, RuneData> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, RuneData::runeId,
            RuneData::new
    );
}
