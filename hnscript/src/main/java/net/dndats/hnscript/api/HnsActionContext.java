package net.dndats.hnscript.api;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Host-agnostic execution context contract passed to HnScript actions and expressions.
 * Host mods (such as Hackers 'n Slashers via {@code CombatContext}) may implement this interface
 * directly to carry additional domain-specific metadata.
 */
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

    /**
     * Returns whether an explicit {@code at <param> { ... }} scope overrode the active subject.
     */
    default boolean hasExplicitSubject() {
        return subject() != null;
    }

    /**
     * Returns a copy of this context with {@code subject} rebound to {@code newSubject}.
     */
    HnsActionContext withSubject(@Nullable Entity newSubject);

    /**
     * Resolves the active entity to operate on: explicit scoped subject if present,
     * otherwise falls back to player or target.
     */
    @Nullable
    default Entity activeEntity() {
        if (subject() != null) {
            return subject();
        }
        return player() != null ? player() : target();
    }

    /**
     * Resolves the active entity strictly as a {@link Player} when inside an {@code at} scope,
     * preventing non-player subjects from falling back silently to the initiator player.
     */
    @Nullable
    default Player activePlayer() {
        if (subject() != null) {
            return subject() instanceof Player scopedPlayer ? scopedPlayer : null;
        }
        return player();
    }

    /**
     * Resolves a named parameter from the dispatched event payload.
     */
    @Nullable
    default Object getParameter(String name) {
        Map<String, Object> map = parameters();
        return name != null && map != null ? map.get(name) : null;
    }

    /**
     * Resolves the world level from the active subject, player, or target entity.
     */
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
