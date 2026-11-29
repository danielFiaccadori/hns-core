package net.dndats.hnscript.scripting.execution;

import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.api.annotations.HnsAction;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.dndats.hnscript.network.C2S_PacketPlaySound;
import net.dndats.hnscript.network.S2C_PacketPlaySound;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.events.ActionAudience;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Centralized sound playback manager for HnScript.
 * <p>
 * Unifies declarative sound blocks ({@code swing}, {@code impact}, {@code attack_sound}, etc.) and
 * procedural {@code playSound} script actions through one shared pipeline supporting canonical IDs,
 * script-relative {@code .ogg} files, and inline Base64 Ogg Vorbis payloads.
 */
public final class HnsSoundManager {

    private HnsSoundManager() {
    }

    /**
     * Built-in HnScript {@code playSound} action routing through the unified sound channel.
     */
    @HnsAction(value = "playSound", supportsAudience = true, visualSafe = true)
    public static void playSoundAction(
            HnsActionContext context,
            ActionParams params,
            @HnsParam("sound") @Nullable String soundInput,
            @HnsParam(value = "pitch", defaultDouble = 1.0) float pitch,
            @HnsParam(value = "volume", defaultDouble = 1.0) float volume
    ) {
        if (context == null || soundInput == null || soundInput.isBlank()) {
            return;
        }
        Entity anchor = resolveAnchorEntity(context, params);
        if (anchor == null) {
            return;
        }
        ActionAudience audience = resolveAudience(params);
        ResourceLocation scriptSource = HnsSoundHelper.currentScriptSource();
        if (audience == ActionAudience.SELF) {
            ServerPlayer recipient = resolveSelfRecipient(context, anchor);
            playSound(anchor, recipient, soundInput, scriptSource, volume, pitch, true);
        } else {
            playSound(anchor, null, soundInput, scriptSource, volume, pitch, false);
        }
    }

    /**
     * Plays a sound anchored at {@code anchor} through the unified HnScript sound channel.
     */
    public static void playSound(
            @Nullable Entity anchor,
            @Nullable String soundInput,
            float volume,
            float pitch,
            boolean localOnly
    ) {
        playSound(anchor, null, soundInput, null, volume, pitch, localOnly);
    }

    /**
     * Plays a sound anchored at {@code anchor}, resolving any script-relative {@code .ogg} or Base64 payload
     * using {@code scriptSourceContext} when provided.
     */
    public static void playSound(
            @Nullable Entity anchor,
            @Nullable ServerPlayer selfRecipient,
            @Nullable String soundInput,
            @Nullable ResourceLocation scriptSourceContext,
            float volume,
            float pitch,
            boolean localOnly
    ) {
        if (anchor == null || anchor.level() == null || soundInput == null || soundInput.isBlank()) {
            return;
        }
        ResourceLocation soundLoc = HnsSoundHelper.resolveAndRegisterSound(soundInput, scriptSourceContext, null);
        if (soundLoc == null) {
            return;
        }

        float safeVolume = Mth.clamp(volume, 0.0f, 4.0f);
        float safePitch = Mth.clamp(pitch, 0.0f, 4.0f);
        SoundEvent soundEvent = SoundEvent.createVariableRangeEvent(soundLoc);

        if (anchor.level().isClientSide()) {
            anchor.level().playLocalSound(
                    anchor.getX(), anchor.getY(), anchor.getZ(),
                    soundEvent,
                    SoundSource.PLAYERS,
                    safeVolume,
                    safePitch,
                    false
            );
            if (!localOnly) {
                PacketDistributor.sendToServer(new C2S_PacketPlaySound(soundLoc.toString(), safeVolume, safePitch));
            }
            return;
        }

        if (localOnly) {
            ServerPlayer targetPlayer = selfRecipient != null
                    ? selfRecipient
                    : (anchor instanceof ServerPlayer sp ? sp : null);
            if (targetPlayer != null) {
                PacketDistributor.sendToPlayer(
                        targetPlayer,
                        new S2C_PacketPlaySound(anchor.getId(), soundLoc.toString(), safeVolume, safePitch)
                );
            }
        } else {
            anchor.level().playSound(
                    null,
                    anchor.getX(), anchor.getY(), anchor.getZ(),
                    soundEvent,
                    SoundSource.PLAYERS,
                    safeVolume,
                    safePitch
            );
        }
    }

    /**
     * Plays a sound at an explicit world coordinate on the server side (used e.g. for block/ground impacts).
     */
    public static void playSoundAt(
            @Nullable Entity sourceEntity,
            double x,
            double y,
            double z,
            @Nullable String soundInput,
            float volume,
            float pitch
    ) {
        if (sourceEntity == null || sourceEntity.level() == null || soundInput == null || soundInput.isBlank()) {
            return;
        }
        ResourceLocation soundLoc = HnsSoundHelper.resolveAndRegisterSound(soundInput, null, null);
        if (soundLoc == null) {
            return;
        }
        float safeVolume = Mth.clamp(volume, 0.0f, 4.0f);
        float safePitch = Mth.clamp(pitch, 0.0f, 4.0f);
        SoundEvent soundEvent = SoundEvent.createVariableRangeEvent(soundLoc);

        if (sourceEntity.level().isClientSide()) {
            sourceEntity.level().playLocalSound(x, y, z, soundEvent, SoundSource.PLAYERS, safeVolume, safePitch, false);
        } else {
            sourceEntity.level().playSound(null, x, y, z, soundEvent, SoundSource.PLAYERS, safeVolume, safePitch);
        }
    }

    @Nullable
    private static Entity resolveAnchorEntity(HnsActionContext context, @Nullable ActionParams params) {
        if (params != null && params.has("_anchorEntityId") && context.level() != null) {
            Entity resolved = context.level().getEntity(params.getInt("_anchorEntityId", -1));
            if (resolved != null) {
                return resolved;
            }
        }
        if (context.subject() != null) {
            return context.subject();
        }
        return context.player() != null ? context.player() : context.target();
    }

    @Nullable
    private static ServerPlayer resolveSelfRecipient(HnsActionContext context, Entity anchor) {
        if (context.player() instanceof ServerPlayer sp) {
            return sp;
        }
        return anchor instanceof ServerPlayer sp ? sp : null;
    }

    private static ActionAudience resolveAudience(@Nullable ActionParams params) {
        if (params == null || !params.has("audience")) {
            return ActionAudience.ALL;
        }
        return ActionAudience.fromString(params.getString("audience", ActionAudience.ALL.id()));
    }
}
