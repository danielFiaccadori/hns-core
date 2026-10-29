package net.dndats.hackersandslashers.client.animations;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.renderer.entity.EntityRenderer;

public class ModelPartCache {

    private static final Map<Class<?>, Map<String, Field>> MODEL_PARTS_CACHE = new ConcurrentHashMap<>();

    public static Map<String, Field> getModelFields(Class<?> clazz) {
        return MODEL_PARTS_CACHE.computeIfAbsent(clazz, c -> {
            Map<String, Field> map = new HashMap<>();
            Class<?> current = c;
            while (current != null && current != Object.class) {
                for (Field field : current.getDeclaredFields()) {
                    if (ModelPart.class.isAssignableFrom(field.getType())) {
                        field.setAccessible(true);
                        String name = field.getName();
                        map.put(name.toLowerCase(), field);
                        String snakeCase = name.replaceAll("([a-z])([A-Z]+)", "$1_$2").toLowerCase();
                        map.put(snakeCase, field);
                    }
                }
                current = current.getSuperclass();
            }
            return map;
        });
    }

    public static ModelPart getCachedModelPart(LivingEntity entity, String boneName) {
        try {
            EntityRenderer<?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
            if (renderer instanceof LivingEntityRenderer ler) {
                EntityModel<?> model = ler.getModel();
                if (model instanceof HierarchicalModel<?> hm) {
                    return hm.getAnyDescendantWithName(boneName).orElse(null);
                }
                
                Map<String, Field> fields = getModelFields(model.getClass());
                Field field = fields.get(boneName.toLowerCase());
                if (field != null) {
                    return (ModelPart) field.get(model);
                }
            }
        } catch (Exception e) {}
        return null;
    }
}
