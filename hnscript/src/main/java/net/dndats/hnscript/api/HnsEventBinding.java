package net.dndats.hnscript.api;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;

public interface HnsEventBinding {

    @Nullable
    default Player getEventPlayer() {
        return null;
    }

    @Nullable
    default Entity getEventTarget() {
        return null;
    }

    @Nullable
    default Entity getEventSubject() {
        return getEventPlayer();
    }

    @Nullable
    default ItemStack getEventWeapon() {
        return null;
    }

    default Map<String, Object> toEventParams() {
        return Collections.emptyMap();
    }
}
