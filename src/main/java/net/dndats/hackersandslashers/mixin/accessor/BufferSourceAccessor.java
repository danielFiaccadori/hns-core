package net.dndats.hackersandslashers.mixin.accessor;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import java.util.SequencedMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Accessor for MultiBufferSource.BufferSource fixed buffers map.
 */
@Mixin(MultiBufferSource.BufferSource.class)
public interface BufferSourceAccessor {

    @Accessor("fixedBuffers")
    SequencedMap<RenderType, ByteBufferBuilder> getFixedBuffers();

    @Accessor("fixedBuffers")
    @Mutable
    void setFixedBuffers(SequencedMap<RenderType, ByteBufferBuilder> fixedBuffers);
}
