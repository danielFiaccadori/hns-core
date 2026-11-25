package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import net.neoforged.neoforge.network.PacketDistributor;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketPlayAnimationSound;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;


/**
 * A reusable modifier that reads sound events from an animation's timeline
 * (parsed by AnimationTimelineCache) and sends them to the server via packet.
 * Attach this to any PlayerAnimationController to enable animation-driven sounds.
 */
public class AnimationSoundModifier extends AbstractModifier {

    private final Supplier<ResourceLocation> currentAnimSupplier;
    private final Supplier<Float> speedSupplier;

    private ResourceLocation trackedAnim = null;
    private float elapsedTime = 0f;
    private final Set<String> firedSounds = new HashSet<>();
    private int lastTickCount = -1;

    /**
     * @param currentAnimSupplier supplies the currently playing animation ResourceLocation
     * @param speedSupplier       supplies the current playback speed (e.g. from DynamicAttackSpeedModifier)
     */
    public AnimationSoundModifier(Supplier<ResourceLocation> currentAnimSupplier, Supplier<Float> speedSupplier) {
        this.currentAnimSupplier = currentAnimSupplier;
        this.speedSupplier = speedSupplier;
    }

    @Override
    public void setupAnim(AnimationData state) {
        super.setupAnim(state);

        var controller = this.getController();
        if (controller == null) return;
        if (!controller.isActive()) return;

        // Only tick once per game tick (not per frame)
        if (controller instanceof PlayerAnimationController pac) {
            var player = pac.getPlayer();
            if (player == null) return;
            if (player.tickCount == lastTickCount) return;
            lastTickCount = player.tickCount;
        }

        ResourceLocation currentAnim = currentAnimSupplier.get();
        if (currentAnim == null || currentAnim.getPath().equals("idle")) {
            reset();
            return;
        }

        // Detect animation change — reset tracking
        if (!currentAnim.equals(trackedAnim)) {
            trackedAnim = currentAnim;
            elapsedTime = 0f;
            firedSounds.clear();
        }

        float speed = speedSupplier.get();
        elapsedTime += (0.05f * speed); // 1 tick = 0.05s

        String animId = currentAnim.getPath();
        TreeMap<Float, String> timeline = AnimationTimelineCache.getTimeline(animId);
        if (timeline == null || timeline.isEmpty()) return;

        for (var entry : timeline.entrySet()) {
            String value = entry.getValue();
            // Only process sound events (those containing ":" which indicates a ResourceLocation)
            if (!value.contains(":")) continue;

            if (elapsedTime >= entry.getKey() && !firedSounds.contains(value)) {
                firedSounds.add(value);
                
                if (currentAnim.getPath().endsWith("_fp")) {
                    LocalPlayer clientPlayer = Minecraft.getInstance().player;
                    if (clientPlayer != null) {
                        try {
                            ResourceLocation loc = ResourceLocation.parse(value);
                            SoundEvent soundEvent = BuiltInRegistries.SOUND_EVENT.get(loc);
                            if (soundEvent != null) {
                                clientPlayer.playSound(soundEvent, 1.0f, 1.0f);
                            }
                        } catch (Exception e) {
                            // Ignorar caso falhe
                        }
                    }
                } else {
                    PacketDistributor.sendToServer(
                            new C2S_PacketPlayAnimationSound(value)
                    );
                }
            }
        }
    }

    @Override
    public @NotNull PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        return super.get3DTransform(bone);
    }

    private void reset() {
        trackedAnim = null;
        elapsedTime = 0f;
        firedSounds.clear();
    }
}
