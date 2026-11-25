package net.dndats.hnscript.api;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;

/**
 * Default standalone {@link HnsActionContext} record used when no host-specialized context is provided.
 */
public record SimpleHnsContext(
        @Nullable Player player,
        @Nullable Entity target,
        @Nullable Entity subject,
        @Nullable ItemStack weapon,
        Map<String, Object> parameters
) implements HnsActionContext {

    public SimpleHnsContext {
        parameters = parameters != null ? Collections.unmodifiableMap(parameters) : Collections.emptyMap();
    }

    @Override
    public HnsActionContext withSubject(@Nullable Entity newSubject) {
        return new SimpleHnsContext(this.player, this.target, newSubject, this.weapon, this.parameters);
    }
}
