package net.dndats.hnscript.utils.helper;

import net.dndats.hnscript.api.annotations.HnsAction;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsEvent;
import net.dndats.hnscript.api.annotations.HnsLibrary;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsResource;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.language.ModFileScanData;
import org.objectweb.asm.Type;

import java.lang.annotation.ElementType;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Stateless NeoForge annotation scan helper discovering classes bearing {@link HnsLibrary},
 * {@link HnsAction}, {@link HnsResource}, {@link HnsObject}, or {@link HnsComponent} annotations across all loaded mods.
 */
public final class HnsAnnotationDiscoveryHelper {

    private static final Type LIBRARY_TYPE = Type.getType(HnsLibrary.class);
    private static final Type ACTION_TYPE = Type.getType(HnsAction.class);
    private static final Type RESOURCE_TYPE = Type.getType(HnsResource.class);
    private static final Type EVENT_TYPE = Type.getType(HnsEvent.class);
    private static final Type OBJECT_TYPE = Type.getType(HnsObject.class);
    private static final Type COMPONENT_TYPE = Type.getType(HnsComponent.class);

    public record DiscoveryResult(
            Set<String> libraryClasses,
            Set<String> actionClasses,
            Set<String> resourceClasses,
            Set<String> eventClasses,
            Set<String> objectClasses,
            Set<String> componentClasses,
            Map<String, String> libraryModIds
    ) {
        public DiscoveryResult(
                Set<String> libraryClasses,
                Set<String> actionClasses,
                Set<String> resourceClasses,
                Set<String> objectClasses,
                Set<String> componentClasses,
                Map<String, String> libraryModIds
        ) {
            this(
                    libraryClasses,
                    actionClasses,
                    resourceClasses,
                    Collections.emptySet(),
                    objectClasses,
                    componentClasses,
                    libraryModIds
            );
        }

        public DiscoveryResult(
                Set<String> libraryClasses,
                Set<String> actionClasses,
                Set<String> resourceClasses,
                Map<String, String> libraryModIds
        ) {
            this(
                    libraryClasses,
                    actionClasses,
                    resourceClasses,
                    Collections.emptySet(),
                    Collections.emptySet(),
                    Collections.emptySet(),
                    libraryModIds
            );
        }

        public DiscoveryResult(Set<String> libraryClasses, Set<String> actionClasses, Set<String> resourceClasses) {
            this(libraryClasses, actionClasses, resourceClasses, Collections.emptyMap());
        }
    }

    private HnsAnnotationDiscoveryHelper() {
    }

    /**
     * Checks whether an optional {@code requiredMod} condition is satisfied.
     *
     * @param requiredMod Mod ID requirement (empty/blank means always satisfied).
     * @return {@code true} if no mod is required or if the required mod is currently loaded.
     */
    public static boolean isModRequirementMet(String requiredMod) {
        if (requiredMod == null || requiredMod.isBlank()) {
            return true;
        }
        try {
            ModList modList = ModList.get();
            return modList != null && modList.isLoaded(requiredMod.trim());
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Scans NeoForge {@link ModList#getAllScanData()} for classes carrying HnScript registration annotations.
     * Returns empty sets safely when running outside a full NeoForge mod-loading lifecycle (e.g. unit tests).
     *
     * @return Discovered class names grouped by annotation category.
     */
    public static DiscoveryResult discoverAnnotatedClasses() {
        Set<String> libraries = new LinkedHashSet<>();
        Set<String> actions = new LinkedHashSet<>();
        Set<String> resources = new LinkedHashSet<>();
        Set<String> events = new LinkedHashSet<>();
        Set<String> objects = new LinkedHashSet<>();
        Set<String> components = new LinkedHashSet<>();
        Map<String, String> libraryModIds = new LinkedHashMap<>();

        ModList modList;
        try {
            modList = ModList.get();
        } catch (Throwable ignored) {
            return new DiscoveryResult(libraries, actions, resources, events, objects, components, libraryModIds);
        }
        if (modList == null) {
            return new DiscoveryResult(libraries, actions, resources, events, objects, components, libraryModIds);
        }

        Map<ModFileScanData, String> scanDataToModId = mapScanDataToModId(modList);

        for (ModFileScanData scanData : modList.getAllScanData()) {
            if (scanData == null) {
                continue;
            }
            String owningModId = scanDataToModId.get(scanData);
            for (ModFileScanData.AnnotationData annotation : scanData.getAnnotations()) {
                Type annotationType = annotation.annotationType();
                String className = annotation.clazz().getClassName();
                if (LIBRARY_TYPE.equals(annotationType)) {
                    libraries.add(className);
                    if (owningModId != null && !owningModId.isBlank()) {
                        libraryModIds.put(className, owningModId);
                    }
                } else if (ACTION_TYPE.equals(annotationType)) {
                    actions.add(className);
                } else if (RESOURCE_TYPE.equals(annotationType)) {
                    resources.add(className);
                } else if (EVENT_TYPE.equals(annotationType) && annotation.targetType() == ElementType.TYPE) {
                    events.add(className);
                } else if (OBJECT_TYPE.equals(annotationType) && annotation.targetType() == ElementType.TYPE) {
                    objects.add(className);
                } else if (COMPONENT_TYPE.equals(annotationType) && annotation.targetType() == ElementType.TYPE) {
                    components.add(className);
                }
            }
        }

        return new DiscoveryResult(libraries, actions, resources, events, objects, components, libraryModIds);
    }

    private static Map<ModFileScanData, String> mapScanDataToModId(ModList modList) {
        Map<ModFileScanData, String> result = new IdentityHashMap<>();
        try {
            for (IModFileInfo fileInfo : modList.getModFiles()) {
                if (fileInfo == null || fileInfo.getFile() == null) {
                    continue;
                }
                ModFileScanData scanData = fileInfo.getFile().getScanResult();
                List<IModInfo> mods = fileInfo.getMods();
                if (scanData != null && mods != null && !mods.isEmpty()) {
                    String modId = mods.get(0).getModId();
                    if (modId != null && !modId.isBlank()) {
                        result.put(scanData, modId);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return result;
    }
}
