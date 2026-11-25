package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.api.HnsActionContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;

/**
 * Contextual data container passed to action execution callbacks, carrying the primary
 * player, target entity, active scoped subject, weapon, combo step, and named event parameters.
 */
public record CombatContext(
        Player player,
        Entity target,
        @Nullable Entity subject,
        ItemStack weapon,
        WeaponComboStep step,
        Map<String, Object> parameters
) implements HnsActionContext {

    /**
     * Wraps or casts a generic {@link HnsActionContext} to a {@link CombatContext}.
     */
    public static CombatContext fromActionContext(@Nullable HnsActionContext ctx) {
        if (ctx instanceof CombatContext cc) {
            return cc;
        }
        if (ctx == null) {
            return new CombatContext(null, null);
        }
        return new CombatContext(ctx.player(), ctx.target(), ctx.subject(), ctx.weapon(), null, ctx.parameters());
    }

    public CombatContext(
            Player player,
            Entity target,
            @Nullable Entity subject,
            ItemStack weapon,
            WeaponComboStep step,
            Map<String, Object> parameters
    ) {
        this.player = player;
        this.target = target;
        this.subject = subject;
        this.weapon = weapon;
        this.step = step;
        this.parameters = parameters != null ? Collections.unmodifiableMap(parameters) : Collections.emptyMap();
    }

    public CombatContext(Player player, Entity target, ItemStack weapon, WeaponComboStep step) {
        this(player, target, null, weapon, step, Collections.emptyMap());
    }

    public CombatContext(Player player, Entity target) {
        this(player, target, null, player != null ? player.getMainHandItem() : null, null, Collections.emptyMap());
    }

    /**
     * Returns whether an explicit {@code at <param> { ... }} scope overrode the active subject.
     */
    public boolean hasExplicitSubject() {
        return this.subject != null;
    }

    /**
     * Returns a copy of this context with {@code subject} rebound to {@code newSubject}.
     */
    public CombatContext withSubject(@Nullable Entity newSubject) {
        return new CombatContext(this.player, this.target, newSubject, this.weapon, this.step, this.parameters);
    }

    /**
     * Resolves the active entity to operate on: explicit scoped subject if present,
     * otherwise falls back to player or target.
     */
    @Nullable
    public Entity activeEntity() {
        if (this.subject != null) {
            return this.subject;
        }
        return this.player != null ? this.player : this.target;
    }

    /**
     * Resolves the active entity strictly as a {@link Player} when inside an {@code at} scope,
     * preventing non-player subjects from falling back silently to the initiator player.
     */
    @Nullable
    public Player activePlayer() {
        if (this.subject != null) {
            return this.subject instanceof Player scopedPlayer ? scopedPlayer : null;
        }
        return this.player;
    }

    /**
     * Resolves a named parameter from the dispatched event payload.
     */
    @Nullable
    public Object getParameter(String name) {
        return name != null ? this.parameters.get(name) : null;
    }

    /**
     * Resolves the world level from the active subject, player, or target entity.
     *
     * @return The active Level, or null if no entity is available.
     */
    public Level level() {
        if (this.subject != null) {
            return this.subject.level();
        }
        if (this.player != null) {
            return this.player.level();
        }
        if (this.target != null) {
            return this.target.level();
        }
        return null;
    }
}
