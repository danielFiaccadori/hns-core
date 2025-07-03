package net.dndats.hackersandslashers.mixin.accessor;

import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Optional;

@Mixin(RenderStateShard.TextureStateShard.class)
public interface TextureShardAccessor {

    @Accessor("texture")
    Optional<ResourceLocation> getTexture();

}
