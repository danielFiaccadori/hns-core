package net.dndats.hnscript.scripting.registry;

import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.scripting.loaders.AnnotatedScriptObjectLoader;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.helper.HnsAnnotationDiscoveryHelper;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class HnsObjectRegistry {

    private static final Map<Class<? extends ScriptableObject>, AnnotatedScriptObjectLoader<? extends ScriptableObject>> LOADERS_BY_CLASS =
            new ConcurrentHashMap<>();
    private static final Map<String, AnnotatedScriptObjectLoader<? extends ScriptableObject>> LOADERS_BY_ROOT_TYPE =
            new ConcurrentHashMap<>();

    private HnsObjectRegistry() {
    }

    @SuppressWarnings("unchecked")
    @Nullable
    public static synchronized <T extends ScriptableObject> AnnotatedScriptObjectLoader<T> register(Class<T> objectClass) {
        if (objectClass == null) {
            throw new IllegalArgumentException("Object class cannot be null.");
        }
        AnnotatedScriptObjectLoader<? extends ScriptableObject> existing = LOADERS_BY_CLASS.get(objectClass);
        if (existing != null) {
            return (AnnotatedScriptObjectLoader<T>) existing;
        }

        HnsObjectSchema<T> schema = HnsObjectSchema.of(objectClass);
        if (!HnsAnnotationDiscoveryHelper.isModRequirementMet(schema.getRequiredMod())) {
            return null;
        }

        AnnotatedScriptObjectLoader<T> loader = new AnnotatedScriptObjectLoader<>(schema);
        LOADERS_BY_CLASS.put(objectClass, loader);
        LOADERS_BY_ROOT_TYPE.put(schema.getCanonicalRootType(), loader);

        ScriptDomainDescriptor existingDescriptor = ScriptDomainRegistry.getByRootType(schema.getCanonicalRootType());
        if (existingDescriptor == null
                || existingDescriptor.loader() == null
                || existingDescriptor.loader() instanceof AnnotatedScriptObjectLoader<?>) {
            ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                    schema.getCanonicalRootType(),
                    schema.getDirectory(),
                    schema.getCapability(),
                    () -> loader,
                    loader::applySyncData,
                    schema.getSyncOrder()
            ));
        }

        return loader;
    }

    @SuppressWarnings("unchecked")
    @Nullable
    public static <T extends ScriptableObject> AnnotatedScriptObjectLoader<T> getLoader(Class<T> objectClass) {
        HnsBootstrapManager.ensureBootstrapped();
        if (objectClass == null) {
            return null;
        }
        return (AnnotatedScriptObjectLoader<T>) LOADERS_BY_CLASS.get(objectClass);
    }

    @Nullable
    public static AnnotatedScriptObjectLoader<? extends ScriptableObject> getLoaderByRootType(@Nullable String rootType) {
        HnsBootstrapManager.ensureBootstrapped();
        if (rootType == null || rootType.isBlank()) {
            return null;
        }
        return LOADERS_BY_ROOT_TYPE.get(rootType);
    }

    @Nullable
    public static <T extends ScriptableObject> T get(Class<T> objectClass, @Nullable ResourceLocation id) {
        AnnotatedScriptObjectLoader<T> loader = getLoader(objectClass);
        return loader != null ? loader.get(id) : null;
    }

    public static <T extends ScriptableObject> Map<ResourceLocation, T> getAll(Class<T> objectClass) {
        AnnotatedScriptObjectLoader<T> loader = getLoader(objectClass);
        return loader != null ? loader.getAll() : Collections.emptyMap();
    }

    public static <T extends ScriptableObject> Collection<T> values(Class<T> objectClass) {
        AnnotatedScriptObjectLoader<T> loader = getLoader(objectClass);
        return loader != null ? loader.values() : Collections.emptyList();
    }

    public static Collection<AnnotatedScriptObjectLoader<? extends ScriptableObject>> getAllLoaders() {
        HnsBootstrapManager.ensureBootstrapped();
        return Collections.unmodifiableCollection(LOADERS_BY_CLASS.values());
    }
}
