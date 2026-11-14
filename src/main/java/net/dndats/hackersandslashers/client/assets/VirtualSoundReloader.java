package net.dndats.hackersandslashers.client.assets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Lightweight client helper that refreshes Minecraft's SoundManager registry and sound cache
 * with dynamically synchronized datapack sounds without triggering a full resource pack reload.
 */
public final class VirtualSoundReloader {

    private static Method prepareMethod;
    private static Method applyMethod;

    private VirtualSoundReloader() {
    }

    /**
     * Schedules an incremental SoundManager refresh on the main client thread so newly
     * synchronized sounds from AssetCache become immediately playable via SoundEvent lookups.
     */
    public static void refreshSounds() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return;
        }

        minecraft.execute(() -> {
            try {
                SoundManager soundManager = minecraft.getSoundManager();
                ResourceManager baseManager = minecraft.getResourceManager();
                if (soundManager == null || baseManager == null) {
                    return;
                }

                ResourceManager compositeManager = new CompositeSoundResourceManager(baseManager, createVirtualPack());
                resolveSoundManagerMethods();

                Object preparations = prepareMethod.invoke(soundManager, compositeManager, InactiveProfiler.INSTANCE);
                applyMethod.invoke(soundManager, preparations, compositeManager, InactiveProfiler.INSTANCE);
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Failed to refresh SoundManager with dynamic datapack sounds", e);
            }
        });
    }

    private static VirtualPackResources createVirtualPack() {
        PackLocationInfo info = new PackLocationInfo(
                VirtualPackResources.PACK_ID,
                Component.literal("HnS Virtual Assets"),
                PackSource.BUILT_IN,
                Optional.empty()
        );
        return new VirtualPackResources(info);
    }

    private static void resolveSoundManagerMethods() throws NoSuchMethodException {
        if (prepareMethod == null) {
            prepareMethod = SoundManager.class.getDeclaredMethod("prepare", ResourceManager.class, ProfilerFiller.class);
            prepareMethod.setAccessible(true);
        }
        if (applyMethod == null) {
            for (Method method : SoundManager.class.getDeclaredMethods()) {
                if ("apply".equals(method.getName()) && method.getParameterCount() == 3) {
                    Class<?> firstParam = method.getParameterTypes()[0];
                    if (!Object.class.equals(firstParam)) {
                        applyMethod = method;
                        applyMethod.setAccessible(true);
                        break;
                    }
                }
            }
            if (applyMethod == null) {
                throw new NoSuchMethodException("SoundManager.apply(Preparations, ResourceManager, ProfilerFiller)");
            }
        }
    }

    /**
     * Delegating ResourceManager that overlays VirtualPackResources onto the active client
     * ResourceManager so newly introduced datapack namespaces are visible to SoundManager.
     */
    private static class CompositeSoundResourceManager implements ResourceManager {

        private final ResourceManager delegate;
        private final VirtualPackResources virtualPack;

        private CompositeSoundResourceManager(ResourceManager delegate, VirtualPackResources virtualPack) {
            this.delegate = delegate;
            this.virtualPack = virtualPack;
        }

        @Override
        public @NotNull Set<String> getNamespaces() {
            Set<String> merged = new HashSet<>(this.delegate.getNamespaces());
            merged.addAll(this.virtualPack.getNamespaces(PackType.CLIENT_RESOURCES));
            return merged;
        }

        @Override
        public @NotNull Optional<Resource> getResource(@NotNull ResourceLocation location) {
            IoSupplier<InputStream> virtualSupplier = this.virtualPack.getResource(PackType.CLIENT_RESOURCES, location);
            if (virtualSupplier != null) {
                return Optional.of(new Resource(this.virtualPack, virtualSupplier));
            }
            return this.delegate.getResource(location);
        }

        @Override
        public @NotNull List<Resource> getResourceStack(@NotNull ResourceLocation location) {
            List<Resource> stack = new ArrayList<>(this.delegate.getResourceStack(location));
            IoSupplier<InputStream> virtualSupplier = this.virtualPack.getResource(PackType.CLIENT_RESOURCES, location);
            if (virtualSupplier != null) {
                boolean alreadyVirtual = stack.stream()
                        .anyMatch(r -> VirtualPackResources.PACK_ID.equals(r.sourcePackId()));
                if (!alreadyVirtual) {
                    stack.add(new Resource(this.virtualPack, virtualSupplier));
                }
            }
            return stack;
        }

        @Override
        public @NotNull Map<ResourceLocation, Resource> listResources(@NotNull String path,
                                                                      @NotNull Predicate<ResourceLocation> filter) {
            Map<ResourceLocation, Resource> merged = new TreeMap<>(this.delegate.listResources(path, filter));
            for (String namespace : this.virtualPack.getNamespaces(PackType.CLIENT_RESOURCES)) {
                this.virtualPack.listResources(PackType.CLIENT_RESOURCES, namespace, path, (loc, supplier) -> {
                    if (filter.test(loc)) {
                        merged.put(loc, new Resource(this.virtualPack, supplier));
                    }
                });
            }
            return merged;
        }

        @Override
        public @NotNull Map<ResourceLocation, List<Resource>> listResourceStacks(@NotNull String path,
                                                                                 @NotNull Predicate<ResourceLocation> filter) {
            Map<ResourceLocation, List<Resource>> merged = new TreeMap<>();
            for (Map.Entry<ResourceLocation, List<Resource>> entry : this.delegate.listResourceStacks(path, filter).entrySet()) {
                merged.put(entry.getKey(), new ArrayList<>(entry.getValue()));
            }
            for (String namespace : this.virtualPack.getNamespaces(PackType.CLIENT_RESOURCES)) {
                this.virtualPack.listResources(PackType.CLIENT_RESOURCES, namespace, path, (loc, supplier) -> {
                    if (filter.test(loc)) {
                        List<Resource> list = merged.computeIfAbsent(loc, k -> new ArrayList<>());
                        boolean alreadyVirtual = list.stream()
                                .anyMatch(r -> VirtualPackResources.PACK_ID.equals(r.sourcePackId()));
                        if (!alreadyVirtual) {
                            list.add(new Resource(this.virtualPack, supplier));
                        }
                    }
                });
            }
            return merged;
        }

        @Override
        public @NotNull Stream<PackResources> listPacks() {
            return Stream.concat(this.delegate.listPacks(), Stream.of(this.virtualPack));
        }
    }
}

