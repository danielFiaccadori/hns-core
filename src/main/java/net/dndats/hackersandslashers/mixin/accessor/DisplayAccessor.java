package net.dndats.hackersandslashers.mixin.accessor;

import com.mojang.math.Transformation;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.class)
public interface DisplayAccessor {

    @Invoker("setTransformation")
    void HnS$setTransformation(Transformation blockState);

    @Invoker("setBrightnessOverride")
    void HnS$setBrightnessOverride(Brightness brightness);

}
