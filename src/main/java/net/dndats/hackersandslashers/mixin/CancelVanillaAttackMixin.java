package net.dndats.hackersandslashers.mixin;

import net.dndats.api.animations.PlayerAnimator;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketPlayerComboData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.datapacks.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverrideLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class CancelVanillaAttackMixin {

    @Unique
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void HnS$cancelAttackIfCooldownLow(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = (Minecraft) (Object) this;
        LocalPlayer player = mc.player;

        if (player == null) return;

        if (player.getAttackStrengthScale(0F) < 1.0F) {
            cir.setReturnValue(false);
            cir.cancel();
            return;
        }

        if (mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.MISS || mc.hitResult.getType() == HitResult.Type.ENTITY) {

            var playerData = player.getData(ModDataAttachments.PLAYER_COMBO_DATA);

            ResourceLocation weaponId =
                    player.getMainHandItem().getItem().builtInRegistryHolder().key().location();

            WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(weaponId);

            if (override == null ||
                    override.comboData == null ||
                    override.comboData.combos.isEmpty()) {

                PlayerAnimator.playAnimation(player, "hackersandslashers:generic_swing_oh");
                return;
            }


            int max = override.comboData.combos.size();
            int current = playerData.getComboIndex();
            current = (current + 1) % max;

            playerData.setComboIndex(current);
            PacketDistributor.sendToServer(new C2S_PacketPlayerComboData(playerData));

            WeaponComboStep step = override.comboData.combos.get(current);

            PlayerAnimator.playAnimation(player, step.animation);
        }
    }


}
