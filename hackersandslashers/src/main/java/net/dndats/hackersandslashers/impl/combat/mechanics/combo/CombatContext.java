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

public record CombatContext(
        Player player,
        Entity target,
        @Nullable Entity subject,
        ItemStack weapon,
        WeaponComboStep step,
        Map<String, Object> parameters
) implements HnsActionContext {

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

    public boolean hasExplicitSubject() {
        return this.subject != null;
    }

    public CombatContext withSubject(@Nullable Entity newSubject) {
        return new CombatContext(this.player, this.target, newSubject, this.weapon, this.step, this.parameters);
    }

    @Nullable
    public Entity activeEntity() {
        if (this.subject != null) {
            return this.subject;
        }
        return this.player != null ? this.player : this.target;
    }

    @Nullable
    public Player activePlayer() {
        if (this.subject != null) {
            return this.subject instanceof Player scopedPlayer ? scopedPlayer : null;
        }
        return this.player;
    }

    @Nullable
    public Object getParameter(String name) {
        return name != null ? this.parameters.get(name) : null;
    }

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
