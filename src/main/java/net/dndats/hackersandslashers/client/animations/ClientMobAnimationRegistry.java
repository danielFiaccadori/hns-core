package net.dndats.hackersandslashers.client.animations;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.jetbrains.annotations.NotNull;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

public class ClientMobAnimationRegistry implements ResourceManagerReloadListener {

    public static final ClientMobAnimationRegistry INSTANCE = new ClientMobAnimationRegistry();

    // Map global de nome_da_animacao -> AnimationDefinition
    private final Map<String, AnimationDefinition> parsedAnimations = new HashMap<>();
    
    // Fallback (para mods/mobs antigos se precisarem, mas agora tudo pode ser pelo nome da animacao)
    private final Map<ResourceLocation, MobAnimationConfig> configs = new HashMap<>();

    public ClientMobAnimationRegistry() {}

    public MobAnimationConfig getConfig(ResourceLocation entityId) {
        return configs.get(entityId);
    }

    public AnimationDefinition getAnimation(String animationName) {
        if (animationName == null) return null;
        // Permite "hackersandslashers:mob_animations/zombie_attack1" ou apenas "zombie_attack1"
        String cleanName = animationName.replace("hackersandslashers:", "").replace("mob_animations/", "");
        return parsedAnimations.get(cleanName);
    }
    
    // Método de fallback pra caso a pessoa passe o ResourceLocation do arquivo inteiro (que pega a primeira)
    public AnimationDefinition getFirstAnimation(ResourceLocation fileLoc) {
        return getAnimation(fileLoc.getPath().replace("mob_animations/", ""));
    }

    @Override
    public void onResourceManagerReload(@NotNull ResourceManager resourceManager) {
        this.configs.clear();
        this.parsedAnimations.clear();

        // 1. Carregar as animações de mob_animations/
        Map<ResourceLocation, net.minecraft.server.packs.resources.Resource> resources = resourceManager.listResources("mob_animations", path -> path.getPath().endsWith(".json"));

        for (Map.Entry<ResourceLocation, net.minecraft.server.packs.resources.Resource> entry : resources.entrySet()) {
            ResourceLocation fileLoc = entry.getKey();
            try (InputStream is = entry.getValue().open()) {
                Map<String, AnimationDefinition> anims = VanillaAnimationParser.parse(new InputStreamReader(is));
                if (anims != null) {
                    for (Map.Entry<String, AnimationDefinition> animEntry : anims.entrySet()) {
                        // Salva o nome da animação (ex: "zombie_attack1")
                        parsedAnimations.put(animEntry.getKey(), animEntry.getValue());
                    }
                }
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Failed to parse mob animation file: " + fileLoc, e);
            }
        }

        HackersAndSlashers.LOGGER.info("Loaded {} mob animations.", this.parsedAnimations.size());
        
        // 2. Carregar configs de moves/mobs se ainda existirem (fallback)
        Map<ResourceLocation, net.minecraft.server.packs.resources.Resource> configResources = resourceManager.listResources("moves/mobs", path -> path.getPath().endsWith(".json"));
        for (Map.Entry<ResourceLocation, net.minecraft.server.packs.resources.Resource> entry : configResources.entrySet()) {
             try (InputStream is = entry.getValue().open()) {
                 com.google.gson.JsonObject json = com.google.gson.JsonParser.parseReader(new InputStreamReader(is)).getAsJsonObject();
                 MobAnimationConfig config = MobAnimationConfig.fromJson(json);
                 configs.put(entry.getKey(), config);
             } catch (Exception e) {
                 // Ignore
             }
        }
    }
}
