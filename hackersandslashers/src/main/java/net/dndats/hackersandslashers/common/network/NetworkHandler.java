package net.dndats.hackersandslashers.common.network;

import net.dndats.hackersandslashers.animations.C2S_PacketServerCancelAnimation;
import net.dndats.hackersandslashers.animations.C2S_PacketServerPlayAnimation;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketAwardGlitchAchievement;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetInvulnerable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.HashMap;
import java.util.Map;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class NetworkHandler {

    private static final Map<CustomPacketPayload.Type<?>, NetworkMessage<?>> MESSAGES = new HashMap<>();
    private static boolean networkingRegistered = false;

    private static <T extends CustomPacketPayload> void addPayload(CustomPacketPayload.Type<T> type, StreamCodec<? extends FriendlyByteBuf, T> codec, IPayloadHandler<T> handler, NetworkDirection direction) {
        if (networkingRegistered) {
            throw new IllegalStateException("Cannot register new payload handlers after networking has been registered");
        }
        MESSAGES.put(type, new NetworkMessage<>(codec, handler, direction));
    }

    public static void register() {
        // Register S2C packets
        addPayload(S2C_PacketDamageFlashEffect.TYPE, S2C_PacketDamageFlashEffect.STREAM_CODEC, S2C_PacketDamageFlashEffect::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketPlayCameraShake.TYPE, S2C_PacketPlayCameraShake.STREAM_CODEC, S2C_PacketPlayCameraShake::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketPlayAnimationAtPlayer.TYPE, S2C_PacketPlayAnimationAtPlayer.STREAM_CODEC, S2C_PacketPlayAnimationAtPlayer::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSetPlayerVisibility.TYPE, S2C_PacketSetPlayerVisibility.STREAM_CODEC, S2C_PacketSetPlayerVisibility::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSpawnDetectionIndicatorParticle.TYPE, S2C_PacketSpawnDetectionIndicatorParticle.STREAM_CODEC, S2C_PacketSpawnDetectionIndicatorParticle::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketUpdateClientTargetData.TYPE, S2C_PacketUpdateClientTargetData.STREAM_CODEC, S2C_PacketUpdateClientTargetData::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSpawnCritParticle.TYPE, S2C_PacketSpawnCritParticle.STREAM_CODEC, S2C_PacketSpawnCritParticle::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSyncMobSightLevel.TYPE, S2C_PacketSyncMobSightLevel.STREAM_CODEC, S2C_PacketSyncMobSightLevel::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketPutShadowFormTimeout.TYPE, S2C_PacketPutShadowFormTimeout.STREAM_CODEC, S2C_PacketPutShadowFormTimeout::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketClientCancelAnimation.TYPE, S2C_PacketClientCancelAnimation.STREAM_CODEC, S2C_PacketClientCancelAnimation::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketCancelMobAnimation.TYPE, S2C_PacketCancelMobAnimation.STREAM_CODEC, S2C_PacketCancelMobAnimation::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketPlayMobAnimation.TYPE, S2C_PacketPlayMobAnimation.STREAM_CODEC, S2C_PacketPlayMobAnimation::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSyncAttackVisuals.TYPE, S2C_PacketSyncAttackVisuals.STREAM_CODEC, S2C_PacketSyncAttackVisuals::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSpawnDamageNumber.TYPE, S2C_PacketSpawnDamageNumber.STREAM_CODEC, S2C_PacketSpawnDamageNumber::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSyncHealthIndicatorInfo.TYPE, S2C_PacketSyncHealthIndicatorInfo.STREAM_CODEC, S2C_PacketSyncHealthIndicatorInfo::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSyncHealthIndicatorEffects.TYPE, S2C_PacketSyncHealthIndicatorEffects.STREAM_CODEC,  S2C_PacketSyncHealthIndicatorEffects::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSpawnShockwaveParticle.TYPE, S2C_PacketSpawnShockwaveParticle.STREAM_CODEC,  S2C_PacketSpawnShockwaveParticle::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketGrappleSync.TYPE, S2C_PacketGrappleSync.STREAM_CODEC,  S2C_PacketGrappleSync::handle, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketStyleSync.TYPE, S2C_PacketStyleSync.STREAM_CODEC, S2C_PacketStyleSync::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketUltimateStateSync.TYPE, S2C_PacketUltimateStateSync.STREAM_CODEC, S2C_PacketUltimateStateSync::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketDamageVignette.TYPE, S2C_PacketDamageVignette.STREAM_CODEC, S2C_PacketDamageVignette::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSyncCollisionModifier.TYPE, S2C_PacketSyncCollisionModifier.STREAM_CODEC, S2C_PacketSyncCollisionModifier::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSyncPlayerRunes.TYPE, S2C_PacketSyncPlayerRunes.STREAM_CODEC, S2C_PacketSyncPlayerRunes::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSyncPlayerArtifacts.TYPE, S2C_PacketSyncPlayerArtifacts.STREAM_CODEC, S2C_PacketSyncPlayerArtifacts::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketTriggerAutoAttack.TYPE, S2C_PacketTriggerAutoAttack.STREAM_CODEC, S2C_PacketTriggerAutoAttack::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketApplyAttributeModifier.TYPE, S2C_PacketApplyAttributeModifier.STREAM_CODEC, S2C_PacketApplyAttributeModifier::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketTriggerClientScriptAction.TYPE, S2C_PacketTriggerClientScriptAction.STREAM_CODEC, S2C_PacketTriggerClientScriptAction::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSyncCombatResource.TYPE, S2C_PacketSyncCombatResource.STREAM_CODEC, S2C_PacketSyncCombatResource::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSyncRedirectedStyle.TYPE, S2C_PacketSyncRedirectedStyle.STREAM_CODEC, S2C_PacketSyncRedirectedStyle::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSyncJumpState.TYPE, S2C_PacketSyncJumpState.STREAM_CODEC, S2C_PacketSyncJumpState::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSyncAbilityCooldown.TYPE, S2C_PacketSyncAbilityCooldown.STREAM_CODEC, S2C_PacketSyncAbilityCooldown::handleData, NetworkDirection.TO_CLIENT);
        addPayload(S2C_PacketSyncActiveAbilities.TYPE, S2C_PacketSyncActiveAbilities.STREAM_CODEC, S2C_PacketSyncActiveAbilities::handleData, NetworkDirection.TO_CLIENT);

        // Register C2S packets
        addPayload(C2S_PacketConsumeAttackCharge.TYPE, C2S_PacketConsumeAttackCharge.STREAM_CODEC, C2S_PacketConsumeAttackCharge::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketServerCancelAnimation.TYPE, C2S_PacketServerCancelAnimation.STREAM_CODEC, C2S_PacketServerCancelAnimation::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketServerBreakFree.TYPE, C2S_PacketServerBreakFree.STREAM_CODEC, C2S_PacketServerBreakFree::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketPerformAttack.TYPE, C2S_PacketPerformAttack.STREAM_CODEC, C2S_PacketPerformAttack::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketSyncCollisionModifier.TYPE, C2S_PacketSyncCollisionModifier.STREAM_CODEC, C2S_PacketSyncCollisionModifier::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketServerPlayAnimation.TYPE, C2S_PacketServerPlayAnimation.STREAM_CODEC, C2S_PacketServerPlayAnimation::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketSetSneakSprintModifier.TYPE, C2S_PacketSetSneakSprintModifier.STREAM_CODEC, C2S_PacketSetSneakSprintModifier::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketSpawnShockwave.TYPE, C2S_PacketSpawnShockwave.STREAM_CODEC, C2S_PacketSpawnShockwave::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketTriggerGroundSlam.TYPE, C2S_PacketTriggerGroundSlam.STREAM_CODEC, C2S_PacketTriggerGroundSlam::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketTriggerTrailImpact.TYPE, C2S_PacketTriggerTrailImpact.STREAM_CODEC, C2S_PacketTriggerTrailImpact::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketTriggerSweepAttack.TYPE, C2S_PacketTriggerSweepAttack.STREAM_CODEC, C2S_PacketTriggerSweepAttack::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketBroadcastAttackTrail.TYPE, C2S_PacketBroadcastAttackTrail.STREAM_CODEC, C2S_PacketBroadcastAttackTrail::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketChargeState.TYPE, C2S_PacketChargeState.STREAM_CODEC,  C2S_PacketChargeState::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketPlaySoundById.TYPE, C2S_PacketPlaySoundById.STREAM_CODEC,  C2S_PacketPlaySoundById::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketButterfingers.TYPE, C2S_PacketButterfingers.STREAM_CODEC, C2S_PacketButterfingers::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketGrappleState.TYPE, C2S_PacketGrappleState.STREAM_CODEC, C2S_PacketGrappleState::handle, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketAwardGlitchAchievement.TYPE, C2S_PacketAwardGlitchAchievement.STREAM_CODEC, C2S_PacketAwardGlitchAchievement::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketConsumeStyle.TYPE, C2S_PacketConsumeStyle.STREAM_CODEC, C2S_PacketConsumeStyle::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketConsumeUltimateAttack.TYPE, C2S_PacketConsumeUltimateAttack.STREAM_CODEC, C2S_PacketConsumeUltimateAttack::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketPlayAnimationSound.TYPE, C2S_PacketPlayAnimationSound.STREAM_CODEC, C2S_PacketPlayAnimationSound::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketCutCobweb.TYPE, C2S_PacketCutCobweb.STREAM_CODEC, C2S_PacketCutCobweb::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketEquipPlayerAugment.TYPE, C2S_PacketEquipPlayerAugment.STREAM_CODEC, C2S_PacketEquipPlayerAugment::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketUnequipPlayerAugment.TYPE, C2S_PacketUnequipPlayerAugment.STREAM_CODEC, C2S_PacketUnequipPlayerAugment::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketEquipPlayerArtifact.TYPE, C2S_PacketEquipPlayerArtifact.STREAM_CODEC, C2S_PacketEquipPlayerArtifact::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketUnequipPlayerArtifact.TYPE, C2S_PacketUnequipPlayerArtifact.STREAM_CODEC, C2S_PacketUnequipPlayerArtifact::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketTriggerAbility.TYPE, C2S_PacketTriggerAbility.STREAM_CODEC, C2S_PacketTriggerAbility::handleData, NetworkDirection.TO_SERVER);
        addPayload(C2S_PacketSwapPairedWeapons.TYPE, C2S_PacketSwapPairedWeapons.STREAM_CODEC, C2S_PacketSwapPairedWeapons::handleData, NetworkDirection.TO_SERVER);

        // Register BIDIRECTIONAL packets
        addPayload(C2S_PacketSetPlayerParry.TYPE, C2S_PacketSetPlayerParry.STREAM_CODEC, C2S_PacketSetPlayerParry::handleData, NetworkDirection.BIDIRECTIONAL);
        addPayload(C2S_PacketTriggerPlayerParry.TYPE, C2S_PacketTriggerPlayerParry.STREAM_CODEC, C2S_PacketTriggerPlayerParry::handleData, NetworkDirection.BIDIRECTIONAL);
        addPayload(C2S_PacketTriggerPlayerDodge.TYPE, C2S_PacketTriggerPlayerDodge.STREAM_CODEC, C2S_PacketTriggerPlayerDodge::handleData, NetworkDirection.BIDIRECTIONAL);
        addPayload(C2S_PacketSetInvulnerable.TYPE, C2S_PacketSetInvulnerable.STREAM_CODEC, C2S_PacketSetInvulnerable::handleData, NetworkDirection.BIDIRECTIONAL);
        addPayload(C2S_PacketPlayerComboData.TYPE, C2S_PacketPlayerComboData.STREAM_CODEC, C2S_PacketPlayerComboData::handleData, NetworkDirection.BIDIRECTIONAL);
        addPayload(C2S_PacketStartPowerAttack.TYPE, C2S_PacketStartPowerAttack.STREAM_CODEC, C2S_PacketStartPowerAttack::handleData, NetworkDirection.BIDIRECTIONAL);
        addPayload(C2S_PacketEnergySync.TYPE, C2S_PacketEnergySync.STREAM_CODEC, C2S_PacketEnergySync::handleData, NetworkDirection.BIDIRECTIONAL);

    }

    @SubscribeEvent
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void onRegisterPayloads(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar(HackersAndSlashers.MODID);

        MESSAGES.forEach(((type, networkMessage) -> {
            switch ((networkMessage).direction()) {
                case TO_CLIENT -> registrar.playToClient(type, ((NetworkMessage) networkMessage).reader(), ((NetworkMessage) networkMessage).handler());
                case TO_SERVER -> registrar.playToServer(type, ((NetworkMessage) networkMessage).reader(), ((NetworkMessage) networkMessage).handler());
                case BIDIRECTIONAL -> registrar.playBidirectional(type, ((NetworkMessage) networkMessage).reader(), ((NetworkMessage) networkMessage).handler());
            }
        }));

        networkingRegistered = true;
    }

    private record NetworkMessage<T extends CustomPacketPayload>(StreamCodec<? extends FriendlyByteBuf, T> reader, IPayloadHandler<T> handler,
                                                                 NetworkDirection direction) {}

}
