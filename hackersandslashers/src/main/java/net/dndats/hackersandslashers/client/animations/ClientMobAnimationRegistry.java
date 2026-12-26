package net.dndats.hackersandslashers.client.animations;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.jetbrains.annotations.NotNull;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

public class ClientMobAnimationRegistry implements ResourceManagerReloadListener {

    public static final ClientMobAnimationRegistry INSTANCE = new ClientMobAnimationRegistry();

    private final Map<String, AnimationDefinition> parsedAnimations = new HashMap<>();

    public ClientMobAnimationRegistry() {}

    public AnimationDefinition getAnimation(String animationName) {
        if (animationName == null) return null;
        String cleanName = animationName.replace("hackersandslashers:", "").replace("mob_animations/", "");
        return parsedAnimations.get(cleanName);
    }

    @Override
    public void onResourceManagerReload(@NotNull ResourceManager resourceManager) {
        this.parsedAnimations.clear();

        Map<ResourceLocation, Resource> resources = resourceManager.listResources("mob_animations", path -> path.getPath().endsWith(".json"));

        for (Map.Entry<ResourceLocation, Resource> entry : resources.entrySet()) {
            ResourceLocation fileLoc = entry.getKey();
            try (InputStream is = entry.getValue().open()) {
                Map<String, AnimationDefinition> anims = VanillaAnimationParser.parse(new InputStreamReader(is));
                if (anims != null) {
                    for (Map.Entry<String, AnimationDefinition> animEntry : anims.entrySet()) {
                        parsedAnimations.put(animEntry.getKey(), animEntry.getValue());
                    }
                }
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Failed to parse mob animation file: " + fileLoc, e);
            }
        }

        HackersAndSlashers.LOGGER.info("Loaded {} mob animations.", this.parsedAnimations.size());
    }
}
