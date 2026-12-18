package net.dndats.hnscript.scripting.reflection;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.reflection.HnsPropertyBinder.ComponentFieldBinding;
import net.dndats.hnscript.scripting.reflection.HnsPropertyBinder.PropertyBinding;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cold-path cached reflection schema for instantiating and populating an HnScript Object Component
 * ({@link ScriptComponent} or nested sub-block class) from a {@link JsonObject}.
 *
 * @param <C> Component class type.
 */
public final class HnsComponentSchema<C> {

    private static final ConcurrentHashMap<Class<?>, HnsComponentSchema<?>> CACHE = new ConcurrentHashMap<>();

    private final Class<C> componentClass;
    @Nullable
    private final HnsComponent classAnnotation;
    private final String primaryKey;
    private final Set<Class<? extends ScriptableObject>> targetTypes;
    @Nullable
    private final Constructor<C> noArgConstructor;
    @Nullable
    private final Method factoryMethod;
    private final boolean acceptsRawElementPostLoad;
    private final List<PropertyBinding> propertyBindings;
    private final List<ComponentFieldBinding> nestedComponentBindings;
    private final List<Method> postLoadMethods;

    private HnsComponentSchema(Class<C> componentClass) {
        this.componentClass = componentClass;
        this.classAnnotation = componentClass.getAnnotation(HnsComponent.class);

        String rawKey = (this.classAnnotation != null && !this.classAnnotation.value().trim().isEmpty())
                ? this.classAnnotation.value().trim()
                : componentClass.getSimpleName();
        this.primaryKey = rawKey;
        this.targetTypes = (this.classAnnotation != null && this.classAnnotation.targets().length > 0)
                ? Set.of(this.classAnnotation.targets())
                : Set.of();

        this.propertyBindings = HnsPropertyBinder.collectPropertyBindings(componentClass);
        this.nestedComponentBindings = HnsPropertyBinder.collectComponentFieldBindings(componentClass);
        this.postLoadMethods = HnsPropertyBinder.collectPostLoadMethods(componentClass);

        this.noArgConstructor = resolveNoArgConstructor(componentClass);
        this.factoryMethod = resolveFactoryMethod(componentClass);
        this.acceptsRawElementPostLoad = hasRawElementPostLoad(this.postLoadMethods);

        if (this.noArgConstructor == null && this.factoryMethod == null) {
            throw new IllegalArgumentException(
                    "Component class '" + componentClass.getName()
                            + "' must declare an accessible no-arg constructor or a static fromJson(...) method."
            );
        }
    }

    /**
     * Checks whether {@code targetClass} is a structured component or leaf value type that can be
     * populated by {@link HnsComponentSchema} from a primitive, array, or object JSON element.
     */
    public static boolean supportsElementInstantiation(Class<?> targetClass) {
        if (targetClass == null || targetClass.isPrimitive() || targetClass.isInterface()
                || Modifier.isAbstract(targetClass.getModifiers())
                || targetClass == Object.class || targetClass == String.class) {
            return false;
        }
        try {
            HnsComponentSchema<?> schema = of(targetClass);
            return schema.factoryMethod != null
                    || schema.acceptsRawElementPostLoad
                    || !schema.propertyBindings.isEmpty();
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    /**
     * Resolves or compiles the cached {@link HnsComponentSchema} for {@code componentClass}.
     */
    @SuppressWarnings("unchecked")
    public static <C> HnsComponentSchema<C> of(Class<C> componentClass) {
        if (componentClass == null) {
            throw new IllegalArgumentException("Component class cannot be null.");
        }
        HnsComponentSchema<C> existing = (HnsComponentSchema<C>) CACHE.get(componentClass);
        if (existing != null) {
            return existing;
        }
        // Construct outside computeIfAbsent so nested @HnsComponent lookups never hit ConcurrentHashMap bin locks.
        HnsComponentSchema<C> created = new HnsComponentSchema<>(componentClass);
        HnsComponentSchema<C> raced = (HnsComponentSchema<C>) CACHE.putIfAbsent(componentClass, created);
        return raced != null ? raced : created;
    }

    public Class<C> getComponentClass() {
        return this.componentClass;
    }

    @Nullable
    public HnsComponent getClassAnnotation() {
        return this.classAnnotation;
    }

    public String getPrimaryKey() {
        return this.primaryKey;
    }

    public Set<Class<? extends ScriptableObject>> getTargetTypes() {
        return this.targetTypes;
    }

    public boolean isRootLevel() {
        return this.classAnnotation != null && this.classAnnotation.rootLevel();
    }

    public boolean supportsRawElementPostLoad() {
        return this.acceptsRawElementPostLoad;
    }

    public boolean isRequired() {
        return this.classAnnotation != null && this.classAnnotation.required();
    }

    public boolean isAllowDynamicKeys() {
        return this.classAnnotation != null && this.classAnnotation.allowDynamicKeys();
    }

    public PropertyScope getScope() {
        return this.classAnnotation != null ? this.classAnnotation.scope() : PropertyScope.ROOT_ONLY;
    }

    public String[] getPresenceKeys() {
        return this.classAnnotation != null ? this.classAnnotation.presenceKeys() : new String[0];
    }

    public List<PropertyBinding> getPropertyBindings() {
        return this.propertyBindings;
    }

    public List<ComponentFieldBinding> getNestedComponentBindings() {
        return this.nestedComponentBindings;
    }

    /**
     * Checks whether this component is eligible to attach to {@code owner}.
     */
    public boolean acceptsOwner(@Nullable ScriptableObject owner) {
        if (owner == null) {
            return false;
        }
        if (this.targetTypes.isEmpty()) {
            return true;
        }
        for (Class<? extends ScriptableObject> targetType : this.targetTypes) {
            if (targetType.isInstance(owner)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Extracts and populates a component instance from a {@link ScriptableObject}'s root JSON if present
     * and eligible for {@code owner}. Supports named blocks, polymorphic element values, and
     * {@link HnsComponent#rootLevel()} flat properties.
     */
    @Nullable
    public C extractFromOwnerJson(@Nullable ScriptableObject owner, @Nullable JsonObject rootJson) {
        if (owner == null || rootJson == null || !acceptsOwner(owner)) {
            return null;
        }
        PropertyScope scope = this.classAnnotation != null ? this.classAnnotation.scope() : PropertyScope.ROOT_ONLY;
        JsonObject setupObj = (rootJson.has("setup") && rootJson.get("setup").isJsonObject())
                ? rootJson.getAsJsonObject("setup")
                : null;
        JsonElement found = HnsPropertyBinder.findElement(this.primaryKey, scope, setupObj, rootJson);
        String defaultNs = (owner.getId() != null && !owner.getId().getNamespace().isBlank())
                ? owner.getId().getNamespace()
                : HnScriptMod.defaultNamespace();

        boolean isRootLevel = this.classAnnotation != null && this.classAnnotation.rootLevel();

        if (found != null && !found.isJsonNull()) {
            if (isRootLevel && found.isJsonObject()) {
                return instantiateFromOwnerScope(owner, found.getAsJsonObject(), setupObj, rootJson, defaultNs);
            }
            return instantiateFromElement(found, owner, defaultNs);
        }

        if (isRootLevel && (hasAnyDeclaredKey(setupObj, rootJson, scope) || canSelfFilterRootPresence())) {
            C populated = instantiateFromOwnerScope(owner, null, setupObj, rootJson, defaultNs);
            if (populated instanceof ScriptComponent sc && sc.isEmptyComponent()) {
                return null;
            }
            return populated;
        }

        if (this.factoryMethod != null && "fromRootJson".equals(this.factoryMethod.getName())) {
            return invokeFactory(rootJson, this.componentClass.getSimpleName());
        }
        if (this.classAnnotation != null && this.classAnnotation.required()) {
            throw new IllegalArgumentException(
                    "Missing required component block '" + this.primaryKey
                            + "' in " + owner.getClass().getSimpleName() + "."
            );
        }
        return null;
    }

    /**
     * Instantiates and populates a component from an arbitrary {@link JsonElement} (object, array, or primitive).
     */
    @Nullable
    public C instantiateFromElement(
            @Nullable JsonElement element,
            @Nullable ScriptableObject owner,
            @Nullable String defaultNamespace
    ) {
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (element.isJsonObject()) {
            return instantiateAndPopulate(element.getAsJsonObject(), owner, defaultNamespace);
        }

        String ownerName = this.componentClass.getSimpleName();
        if (this.factoryMethod != null && JsonElement.class.equals(this.factoryMethod.getParameterTypes()[0])) {
            return invokeFactory(element, ownerName);
        }

        if (this.noArgConstructor != null) {
            if (this.acceptsRawElementPostLoad) {
                C instance = instantiateDefault(ownerName);
                HnsPropertyBinder.invokePostLoadMethods(
                        instance, this.postLoadMethods, null, element, owner, null, ownerName
                );
                return instance;
            }
            if (this.propertyBindings.size() == 1 && this.nestedComponentBindings.isEmpty()) {
                PropertyBinding single = this.propertyBindings.get(0);
                Object coerced = HnsPropertyBinder.coerceJsonElement(
                        element,
                        single.rawType(),
                        single.genericType(),
                        single.annotation().scriptRef(),
                        defaultNamespace,
                        ownerName + "." + single.primaryKey()
                );
                if (coerced != null || !single.rawType().isPrimitive()) {
                    C instance = instantiateDefault(ownerName);
                    HnsPropertyBinder.setFieldValue(instance, single.field(), coerced, ownerName);
                    if (!this.postLoadMethods.isEmpty()) {
                        HnsPropertyBinder.invokePostLoadMethods(
                                instance, this.postLoadMethods, null, element, owner, null, ownerName
                        );
                    }
                    return instance;
                }
            }
        }

        throw new IllegalArgumentException(
                "Component '" + this.primaryKey + "' in "
                        + (owner != null ? owner.getClass().getSimpleName() : ownerName)
                        + " must be a block '{ ... }'."
        );
    }

    /**
     * Instantiates and populates a component instance from {@code componentJson}.
     */
    public C instantiateAndPopulate(JsonObject componentJson, @Nullable String defaultNamespace) {
        return instantiateAndPopulate(componentJson, null, defaultNamespace);
    }

    /**
     * Instantiates and populates a component instance from {@code componentJson} with optional {@code owner}.
     */
    public C instantiateAndPopulate(
            JsonObject componentJson,
            @Nullable ScriptableObject owner,
            @Nullable String defaultNamespace
    ) {
        JsonObject safeJson = componentJson != null ? componentJson : new JsonObject();
        String ownerName = this.componentClass.getSimpleName();

        boolean hasAnnotatedFields = !this.propertyBindings.isEmpty() || !this.nestedComponentBindings.isEmpty();
        boolean boundViaFactoryOnly = false;
        C instance;
        if (this.factoryMethod != null && (!hasAnnotatedFields || this.noArgConstructor == null)) {
            instance = invokeFactory(safeJson, ownerName);
            if (instance == null) {
                return null;
            }
            boundViaFactoryOnly = (this.noArgConstructor == null);
        } else {
            instance = instantiateDefault(ownerName);
        }

        if (hasAnnotatedFields) {
            JsonObject nestedSetup = null;
            if (safeJson.has("setup") && !safeJson.get("setup").isJsonNull()) {
                if (!safeJson.get("setup").isJsonObject()) {
                    throw new IllegalArgumentException(
                            "'setup' inside component '" + this.primaryKey + "' must be a block '{ ... }'."
                    );
                }
                nestedSetup = safeJson.getAsJsonObject("setup");
            }

            boolean allowDynamic = this.classAnnotation != null && this.classAnnotation.allowDynamicKeys();
            if (!allowDynamic) {
                validateComponentBlockKeys(safeJson, nestedSetup);
            }

            if (!boundViaFactoryOnly) {
                for (PropertyBinding binding : this.propertyBindings) {
                    HnsPropertyBinder.bindProperty(instance, binding, nestedSetup, safeJson, ownerName, defaultNamespace);
                }

                bindNestedComponents(instance, null, nestedSetup, safeJson, owner, ownerName, defaultNamespace);
            }
        }

        if (!this.postLoadMethods.isEmpty()) {
            HnsPropertyBinder.invokePostLoadMethods(
                    instance, this.postLoadMethods, safeJson, safeJson, owner, null, ownerName
            );
        }

        return instance;
    }

    @Nullable
    private C instantiateFromOwnerScope(
            @Nullable ScriptableObject owner,
            @Nullable JsonObject dedicatedBlock,
            @Nullable JsonObject ownerSetupObj,
            JsonObject ownerRootJson,
            @Nullable String defaultNamespace
    ) {
        String ownerName = this.componentClass.getSimpleName();
        boolean hasAnnotatedFields = !this.propertyBindings.isEmpty() || !this.nestedComponentBindings.isEmpty();
        boolean allowDynamic = this.classAnnotation != null && this.classAnnotation.allowDynamicKeys();
        if (dedicatedBlock != null && hasAnnotatedFields && !allowDynamic) {
            JsonObject nestedSetup = (dedicatedBlock.has("setup") && dedicatedBlock.get("setup").isJsonObject())
                    ? dedicatedBlock.getAsJsonObject("setup")
                    : null;
            validateComponentBlockKeys(dedicatedBlock, nestedSetup);
        }
        C instance = instantiateDefault(ownerName);

        for (PropertyBinding binding : this.propertyBindings) {
            HnsPropertyBinder.bindProperty(
                    instance, binding, dedicatedBlock, ownerSetupObj, ownerRootJson, ownerName, defaultNamespace
            );
        }

        bindNestedComponents(
                instance, dedicatedBlock, ownerSetupObj, ownerRootJson, owner, ownerName, defaultNamespace
        );

        if (!this.postLoadMethods.isEmpty()) {
            HnsPropertyBinder.invokePostLoadMethods(
                    instance,
                    this.postLoadMethods,
                    ownerRootJson,
                    dedicatedBlock != null ? dedicatedBlock : ownerRootJson,
                    owner,
                    null,
                    ownerName
            );
        }

        return instance;
    }

    private void bindNestedComponents(
            C instance,
            @Nullable JsonObject primaryBlock,
            @Nullable JsonObject setupObj,
            JsonObject rootJson,
            @Nullable ScriptableObject owner,
            String ownerName,
            @Nullable String defaultNamespace
    ) {
        for (ComponentFieldBinding compBinding : this.nestedComponentBindings) {
            JsonElement found = primaryBlock != null
                    ? HnsPropertyBinder.findInObject(primaryBlock, compBinding.primaryKey())
                    : null;
            if (found == null || found.isJsonNull()) {
                found = HnsPropertyBinder.findElement(
                        compBinding.primaryKey(), compBinding.annotation().scope(), setupObj, rootJson
                );
            }
            if (found == null || found.isJsonNull()) {
                if (compBinding.annotation().required()) {
                    throw new IllegalArgumentException(
                            "Missing required component block '" + compBinding.primaryKey() + "' in " + ownerName + "."
                    );
                }
                continue;
            }
            Object child = compBinding.componentSchema().instantiateFromElement(found, owner, defaultNamespace);
            HnsPropertyBinder.setFieldValue(instance, compBinding.field(), child, ownerName);
        }
    }

    /**
     * Collects allowed JSON keys contributed by this globally registered component to an owning
     * {@link ScriptableObject}'s {@code setup} or {@code root} object for {@code targetScope}.
     */
    public void collectAllowedOwnerKeys(PropertyScope targetScope, Set<String> sink) {
        PropertyScope compScope = this.classAnnotation != null ? this.classAnnotation.scope() : PropertyScope.ROOT_ONLY;
        boolean isRootLevel = this.classAnnotation != null && this.classAnnotation.rootLevel();
        String[] presence = this.classAnnotation != null ? this.classAnnotation.presenceKeys() : new String[0];
        collectAllowedKeysInternal(targetScope, compScope, isRootLevel, this.primaryKey, presence, sink);
    }

    /**
     * Collects allowed JSON keys contributed by a field-bound {@link HnsComponent} to its enclosing object
     * for {@code targetScope}.
     */
    public void collectAllowedFieldComponentKeys(
            PropertyScope targetScope,
            @Nullable HnsComponent fieldAnnotation,
            Set<String> sink
    ) {
        PropertyScope compScope = fieldAnnotation != null ? fieldAnnotation.scope()
                : (this.classAnnotation != null ? this.classAnnotation.scope() : PropertyScope.ROOT_ONLY);
        boolean isRootLevel = (fieldAnnotation != null && fieldAnnotation.rootLevel())
                || (this.classAnnotation != null && this.classAnnotation.rootLevel());
        String key = (fieldAnnotation != null && !fieldAnnotation.value().trim().isEmpty())
                ? fieldAnnotation.value().trim()
                : this.primaryKey;
        String[] presence = (fieldAnnotation != null && fieldAnnotation.presenceKeys().length > 0)
                ? fieldAnnotation.presenceKeys()
                : (this.classAnnotation != null ? this.classAnnotation.presenceKeys() : new String[0]);
        collectAllowedKeysInternal(targetScope, compScope, isRootLevel, key, presence, sink);
    }

    private void collectAllowedKeysInternal(
            PropertyScope targetScope,
            PropertyScope compScope,
            boolean isRootLevel,
            String componentKey,
            String[] presenceKeys,
            Set<String> sink
    ) {
        if (compScope == targetScope) {
            sink.add(componentKey);
        }
        if (!isRootLevel) {
            return;
        }
        for (PropertyBinding binding : this.propertyBindings) {
            if (binding.annotation().scope() == targetScope) {
                sink.add(binding.primaryKey());
            }
        }
        for (ComponentFieldBinding nested : this.nestedComponentBindings) {
            nested.componentSchema().collectAllowedFieldComponentKeys(targetScope, nested.annotation(), sink);
        }
        if (compScope == targetScope) {
            for (String extraKey : presenceKeys) {
                if (extraKey != null && !extraKey.isBlank()) {
                    sink.add(extraKey.trim());
                }
            }
        }
    }

    private void validateComponentBlockKeys(JsonObject blockRoot, @Nullable JsonObject nestedSetup) {
        Set<String> allowedRoot = new LinkedHashSet<>();
        Set<String> allowedSetup = new LinkedHashSet<>();

        for (PropertyBinding binding : this.propertyBindings) {
            if (binding.annotation().scope() == PropertyScope.SETUP_ONLY) {
                allowedSetup.add(binding.primaryKey());
            } else {
                allowedRoot.add(binding.primaryKey());
            }
        }
        for (ComponentFieldBinding nested : this.nestedComponentBindings) {
            nested.componentSchema().collectAllowedFieldComponentKeys(PropertyScope.SETUP_ONLY, nested.annotation(), allowedSetup);
            nested.componentSchema().collectAllowedFieldComponentKeys(PropertyScope.ROOT_ONLY, nested.annotation(), allowedRoot);
        }
        if (!allowedSetup.isEmpty()) {
            allowedRoot.add("setup");
        }

        for (String key : blockRoot.keySet()) {
            if (!allowedRoot.contains(key)) {
                if (allowedSetup.contains(key)) {
                    throw new IllegalArgumentException(
                            "Property '" + key + "' in component '" + this.primaryKey
                                    + "' must be declared inside its 'setup { ... }' block, not at block root."
                    );
                }
                throw new IllegalArgumentException(
                        "Unknown property or block '" + key + "' in component '" + this.primaryKey + "'."
                );
            }
        }

        if (nestedSetup != null) {
            for (String key : nestedSetup.keySet()) {
                if (!allowedSetup.contains(key)) {
                    if (allowedRoot.contains(key)) {
                        throw new IllegalArgumentException(
                                "Property '" + key + "' in component '" + this.primaryKey
                                        + "' must be declared at the component root, not inside 'setup { ... }'."
                        );
                    }
                    throw new IllegalArgumentException(
                            "Unknown property '" + key + "' inside '" + this.primaryKey + ".setup'."
                    );
                }
            }
        }
    }

    private boolean hasAnyDeclaredKey(
            @Nullable JsonObject setupObj,
            @Nullable JsonObject rootJson,
            PropertyScope componentScope
    ) {
        for (PropertyBinding binding : this.propertyBindings) {
            PropertyScope effectiveScope = binding.annotation().scope();
            if (HnsPropertyBinder.findElement(binding.primaryKey(), effectiveScope, setupObj, rootJson) != null) {
                return true;
            }
        }
        for (ComponentFieldBinding nested : this.nestedComponentBindings) {
            if (HnsPropertyBinder.findElement(nested.primaryKey(), nested.annotation().scope(), setupObj, rootJson) != null) {
                return true;
            }
        }
        if (this.classAnnotation != null) {
            for (String extraKey : this.classAnnotation.presenceKeys()) {
                if (extraKey == null || extraKey.isBlank()) {
                    continue;
                }
                if (HnsPropertyBinder.findElement(extraKey.trim(), componentScope, setupObj, rootJson) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean canSelfFilterRootPresence() {
        return this.propertyBindings.isEmpty()
                && this.nestedComponentBindings.isEmpty()
                && (this.classAnnotation == null || this.classAnnotation.presenceKeys().length == 0)
                && !this.postLoadMethods.isEmpty()
                && ScriptComponent.class.isAssignableFrom(this.componentClass);
    }

    private C instantiateDefault(String ownerName) {
        if (this.noArgConstructor == null) {
            throw new IllegalStateException("No accessible no-arg constructor on component " + ownerName);
        }
        try {
            return this.noArgConstructor.newInstance();
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
            Throwable cause = e instanceof InvocationTargetException ite && ite.getCause() != null ? ite.getCause() : e;
            throw new IllegalStateException("Failed to instantiate component " + ownerName + ": " + cause.getMessage(), cause);
        }
    }

    @SuppressWarnings("unchecked")
    private C invokeFactory(JsonElement element, String ownerName) {
        if (this.factoryMethod == null) {
            throw new IllegalStateException("No factory method on component " + ownerName);
        }
        try {
            return (C) this.factoryMethod.invoke(null, element);
        } catch (IllegalAccessException | InvocationTargetException e) {
            Throwable cause = e instanceof InvocationTargetException ite && ite.getCause() != null ? ite.getCause() : e;
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            throw new IllegalStateException("Failed invoking factory on component " + ownerName + ": " + cause.getMessage(), cause);
        }
    }

    private static boolean hasRawElementPostLoad(List<Method> postLoadMethods) {
        for (Method m : postLoadMethods) {
            for (Class<?> pt : m.getParameterTypes()) {
                if (pt == JsonElement.class) {
                    return true;
                }
            }
        }
        return false;
    }

    @Nullable
    private static <C> Constructor<C> resolveNoArgConstructor(Class<C> clazz) {
        try {
            Constructor<C> ctor = clazz.getDeclaredConstructor();
            ctor.setAccessible(true);
            return ctor;
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    @Nullable
    private static Method resolveFactoryMethod(Class<?> clazz) {
        for (String methodName : List.of("fromJson", "fromRootJson")) {
            for (Class<?> paramType : List.of(JsonObject.class, JsonElement.class)) {
                try {
                    Method m = clazz.getDeclaredMethod(methodName, paramType);
                    if (Modifier.isStatic(m.getModifiers()) && clazz.isAssignableFrom(m.getReturnType())) {
                        m.setAccessible(true);
                        return m;
                    }
                } catch (NoSuchMethodException ignored) {
                }
            }
        }
        return null;
    }
}
