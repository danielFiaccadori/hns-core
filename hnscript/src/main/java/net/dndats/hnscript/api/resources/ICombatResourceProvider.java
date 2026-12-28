package net.dndats.hnscript.api.resources;

import net.dndats.hnscript.api.annotations.HnsResource;
import net.dndats.hnscript.utils.helper.HnsTypeCoercionHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public interface ICombatResourceProvider {

    int DEFAULT_HUD_COLOR = 0xB21AFF;

    @Nullable
    default ResourceLocation getId() {
        HnsResource meta = getClass().getAnnotation(HnsResource.class);
        if (meta == null || meta.id().isBlank()) {
            return null;
        }
        return ResourceLocation.tryParse(meta.id().trim());
    }

    default List<String> getAliases() {
        HnsResource meta = getClass().getAnnotation(HnsResource.class);
        return (meta != null && meta.aliases().length > 0) ? List.of(meta.aliases()) : List.of();
    }

    default boolean isEnabled() {
        return true;
    }

    double getCurrent(LivingEntity entity);

    default double getMax(LivingEntity entity) {
        HnsResource meta = getClass().getAnnotation(HnsResource.class);
        return meta != null ? meta.maxValue() : 10.0;
    }

    default int getHudColor() {
        HnsResource meta = getClass().getAnnotation(HnsResource.class);
        return meta != null ? HnsTypeCoercionHelper.parseRgbHex(meta.color(), DEFAULT_HUD_COLOR) : DEFAULT_HUD_COLOR;
    }

    default ResourceHudStyle getHudStyle() {
        HnsResource meta = getClass().getAnnotation(HnsResource.class);
        return meta != null ? meta.hud() : ResourceHudStyle.NONE;
    }

    default void regenerateResource(LivingEntity entity) {
    }

    boolean tryConsume(LivingEntity entity, double amount, boolean simulate);

    double restore(LivingEntity entity, double amount);

    void set(LivingEntity entity, double value);
}
