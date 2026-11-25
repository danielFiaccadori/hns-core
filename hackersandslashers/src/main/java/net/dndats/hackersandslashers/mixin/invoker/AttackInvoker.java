package net.dndats.hackersandslashers.mixin.invoker;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface AttackInvoker {

    @Invoker("startAttack")
    boolean invokeStartAttack();

}
