package net.dndats.hnscript.api;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public interface HnsActionContext {

    @Nullable
    Player player();

    @Nullable
    Entity target();

    @Nullable
    Entity subject();

    @Nullable
    ItemStack weapon();

    Map<String, Object> parameters();

    default boolean hasExplicitSubject() {
        return subject() != null;
    }

    HnsActionContext withSubject(@Nullable Entity newSubject);

    @Nullable
    default Entity activeEntity() {
        if (subject() != null) {
            return subject();
        }
        return player() != null ? player() : target();
    }

    @Nullable
    default Player activePlayer() {
        if (subject() != null) {
            return subject() instanceof Player scopedPlayer ? scopedPlayer : null;
        }
        return player();
    }

    @Nullable
    default Object getParameter(String name) {
        Map<String, Object> map = parameters();
        return name != null && map != null ? map.get(name) : null;
    }

    @Nullable
    default Level level() {
        if (subject() != null) {
            return subject().level();
        }
        if (player() != null) {
            return player().level();
        }
        if (target() != null) {
            return target().level();
        }
        return null;
    }
}
