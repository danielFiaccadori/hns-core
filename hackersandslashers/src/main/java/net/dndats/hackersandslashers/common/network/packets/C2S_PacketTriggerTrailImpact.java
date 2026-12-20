package net.dndats.hackersandslashers.common.network.packets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatEventDispatcher;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.utils.helper.HnsParserHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Client-to-server packet reporting a discrete weapon blade terrain impact so the server can
 * dispatch {@code onImpact} ({@code impactType = "terrain"}) across active scripts and broadcast
 * {@code audience = "all"} visual actions.
 */
public record C2S_PacketTriggerTrailImpact(
        double hitX,
        double hitY,
        double hitZ,
        double tipX,
        double tipY,
        double tipZ,
        double baseX,
        double baseY,
        double baseZ,
        double moveDirX,
        double moveDirY,
        double moveDirZ,
        double normalX,
        double normalY,
        double normalZ,
        HitType hitType,
        double dropHeight,
        boolean isJumpAttack,
        boolean isLeftHand,
        @Nullable ResourceLocation trailId,
        @Nullable String trailParamsJson,
        double capsuleRadius
) implements CustomPacketPayload {

    public C2S_PacketTriggerTrailImpact(
            double hitX,
            double hitY,
            double hitZ,
            double tipX,
            double tipY,
            double tipZ,
            double baseX,
            double baseY,
            double baseZ,
            double moveDirX,
            double moveDirY,
            double moveDirZ,
            double normalX,
            double normalY,
            double normalZ,
            HitType hitType,
            double dropHeight,
            boolean isJumpAttack,
            boolean isLeftHand,
            @Nullable ResourceLocation trailId
    ) {
        this(
                hitX, hitY, hitZ,
                tipX, tipY, tipZ,
                baseX, baseY, baseZ,
                moveDirX, moveDirY, moveDirZ,
                normalX, normalY, normalZ,
                hitType, dropHeight, isJumpAttack, isLeftHand, trailId, null, 0.35
        );
    }

    public C2S_PacketTriggerTrailImpact(
            double hitX,
            double hitY,
            double hitZ,
            double tipX,
            double tipY,
            double tipZ,
            double baseX,
            double baseY,
            double baseZ,
            double moveDirX,
            double moveDirY,
            double moveDirZ,
            double normalX,
            double normalY,
            double normalZ,
            HitType hitType,
            double dropHeight,
            boolean isJumpAttack,
            boolean isLeftHand,
            @Nullable ResourceLocation trailId,
            @Nullable String trailParamsJson
    ) {
        this(
                hitX, hitY, hitZ,
                tipX, tipY, tipZ,
                baseX, baseY, baseZ,
                moveDirX, moveDirY, moveDirZ,
                normalX, normalY, normalZ,
                hitType, dropHeight, isJumpAttack, isLeftHand, trailId, trailParamsJson, 0.35
        );
    }

    public static final Type<C2S_PacketTriggerTrailImpact> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "trigger_trail_impact"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketTriggerTrailImpact> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeDouble(msg.hitX);
                        buf.writeDouble(msg.hitY);
                        buf.writeDouble(msg.hitZ);
                        buf.writeDouble(msg.tipX);
                        buf.writeDouble(msg.tipY);
                        buf.writeDouble(msg.tipZ);
                        buf.writeDouble(msg.baseX);
                        buf.writeDouble(msg.baseY);
                        buf.writeDouble(msg.baseZ);
                        buf.writeDouble(msg.moveDirX);
                        buf.writeDouble(msg.moveDirY);
                        buf.writeDouble(msg.moveDirZ);
                        buf.writeDouble(msg.normalX);
                        buf.writeDouble(msg.normalY);
                        buf.writeDouble(msg.normalZ);
                        buf.writeUtf(msg.hitType != null ? msg.hitType.name() : HitType.NONE.name());
                        buf.writeDouble(msg.dropHeight);
                        buf.writeBoolean(msg.isJumpAttack);
                        buf.writeBoolean(msg.isLeftHand);
                        buf.writeBoolean(msg.trailId != null);
                        if (msg.trailId != null) {
                            buf.writeResourceLocation(msg.trailId);
                        }
                        boolean hasParams = msg.trailParamsJson != null && !msg.trailParamsJson.isBlank();
                        buf.writeBoolean(hasParams);
                        if (hasParams) {
                            buf.writeUtf(msg.trailParamsJson);
                        }
                        buf.writeDouble(msg.capsuleRadius);
                    },
                    (buf) -> {
                        double hitX = buf.readDouble();
                        double hitY = buf.readDouble();
                        double hitZ = buf.readDouble();
                        double tipX = buf.readDouble();
                        double tipY = buf.readDouble();
                        double tipZ = buf.readDouble();
                        double baseX = buf.readDouble();
                        double baseY = buf.readDouble();
                        double baseZ = buf.readDouble();
                        double moveDirX = buf.readDouble();
                        double moveDirY = buf.readDouble();
                        double moveDirZ = buf.readDouble();
                        double normalX = buf.readDouble();
                        double normalY = buf.readDouble();
                        double normalZ = buf.readDouble();
                        HitType hitType = HitType.fromString(buf.readUtf());
                        double dropHeight = buf.readDouble();
                        boolean isJumpAttack = buf.readBoolean();
                        boolean isLeftHand = buf.readBoolean();
                        ResourceLocation trailId = buf.readBoolean() ? buf.readResourceLocation() : null;
                        String trailParamsJson = buf.readBoolean() ? buf.readUtf() : null;
                        double capsuleRadius = buf.readDouble();
                        return new C2S_PacketTriggerTrailImpact(
                                hitX, hitY, hitZ,
                                tipX, tipY, tipZ,
                                baseX, baseY, baseZ,
                                moveDirX, moveDirY, moveDirZ,
                                normalX, normalY, normalZ,
                                hitType, dropHeight, isJumpAttack, isLeftHand, trailId, trailParamsJson, capsuleRadius
                        );
                    }
            );

    public static void handleData(final C2S_PacketTriggerTrailImpact message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (player.distanceToSqr(message.hitX(), message.hitY(), message.hitZ()) > 100.0) {
                return;
            }

            boolean isMainHand = (player.getMainArm() == HumanoidArm.LEFT) == message.isLeftHand();
            ItemStack weapon = SynergyHelper.getWeaponForHand(player, !isMainHand);
            WeaponComboStep step = PlayerHelper.lastComboStep(player);
            String attackTag = step != null && step.tag != null ? step.tag : "";

            Map<String, Object> params = new HashMap<>();
            params.put("impactType", "terrain");
            params.put("hitPos", List.of(message.hitX(), message.hitY(), message.hitZ()));
            params.put("tipPos", List.of(message.tipX(), message.tipY(), message.tipZ()));
            params.put("basePos", List.of(message.baseX(), message.baseY(), message.baseZ()));
            params.put("moveDir", List.of(message.moveDirX(), message.moveDirY(), message.moveDirZ()));
            params.put("hitNormal", List.of(message.normalX(), message.normalY(), message.normalZ()));
            params.put("hitType", message.hitType() != null ? message.hitType().name() : HitType.NONE.name());
            params.put("isJumpAttack", message.isJumpAttack());
            params.put("dropHeight", message.dropHeight());
            params.put("attackTag", attackTag);
            params.put("isLeftHand", message.isLeftHand());
            params.put("capsuleRadius", message.capsuleRadius());

            Map<String, Object> trailParamOverrides = parseTrailParams(message.trailParamsJson());
            CombatEventDispatcher.dispatchImpact(player, null, weapon, step, message.trailId(), params, trailParamOverrides);
        }).exceptionally(e -> {
            context.connection().disconnect(Component.literal("HnS Impact Error: " + e.getMessage()));
            return null;
        });
    }

    @Nullable
    private static Map<String, Object> parseTrailParams(@Nullable String trailParamsJson) {
        if (trailParamsJson == null || trailParamsJson.isBlank()) {
            return null;
        }
        try {
            JsonElement parsed = JsonParser.parseString(trailParamsJson);
            if (!parsed.isJsonObject()) {
                return null;
            }
            JsonObject obj = parsed.getAsJsonObject();
            Map<String, Object> map = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                map.put(entry.getKey(), HnsParserHelper.jsonElementToJavaObject(entry.getValue()));
            }
            return map.isEmpty() ? null : map;
        } catch (Exception ignored) {
            return null;
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
